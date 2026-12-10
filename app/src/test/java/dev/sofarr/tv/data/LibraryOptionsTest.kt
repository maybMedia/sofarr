package dev.sofarr.tv.data

import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*

class LibraryOptionsTest {
    private val movies = listOf(
        MediaItem(Service.RADARR, JSONObject("""{"id":1,"tmdbId":1,"title":"Alpha","year":2020,"hasFile":true,"monitored":true,"genres":["Drama"],"added":"2025-01-01"}""")),
        MediaItem(Service.RADARR, JSONObject("""{"id":2,"tmdbId":2,"title":"Beta","year":2025,"hasFile":false,"monitored":false,"genres":["Comedy"],"added":"2026-01-01"}""")),
        MediaItem(Service.SONARR, JSONObject("""{"id":3,"tvdbId":3,"title":"Gamma","year":2023,"monitored":true,"statistics":{"episodeFileCount":4,"episodeCount":8},"genres":["Drama"],"added":"2025-06-01"}""")),
    )
    @Test fun `search type genre and availability filters combine`() {
        assertEquals("Alpha", librarySelection(movies, LibraryOptions(query = "ALP", genre = "Drama", availability = LibraryFilter.FILES), Service.RADARR).single().title)
        assertTrue(librarySelection(movies, LibraryOptions(genre = "Drama"), Service.RADARR).all { it.title == "Alpha" })
    }
    @Test fun `partially downloaded series appears in both missing and has downloads filters`() {
        assertEquals(listOf("Beta", "Gamma"), librarySelection(movies, LibraryOptions(availability = LibraryFilter.MISSING), null).map { it.title })
        assertEquals(listOf("Alpha", "Gamma"), librarySelection(movies, LibraryOptions(availability = LibraryFilter.FILES), null).map { it.title })
    }
    @Test fun `sorting orders all media correctly`() {
        assertEquals(listOf("Beta", "Gamma", "Alpha"), librarySelection(movies, LibraryOptions(sort = LibrarySort.NEWEST), null).map { it.title })
        assertEquals(listOf("Gamma", "Beta", "Alpha"), librarySelection(movies, LibraryOptions(sort = LibrarySort.TITLE_DESC), null).map { it.title })
        assertEquals("Beta", librarySelection(movies, LibraryOptions(sort = LibrarySort.ADDED), null).first().title)
    }
    @Test fun `genres are unique and monitoring filter is accurate`() {
        assertEquals(listOf("Comedy", "Drama"), libraryGenres(movies))
        assertEquals("Beta", librarySelection(movies, LibraryOptions(availability = LibraryFilter.UNMONITORED), null).single().title)
    }
}
