package dev.sofarr.tv.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject

class ArrException(message: String, val status: Int = 0) : IOException(message)

class ArrClient(private val client: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS)
    .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build(),
    private val retryDelays: List<Long> = listOf(1500L, 4000L)) {

    private suspend fun request(config: ServerConfig, path: String, query: Map<String, String> = emptyMap(), body: JSONObject? = null,
                                method: String = if (body == null) "GET" else "POST"): String {
        require(config.configured) { "Enter a server URL and API key in Settings." }
        require(config.apiKey.trim().all { it.code in 33..126 }) { "The API key contains invalid characters. Copy it again from your server." }
        val url = config.baseUrl().newBuilder().addPathSegments("api/v3/$path")
        query.forEach { (key, value) -> url.addQueryParameter(key, value) }
        val builder = Request.Builder().url(url.build()).header("X-Api-Key", config.apiKey.trim()).header("Accept", "application/json")
        builder.method(method, body?.toString()?.toRequestBody("application/json".toMediaType()))
        val request = builder.build()
        for (attempt in 0..retryDelays.size) {
            try { return execute(request) }
            catch (e: IOException) {
                val retryable = e !is ArrException || e.status == 408 || e.status == 429 || e.status in 500..599
                if (method != "GET" || !retryable || attempt == retryDelays.size || e is javax.net.ssl.SSLHandshakeException) throw e
                delay(retryDelays[attempt])
            }
        }
        error("Request attempts exhausted")
    }

    private suspend fun execute(request: Request): String = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (continuation.isActive) continuation.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use {
                        if (!it.isSuccessful) throw ArrException(when (it.code) {
                            401, 403 -> "Access denied. Check this server's API key."
                            404 -> "The requested item or API endpoint was not found. Refresh and check the server URL."
                            400, 409 -> "The server rejected the request. Check whether the title already exists and its settings are valid."
                            in 300..399 -> "The server redirected the request. Enter its final URL directly."
                            else -> "Server returned HTTP ${it.code}."
                        }, it.code)
                        it.body?.string().orEmpty()
                    }
                    if (continuation.isActive) continuation.resume(result)
                } catch (e: Exception) { if (continuation.isActive) continuation.resumeWithException(e) }
            }
        })
    }

    suspend fun test(config: ServerConfig): String = withContext(Dispatchers.IO) { JSONObject(request(config, "system/status")).optString("version", "unknown") }
    suspend fun library(service: Service, config: ServerConfig): List<MediaItem> = withContext(Dispatchers.IO) {
        JSONArray(request(config, service.resource)).objects().map { MediaItem(service, it) }
    }
    suspend fun get(service: Service, config: ServerConfig, id: Int): MediaItem = withContext(Dispatchers.IO) {
        MediaItem(service, JSONObject(request(config, "${service.resource}/$id")))
    }
    suspend fun search(service: Service, config: ServerConfig, term: String): List<MediaItem> = withContext(Dispatchers.IO) {
        JSONArray(request(config, "${service.resource}/lookup", mapOf("term" to term))).objects().map { MediaItem(service, it) }
    }
    suspend fun options(config: ServerConfig): ServerOptions = withContext(Dispatchers.IO) {
        val profiles = JSONArray(request(config, "qualityprofile")).objects().map { Profile(it.getInt("id"), it.getString("name")) }
        val folders = JSONArray(request(config, "rootfolder")).objects().map { RootFolder(it.getString("path")) }
        require(profiles.isNotEmpty() && folders.isNotEmpty()) { "Set up at least one quality profile and root folder on this server first." }
        ServerOptions(profiles, folders)
    }
    suspend fun add(config: ServerConfig, item: MediaItem, profile: Profile, folder: RootFolder, search: Boolean, monitor: String): MediaItem = withContext(Dispatchers.IO) {
        MediaItem(item.service, JSONObject(request(config, item.service.resource, body = buildAddPayload(item, profile, folder, search, monitor))))
    }
    suspend fun queue(service: Service, config: ServerConfig): List<QueueItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<QueueItem>()
        var page = 1
        do {
            val response = JSONObject(request(config, "queue", mapOf("page" to page.toString(), "pageSize" to "100", "includeUnknown" to "false",
                (if (service == Service.RADARR) "includeMovie" else "includeSeries") to "true")))
            val records = response.optJSONArray("records")?.objects().orEmpty()
            result += records.map { QueueItem(service, it) }; page++
        } while (records.isNotEmpty() && result.size < response.optInt("totalRecords"))
        result
    }
    suspend fun management(item: MediaItem, config: ServerConfig): ManagementData = withContext(Dispatchers.IO) {
        val episodes = if (item.service == Service.SONARR) JSONArray(request(config, "episode", mapOf("seriesId" to item.id.toString(), "includeEpisodeFile" to "true")))
            .objects().map(::Episode).sortedWith(compareBy<Episode> { it.season }.thenBy { it.number }) else emptyList()
        val filePath = if (item.service == Service.RADARR) "moviefile" else "episodefile"
        val idName = if (item.service == Service.RADARR) "movieId" else "seriesId"
        val files = JSONArray(request(config, filePath, mapOf(idName to item.id.toString()))).objects().map(::MediaFile)
        ManagementData(episodes, files)
    }
    suspend fun apply(item: MediaItem, config: ServerConfig, action: MediaAction) {
        require(item.inLibrary) { "Select a title in your library first." }
        when (action) {
            is MediaAction.Monitor -> {
                val fresh = get(item.service, config, item.id)
                request(config, "${item.service.resource}/${item.id}", body = JSONObject(fresh.raw.toString()).put("monitored", action.value), method = "PUT")
            }
            MediaAction.SearchMovie -> {
                require(item.service == Service.RADARR)
                request(config, "command", body = JSONObject().put("name", "MoviesSearch").put("movieIds", JSONArray().put(item.id)))
            }
            is MediaAction.MonitorEpisode -> {
                require(item.service == Service.SONARR)
                monitorEpisode(config, action.episode, action.value)
            }
            is MediaAction.AddEpisode -> {
                require(item.service == Service.SONARR)
                monitorEpisode(config, action.episode, true)
                request(config, "command", body = JSONObject().put("name", "EpisodeSearch").put("episodeIds", JSONArray().put(action.episode.id)))
            }
            is MediaAction.RemoveEpisode -> {
                require(item.service == Service.SONARR)
                monitorEpisode(config, action.episode, false)
                if (action.episode.fileId > 0) request(config, "episodefile/${action.episode.fileId}", method = "DELETE")
            }
            is MediaAction.DeleteFile -> {
                require(action.file.id > 0)
                request(config, "${if (item.service == Service.RADARR) "moviefile" else "episodefile"}/${action.file.id}", method = "DELETE")
            }
            is MediaAction.RemoveTitle -> request(config, "${item.service.resource}/${item.id}", mapOf("deleteFiles" to action.deleteFiles.toString()), method = "DELETE")
        }
    }
    private suspend fun monitorEpisode(config: ServerConfig, episode: Episode, value: Boolean) {
        require(episode.id > 0)
        request(config, "episode/monitor", body = JSONObject().put("episodeIds", JSONArray().put(episode.id)).put("monitored", value), method = "PUT")
    }
}
