package dev.sofarr.tv.data

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

class ManagementTest {
    private lateinit var server: MockWebServer
    private lateinit var config: ServerConfig
    private val client = ArrClient(retryDelays = listOf(1, 1))
    private val movie = MediaItem(Service.RADARR, JSONObject("""{"id":7,"tmdbId":42,"title":"Movie"}"""))
    private val series = MediaItem(Service.SONARR, JSONObject("""{"id":8,"tvdbId":43,"title":"Series"}"""))
    @Before fun setup() { server = MockWebServer(); server.start(); config = ServerConfig(server.url("/proxy/").toString(), "test-key") }
    @After fun cleanup() { server.shutdown() }

    @Test fun `transient reads retry within a bounded attempt count`() = runBlocking {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(503)) }
        server.enqueue(MockResponse().setBody("""{"version":"4"}"""))
        assertEquals("4", client.test(config)); assertEquals(3, server.requestCount)
    }
    @Test fun `retry stops after three attempts`() = runBlocking {
        repeat(3) { server.enqueue(MockResponse().setResponseCode(503)) }
        try { client.test(config); fail("Expected failure") } catch (_: ArrException) { assertEquals(3, server.requestCount) }
    }
    @Test fun `authentication failure is never retried`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))
        try { client.test(config); fail("Expected failure") } catch (_: ArrException) { assertEquals(1, server.requestCount) }
    }
    @Test fun `deletion is never retried after a server failure`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        try { client.apply(movie, config, MediaAction.RemoveTitle(false)); fail("Expected failure") } catch (_: ArrException) { assertEquals(1, server.requestCount) }
    }
    @Test fun `remove title preserves files unless explicitly requested`() = runBlocking {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(204)) }
        client.apply(movie, config, MediaAction.RemoveTitle(false))
        client.apply(series, config, MediaAction.RemoveTitle(true))
        val keep = server.takeRequest(); val delete = server.takeRequest()
        assertEquals("DELETE", keep.method)
        assertEquals("/proxy/api/v3/movie/7", keep.requestUrl!!.encodedPath)
        assertEquals("false", keep.requestUrl!!.queryParameter("deleteFiles"))
        assertEquals("/proxy/api/v3/series/8", delete.requestUrl!!.encodedPath)
        assertEquals("true", delete.requestUrl!!.queryParameter("deleteFiles"))
    }
    @Test fun `adding episode monitors then searches the selected episode only`() = runBlocking {
        server.enqueue(MockResponse().setBody("[]")); server.enqueue(MockResponse().setBody("{}"))
        client.apply(series, config, MediaAction.AddEpisode(Episode(JSONObject("""{"id":91}"""))))
        val monitor = server.takeRequest(); val search = server.takeRequest()
        assertEquals("PUT", monitor.method)
        assertEquals("/proxy/api/v3/episode/monitor", monitor.requestUrl!!.encodedPath)
        assertTrue(JSONObject(monitor.body.readUtf8()).getBoolean("monitored"))
        val body = JSONObject(search.body.readUtf8())
        assertEquals("EpisodeSearch", body.getString("name"))
        assertEquals(91, body.getJSONArray("episodeIds").getInt(0))
    }
    @Test fun `remove episode unmonitors before deleting its specific file`() = runBlocking {
        server.enqueue(MockResponse().setBody("[]")); server.enqueue(MockResponse().setResponseCode(204))
        client.apply(series, config, MediaAction.RemoveEpisode(Episode(JSONObject("""{"id":91,"episodeFileId":12}"""))))
        val monitor = server.takeRequest(); val delete = server.takeRequest()
        assertFalse(JSONObject(monitor.body.readUtf8()).getBoolean("monitored"))
        assertEquals("DELETE", delete.method)
        assertEquals("/proxy/api/v3/episodefile/12", delete.requestUrl!!.encodedPath)
    }
    @Test fun `file deletion uses correct service endpoint`() = runBlocking {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(204)) }
        val file = MediaFile(JSONObject("""{"id":15}"""))
        client.apply(movie, config, MediaAction.DeleteFile(file)); client.apply(series, config, MediaAction.DeleteFile(file))
        assertEquals("/proxy/api/v3/moviefile/15", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals("/proxy/api/v3/episodefile/15", server.takeRequest().requestUrl!!.encodedPath)
    }
    @Test fun `monitoring change fetches current resource before updating preserving all other fields`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"id":7,"tmdbId":42,"qualityProfileId":5,"path":"/movies/Movie","monitored":true}"""))
        server.enqueue(MockResponse().setBody("{}"))
        client.apply(movie, config, MediaAction.Monitor(false))
        server.takeRequest()
        val put = server.takeRequest(); val body = JSONObject(put.body.readUtf8())
        assertEquals("PUT", put.method); assertEquals(5, body.getInt("qualityProfileId")); assertEquals("/movies/Movie", body.getString("path")); assertFalse(body.getBoolean("monitored"))
    }
}
