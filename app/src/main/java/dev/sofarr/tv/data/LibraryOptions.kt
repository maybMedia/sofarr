package dev.sofarr.tv.data

enum class LibrarySort(val label: String) { TITLE("Title A–Z"), TITLE_DESC("Title Z–A"), NEWEST("Newest year"), OLDEST("Oldest year"), ADDED("Recently added") }
enum class LibraryFilter(val label: String) { ALL("All availability"), FILES("Has downloads"), MISSING("Missing downloads"), MONITORED("Monitored"), UNMONITORED("Unmonitored") }
data class LibraryOptions(val query: String = "", val sort: LibrarySort = LibrarySort.TITLE, val availability: LibraryFilter = LibraryFilter.ALL, val genre: String? = null)

fun libraryGenres(items: List<MediaItem>): List<String> = items.flatMap { item ->
    item.raw.optJSONArray("genres")?.let { genres -> (0 until genres.length()).map { genres.optString(it) } }.orEmpty()
}.filter { it.isNotBlank() }.distinct().sorted()

fun librarySelection(items: List<MediaItem>, options: LibraryOptions, service: Service?): List<MediaItem> {
    val filtered = items.filter { item ->
        val files = if (item.service == Service.RADARR) (if (item.raw.optBoolean("hasFile")) 1 else 0) else item.raw.optJSONObject("statistics")?.optInt("episodeFileCount") ?: 0
        val total = if (item.service == Service.RADARR) 1 else item.raw.optJSONObject("statistics")?.optInt("episodeCount") ?: 0
        (service == null || item.service == service) && item.title.contains(options.query.trim(), ignoreCase = true) &&
            (options.genre == null || item.raw.optJSONArray("genres")?.let { genres -> (0 until genres.length()).any { genres.optString(it) == options.genre } } == true) &&
            when (options.availability) {
                LibraryFilter.ALL -> true
                LibraryFilter.FILES -> files > 0
                LibraryFilter.MISSING -> files == 0 || files < total
                LibraryFilter.MONITORED -> item.raw.optBoolean("monitored")
                LibraryFilter.UNMONITORED -> !item.raw.optBoolean("monitored")
            }
    }
    val title = compareBy<MediaItem> { it.title.lowercase() }.thenBy { it.key }
    return when (options.sort) {
        LibrarySort.TITLE -> filtered.sortedWith(title)
        LibrarySort.TITLE_DESC -> filtered.sortedWith(title.reversed())
        LibrarySort.NEWEST -> filtered.sortedWith(compareByDescending<MediaItem> { it.raw.optInt("year") }.then(title))
        LibrarySort.OLDEST -> filtered.sortedWith(compareBy<MediaItem> { it.raw.optInt("year") }.then(title))
        LibrarySort.ADDED -> filtered.sortedWith(compareByDescending<MediaItem> { it.raw.optString("added") }.then(title))
    }
}
