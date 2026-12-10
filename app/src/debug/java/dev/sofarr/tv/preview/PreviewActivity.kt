package dev.sofarr.tv.preview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.sofarr.tv.AppState
import dev.sofarr.tv.Screen
import dev.sofarr.tv.data.*
import dev.sofarr.tv.ui.SofarrActions
import dev.sofarr.tv.ui.SofarrContent
import org.json.JSONObject
import org.json.JSONArray

/** Debug-only entry point. Uses the production screens with in-memory sample data. */
class PreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = Screen.entries.firstOrNull { it.name == intent.getStringExtra("screen") } ?: Screen.LIBRARY
        setContent { DemoApp(screen, intent.getBooleanExtra("loading", false), intent.getBooleanExtra("detail", false), intent.getBooleanExtra("manage", false)) }
    }
}

private object Samples {
    val settings = Settings(ServerConfig("http://radarr.example", "preview-only"), ServerConfig("http://sonarr.example", "preview-only"))
    val options = ServerOptions(listOf(Profile(1, "HD 1080p"), Profile(2, "Ultra HD")), listOf(RootFolder("/media/library"), RootFolder("/media/archive")))
    private val featured = listOf(
        title(Service.RADARR, 1, "Orbit", 2025, "A small crew follows a mysterious signal beyond the edge of the solar system."),
        title(Service.SONARR, 2, "Night Shift", 2024, "An overnight radio host discovers that every caller shares the same secret."),
        title(Service.RADARR, 3, "The Long Way Home", 2023, "Two strangers take an unexpected road trip through the mountains."),
        title(Service.SONARR, 4, "Wild Coast", 2025, "Life along a remote coastline, told through the people who call it home."),
        title(Service.RADARR, 5, "After the Rain", 2024, "A photographer returns to her hometown for one last summer."),
        title(Service.SONARR, 6, "Signal Lost", 2025, "A research team works to uncover what happened at an abandoned observatory."),
    )
    val titles = featured + listOf(
        "The Last Lighthouse", "City of Echoes", "Northern Skies", "Hidden Valleys", "Beyond the Horizon", "The Quiet Hours",
        "Deep Water", "A Map of Tomorrow", "Second Sunrise", "The Observatory", "A Winter Journey", "Midnight Train",
        "Echoes of Summer", "Glass Rivers", "The Forgotten Garden", "Under Open Skies", "A Place to Begin", "The Far Shore",
        "The Extraordinary Adventures of a Very Unlikely Traveller", "Bright Side", "Close to Home", "Golden Hour", "Small Worlds", "The Return",
        "Along the Way", "The Last Outpost", "Another Life", "Into the Blue", "Last Light", "The Crossing",
    ).mapIndexed { index, name -> title(if (index % 2 == 0) Service.RADARR else Service.SONARR, index + 7, name, 2025, "Sample title for browsing the Sofarr TV catalog.") }
    val queue = listOf(
        QueueItem(Service.RADARR, JSONObject().put("id", 1).put("title", "Orbit").put("size", 100).put("sizeleft", 28).put("status", "downloading").put("timeleft", "00:08:12")),
        QueueItem(Service.SONARR, JSONObject().put("id", 2).put("title", "Signal Lost · S01E03").put("size", 100).put("sizeleft", 65).put("status", "downloading").put("timeleft", "42.00:38:50")),
    )
    private fun title(service: Service, id: Int, title: String, year: Int, overview: String) = MediaItem(service,
        JSONObject().put(if (service == Service.RADARR) "tmdbId" else "tvdbId", id).put("title", title).put("year", year).put("overview", overview)
            .put("monitored", true).put("genres", JSONArray().put(if (service == Service.RADARR) "Drama" else "Sci-Fi")))

    fun library() = titles.filter { it.externalId !in listOf(5, 6) }.mapIndexed { index, item -> owned(item, index + 1) }
    fun owned(item: MediaItem, id: Int) = MediaItem(item.service, JSONObject(item.raw.toString()).put("id", id)
        .put("hasFile", true).put("statistics", JSONObject().put("episodeFileCount", 8).put("episodeCount", 10)))
    fun management() = ManagementData((1..36).map { index -> Episode(JSONObject().put("id", index).put("seasonNumber", (index - 1) / 12 + 1)
        .put("episodeNumber", (index - 1) % 12 + 1).put("title", "Sample episode $index").put("monitored", true).put("episodeFileId", if (index <= 2) index else 0)) },
        (1..2).map { index -> MediaFile(JSONObject().put("id", index).put("path", "/media/tv/sample/S01E0$index.mkv").put("size", 1500000000)
            .put("quality", JSONObject().put("quality", JSONObject().put("name", "WEBDL-1080p")))) })
}

