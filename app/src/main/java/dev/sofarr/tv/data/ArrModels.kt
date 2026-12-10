package dev.sofarr.tv.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject

enum class Service(val label: String, val resource: String) {
    RADARR("Radarr", "movie"), SONARR("Sonarr", "series")
}

data class ServerConfig(val url: String = "", val apiKey: String = "") {
    val configured get() = url.isNotBlank() && apiKey.isNotBlank()

    fun baseUrl(): HttpUrl {
        val parsed = (url.trim().trimEnd('/') + "/").toHttpUrl()
        require(parsed.username.isEmpty() && parsed.password.isEmpty()) { "Use an API key, not credentials in the URL." }
        require(parsed.query == null && parsed.fragment == null) { "Enter the server base URL without a query or fragment." }
        require(!parsed.encodedPath.trimEnd('/').endsWith("/api/v3")) { "Enter the base URL without /api/v3." }
        return parsed
    }
}

data class Settings(val radarr: ServerConfig = ServerConfig(), val sonarr: ServerConfig = ServerConfig()) {
    operator fun get(service: Service) = if (service == Service.RADARR) radarr else sonarr
    val configured get() = Service.entries.filter { get(it).configured }
}

data class Profile(val id: Int, val name: String)
data class RootFolder(val path: String)
data class ServerOptions(val profiles: List<Profile>, val folders: List<RootFolder>)

data class MediaItem(val service: Service, val raw: JSONObject) {
    val id get() = raw.optInt("id")
    val externalId get() = raw.optInt(if (service == Service.RADARR) "tmdbId" else "tvdbId")
    val key get() = "${service.name}:$externalId"
    val title get() = raw.optString("title", "Untitled")
    val year get() = raw.optInt("year").takeIf { it > 0 }?.toString().orEmpty()
    val overview get() = raw.optString("overview").ifBlank { "No overview available." }
    val inLibrary get() = id > 0
    val status: String get() {
        if (!inLibrary) return "Not in library"
        if (service == Service.RADARR) return if (raw.optBoolean("hasFile")) "Available" else "Awaiting movie"
        val stats = raw.optJSONObject("statistics")
        val files = stats?.optInt("episodeFileCount") ?: 0
        val total = stats?.optInt("episodeCount") ?: 0
        return if (total > 0) "$files / $total episodes" else if (files > 0) "$files episodes available" else "Awaiting episodes"
    }
    val poster: String? get() {
        val images = raw.optJSONArray("images") ?: JSONArray()
        return images.objects().firstOrNull { it.optString("coverType") == "poster" }
            ?.let { it.optString("remoteUrl").ifBlank { it.optString("url") } }
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: raw.optString("remotePoster").takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }
    val backdrop: String? get() = raw.optJSONArray("images")?.objects()
        ?.firstOrNull { it.optString("coverType") == "fanart" }
        ?.let { image -> image.optString("remoteUrl").ifBlank { image.optString("url") } }
        ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
}

data class QueueItem(val service: Service, val raw: JSONObject) {
    val key get() = "${service.name}:${raw.optInt("id")}"
    val title get() = raw.optJSONObject(service.resource)?.optString("title")
        ?: raw.optString("title", "Download")
    val status get() = raw.optString("status", "queued")
    val progress: Int get() {
        val size = raw.optDouble("size", 0.0)
        val left = raw.optDouble("sizeleft", size)
        return if (size > 0) ((1 - left / size) * 100).toInt().coerceIn(0, 100) else 0
    }
    val timeLeft get() = formatTimeRemaining(raw.optString("timeleft"))
}

fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

fun buildAddPayload(item: MediaItem, profile: Profile, folder: RootFolder, search: Boolean, monitor: String): JSONObject {
    require(!item.inLibrary) { "This title is already in your library." }
    require(item.externalId > 0) { "This title has no valid provider ID." }
    require(profile.id > 0 && folder.path.isNotBlank()) { "Choose a quality profile and root folder." }
    val body = JSONObject(item.raw.toString())
    body.remove("id")
    body.remove("path")
    body.put("qualityProfileId", profile.id)
        .put("rootFolderPath", folder.path)
        .put("monitored", true)
    if (item.service == Service.RADARR) {
        body.put("minimumAvailability", "released")
        body.put("addOptions", JSONObject().put("searchForMovie", search))
    } else {
        require(monitor in listOf("all", "future", "missing", "none")) { "Unsupported monitoring option." }
        body.put("seasonFolder", true)
        body.put("seriesType", body.optString("seriesType").ifBlank { "standard" })
        body.put("addOptions", JSONObject().put("monitor", monitor).put("searchForMissingEpisodes", search))
    }
    return body
}
