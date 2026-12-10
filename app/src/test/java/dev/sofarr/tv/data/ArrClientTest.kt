package dev.sofarr.tv.data

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ArrClientTest {
    private lateinit var server: MockWebServer
    private val client = ArrClient()
    private lateinit var config: ServerConfig

    @Before fun setup() {
        server = MockWebServer()
        server.start()
        config = ServerConfig(server.url("/radarr/").toString(), "test-secret")
    }
    @After fun teardown() = server.shutdown()

    @Test fun `lookup preserves proxy base path and encodes search terms`() = runBlocking {
        server.enqueue(MockResponse().setBody("""[{"tmdbId":42,"title":"A & B"}]"""))
        val results = client.search(Service.RADARR, config, "A & B")
        val request = server.takeRequest()
        assertEquals("/radarr/api/v3/movie/lookup", request.requestUrl!!.encodedPath)
        assertEquals("A & B", request.requestUrl!!.queryParameter("term"))
        assertEquals("test-secret", request.getHeader("X-Api-Key"))
        assertNull(request.requestUrl!!.queryParameter("apikey"))
        assertEquals(42, results.single().externalId)
    }

    @Test fun `movie add sends profile folder and search option without lookup path`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"id":8,"tmdbId":42,"title":"Example"}"""))
        val source = MediaItem(Service.RADARR, JSONObject("""{"tmdbId":42,"title":"Example","path":"wrong"}"""))
        val added = client.add(config, source, Profile(7, "HD"), RootFolder("/movies"), true, "all")
        val request = server.takeRequest()
        val payload = JSONObject(request.body.readUtf8())
        assertEquals("POST", request.method)
        assertEquals("/radarr/api/v3/movie", request.requestUrl!!.encodedPath)
        assertEquals(7, payload.getInt("qualityProfileId"))
        assertEquals("/movies", payload.getString("rootFolderPath"))
        assertTrue(payload.getBoolean("monitored"))
        assertTrue(payload.getJSONObject("addOptions").getBoolean("searchForMovie"))
        assertFalse(payload.has("path"))
        assertFalse(payload.has("id"))
        assertEquals("wrong", source.raw.getString("path"))
        assertTrue(added.inLibrary)
    }

    @Test fun `series add preserves seasons and honours monitoring and search choices`() {
        val source = MediaItem(Service.SONARR, JSONObject("""{"tvdbId":123,"title":"Show","seasons":[{"seasonNumber":1}]}"""))
        val payload = buildAddPayload(source, Profile(2, "HD"), RootFolder("/tv"), false, "future")
        assertEquals("future", payload.getJSONObject("addOptions").getString("monitor"))
        assertFalse(payload.getJSONObject("addOptions").getBoolean("searchForMissingEpisodes"))
        assertTrue(payload.getBoolean("seasonFolder"))
        assertEquals("standard", payload.getString("seriesType"))
        assertEquals(1, payload.getJSONArray("seasons").length())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `existing titles cannot be added again`() {
        buildAddPayload(MediaItem(Service.RADARR, JSONObject("""{"id":1,"tmdbId":42}""")), Profile(1, "HD"), RootFolder("/movies"), true, "all")
    }

    @Test fun `unauthorized errors never expose response body or key`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("test-secret"))
        try {
            client.test(config)
            fail("Expected an authentication error")
        } catch (e: ArrException) {
            assertTrue(e.message!!.contains("API key"))
            assertFalse(e.message!!.contains("test-secret"))
        }
    }

    @Test fun `redirects do not forward server credentials`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "http://example.com/"))
        try {
            client.test(config)
            fail("Expected redirect rejection")
        } catch (e: ArrException) {
            assertTrue(e.message!!.contains("redirected"))
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun `queue retrieves subsequent pages and computes progress`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"totalRecords":2,"records":[{"id":1,"size":100,"sizeleft":25,"title":"One"}]}"""))
        server.enqueue(MockResponse().setBody("""{"totalRecords":2,"records":[{"id":2,"size":0,"sizeleft":0,"title":"Two"}]}"""))
        val queue = client.queue(Service.RADARR, config)
        assertEquals(2, queue.size)
        assertEquals(75, queue[0].progress)
        assertEquals(0, queue[1].progress)
        assertEquals("1", server.takeRequest().requestUrl!!.queryParameter("page"))
        assertEquals("2", server.takeRequest().requestUrl!!.queryParameter("page"))
    }

    @Test fun `base URL rejects embedded credentials and API paths`() {
        listOf("http://user:pass@localhost", "http://localhost/api/v3", "http://localhost?apikey=secret").forEach { url ->
            assertThrows(IllegalArgumentException::class.java) { ServerConfig(url, "key").baseUrl() }
        }
    }

    @Test fun `movie and series status reflect downloaded files`() {
        val movie = MediaItem(Service.RADARR, JSONObject("""{"id":1,"hasFile":true}"""))
        val series = MediaItem(Service.SONARR, JSONObject("""{"id":1,"statistics":{"episodeFileCount":3,"episodeCount":10}}"""))
        assertEquals("Available", movie.status)
        assertEquals("3 / 10 episodes", series.status)
    }
}