@Composable
private fun DemoApp(initialScreen: Screen, loading: Boolean = false, detail: Boolean = false, management: Boolean = false) {
    var library by remember { mutableStateOf(Samples.library()) }
    var state by remember { mutableStateOf(AppState(screen = initialScreen, settings = Samples.settings,
        items = if (initialScreen == Screen.SEARCH) Samples.titles else library, queue = Samples.queue,
        query = "", searched = initialScreen == Screen.SEARCH,
        busy = loading, selected = if (management) library.first { it.service == Service.SONARR } else if (detail) Samples.titles.first { it.externalId == 5 } else null,
        options = Samples.options, managementOpen = management, management = if (management) Samples.management() else null)) }
    if (loading && state.items.isNotEmpty()) state = state.copy(items = emptyList())
    Box(Modifier.fillMaxSize()) {
        SofarrContent(state, SofarrActions(
        navigate = { screen -> state = state.copy(screen = screen, selected = null, message = null,
            items = if (screen == Screen.LIBRARY) library else emptyList(), searched = false) },
        query = { state = state.copy(query = it) },
        filter = { state = state.copy(filter = it) },
        libraryOptions = { state = state.copy(libraryOptions = it) },
        manageOpen = { state = state.copy(managementOpen = true, management = Samples.management()) },
        manageClose = { state = state.copy(managementOpen = false) },
        manage = { action ->
            if (action is MediaAction.RemoveTitle) {
                val key = state.selected?.key
                library = library.filterNot { it.key == key }
                state = state.copy(items = state.items.filterNot { it.key == key }, selected = null, managementOpen = false)
            } else state = state.copy(managementMessage = "Preview only: action simulated. No server request was sent.")
        },
        refresh = {
            state = state.copy(items = if (state.screen == Screen.SEARCH) Samples.titles.filter { it.title.contains(state.query.trim(), ignoreCase = true) }
                .map { result -> library.firstOrNull { it.key == result.key } ?: result } else library, searched = true)
        },
        save = { state = state.copy(testMessage = "Preview only: no settings were saved.") },
        test = { service, _ -> state = state.copy(testMessage = "Preview only: ${service.label} connection simulated.") },
        open = { item -> state = state.copy(selected = item, options = Samples.options, detailMessage = null) },
        close = { state = state.copy(selected = null) },
        retry = { state = state.copy(options = Samples.options) },
        add = { _, _, _, _ ->
            state.selected?.let { selected ->
                val owned = Samples.owned(selected, 100 + library.size)
                library = library.filterNot { it.key == owned.key } + owned
                state = state.copy(selected = owned, items = state.items.map { if (it.key == owned.key) owned else it },
                    detailMessage = "Preview only: added in memory. No server request was sent.")
            }
        },
        ))
        Text("PREVIEW · SAMPLE DATA", color = Color(0xFF87E4BD), fontSize = 10.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(2.dp)
                .background(Color(0xFF10231E), RoundedCornerShape(6.dp)).padding(8.dp, 4.dp))
    }
}

@Preview(name = "Library · sample data", group = "Sofarr TV", widthDp = 960, heightDp = 540, showBackground = true)
@Composable
private fun LibraryPreview() = DemoApp(Screen.LIBRARY)

@Preview(name = "Search · sample data", group = "Sofarr TV", widthDp = 960, heightDp = 540, showBackground = true)
@Composable
private fun SearchPreview() = DemoApp(Screen.SEARCH)

@Preview(name = "Downloads · sample data", group = "Sofarr TV", widthDp = 960, heightDp = 540, showBackground = true)
@Composable
private fun DownloadsPreview() = DemoApp(Screen.DOWNLOADS)

@Preview(name = "Settings · sample data", group = "Sofarr TV", widthDp = 960, heightDp = 540, showBackground = true)
@Composable
private fun SettingsPreview() = DemoApp(Screen.SETTINGS)
