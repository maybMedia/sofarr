package dev.sofarr.tv

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.sofarr.tv.data.*
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class Screen { LIBRARY, SEARCH, DOWNLOADS, SETTINGS }

data class AppState(
    val screen: Screen = Screen.LIBRARY,
    val settings: Settings = Settings(),
    val busy: Boolean = false,
    val message: String? = null,
    val items: List<MediaItem> = emptyList(),
    val queue: List<QueueItem> = emptyList(),
    val query: String = "",
    val searched: Boolean = false,
    val filter: Service? = null,
    val selected: MediaItem? = null,
    val options: ServerOptions? = null,
    val detailBusy: Boolean = false,
    val adding: Boolean = false,
    val detailMessage: String? = null,
    val testing: Service? = null,
    val testMessage: String? = null,
    val libraryOptions: LibraryOptions = LibraryOptions(),
    val managementOpen: Boolean = false,
    val management: ManagementData? = null,
    val managementBusy: Boolean = false,
    val managementMessage: String? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SettingsStore(application)
    private val client = ArrClient()
    var state by mutableStateOf(AppState(settings = store.load()))
        private set
    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private var detailVersion = 0
    private var libraryCache = emptyList<MediaItem>()
    private var searchCache = emptyList<MediaItem>()
    private var managementJob: Job? = null
    private var managementVersion = 0

    init {
        if (state.settings.configured.isEmpty()) state = state.copy(screen = Screen.SETTINGS)
        else refresh()
    }

    fun navigate(screen: Screen) {
        if (screen == state.screen || state.adding || state.testing != null) return
        loadJob?.cancel()
        detailVersion++
        detailJob?.cancel()
        managementVersion++
        managementJob?.cancel()
        state = state.copy(screen = screen, busy = false, selected = null, message = null,
            items = if (screen == Screen.LIBRARY) libraryCache else if (screen == Screen.SEARCH) searchCache else emptyList(),
            searched = screen == Screen.SEARCH && searchCache.isNotEmpty(), managementOpen = false, detailBusy = false)
        if (screen == Screen.LIBRARY || screen == Screen.DOWNLOADS) refresh()
    }

    fun query(value: String) { state = state.copy(query = value) }
    fun filter(value: Service?) { state = state.copy(filter = value) }
    fun libraryOptions(value: LibraryOptions) { state = state.copy(libraryOptions = value) }

    fun save(settings: Settings) {
        if (state.testing != null) return
        try {
            Service.entries.forEach { service ->
                val config = settings[service]
                require((config.url.isBlank() && config.apiKey.isBlank()) || config.configured) { "Enter both URL and API key for ${service.label}, or leave both blank." }
                if (config.configured) config.baseUrl()
            }
            store.save(settings)
            libraryCache = emptyList(); searchCache = emptyList()
            state = state.copy(settings = store.load(), testMessage = "Settings saved on this TV.")
        } catch (e: Exception) {
            state = state.copy(testMessage = friendly(e))
        }
    }

    fun test(service: Service, config: ServerConfig) {
        if (state.testing != null) return
        state = state.copy(testing = service, testMessage = null)
        viewModelScope.launch {
            try {
                val version = client.test(config)
                state = state.copy(testMessage = "${service.label} connected · version $version")
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { state = state.copy(testMessage = "${service.label}: ${friendly(e)}")
            } finally { state = state.copy(testing = null) }
        }
    }

    fun refresh() {
        loadJob?.cancel()
        val snapshot = state
        if (snapshot.screen == Screen.SEARCH && snapshot.query.isBlank()) return
        state = state.copy(busy = true, message = null, searched = snapshot.screen == Screen.SEARCH)
        loadJob = viewModelScope.launch {
            val errors = mutableListOf<String>()
            val items = mutableListOf<MediaItem>()
            val queue = mutableListOf<QueueItem>()
            coroutineScope {
                snapshot.settings.configured.map { service -> async {
                    try {
                        when (snapshot.screen) {
                            Screen.LIBRARY -> items.addAll(client.library(service, snapshot.settings[service]))
                            Screen.SEARCH -> {
                                val results = client.search(service, snapshot.settings[service], snapshot.query.trim())
                                // Match against authoritative library IDs even when lookup omits the local ID.
                                val library = client.library(service, snapshot.settings[service]).associateBy { it.externalId }
                                items.addAll(results.map { library[it.externalId] ?: it })
                            }
                            Screen.DOWNLOADS -> queue.addAll(client.queue(service, snapshot.settings[service]))
                            else -> Unit
                        }
                        if (snapshot.screen == Screen.LIBRARY || snapshot.screen == Screen.SEARCH) {
                            state = state.copy(items = items.distinctBy { it.key }.sortedBy { it.title.lowercase() })
                        }
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) { errors += "${service.label}: ${friendly(e)}" }
                } }.awaitAll()
            }
            val result = items.distinctBy { it.key }.sortedBy { it.title.lowercase() }
            if (snapshot.screen == Screen.LIBRARY) libraryCache = result
            if (snapshot.screen == Screen.SEARCH) searchCache = result
            state = state.copy(busy = false, items = result, queue = queue.distinctBy { it.key },
                message = errors.takeIf { it.isNotEmpty() }?.joinToString("\n"))
        }
    }

    fun open(item: MediaItem) {
        val version = ++detailVersion
        detailJob?.cancel()
        state = state.copy(selected = item, options = null, detailMessage = null, detailBusy = !item.inLibrary, managementOpen = false)
        if (!item.inLibrary) detailJob = viewModelScope.launch {
            try {
                val options = client.options(state.settings[item.service])
                if (version == detailVersion) state = state.copy(options = options)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { if (version == detailVersion) state = state.copy(detailMessage = friendly(e))
            } finally { if (version == detailVersion) state = state.copy(detailBusy = false) }
        }
    }

    fun closeDetail() {
        if (state.adding) return
        detailVersion++
        detailJob?.cancel()
        state = state.copy(selected = null, detailBusy = false)
    }

    fun openManagement() {
        val item = state.selected ?: return
        if (!item.inLibrary || state.adding) return
        val version = ++managementVersion
        managementJob?.cancel()
        state = state.copy(managementOpen = true, managementBusy = true, management = null, managementMessage = null)
        managementJob = viewModelScope.launch {
            try {
                val data = client.management(item, state.settings[item.service])
                if (version == managementVersion) state = state.copy(management = data)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { if (version == managementVersion) state = state.copy(managementMessage = friendly(e))
            } finally { if (version == managementVersion) state = state.copy(managementBusy = false) }
        }
    }

    fun closeManagement() {
        if (state.adding) return
        managementVersion++
        managementJob?.cancel()
        state = state.copy(managementOpen = false, managementBusy = false)
    }

    fun manage(action: MediaAction) {
        val item = state.selected ?: return
        if (!item.inLibrary || state.managementBusy || state.adding) return
        state = state.copy(managementBusy = true, adding = true, managementMessage = null)
        managementJob = viewModelScope.launch {
            try {
                val config = state.settings[item.service]
                client.apply(item, config, action)
                if (action is MediaAction.RemoveTitle) {
                    libraryCache = libraryCache.filterNot { it.key == item.key }
                    searchCache = searchCache.filterNot { it.key == item.key }
                    state = state.copy(selected = null, managementOpen = false, items = state.items.filterNot { it.key == item.key })
                } else {
                    val fresh = client.get(item.service, config, item.id)
                    libraryCache = libraryCache.map { if (it.key == fresh.key) fresh else it }
                    searchCache = searchCache.map { if (it.key == fresh.key) fresh else it }
                    val data = client.management(fresh, config)
                    state = state.copy(selected = fresh, management = data, items = state.items.map { if (it.key == fresh.key) fresh else it },
                        managementMessage = "Saved on ${item.service.label}. Search requests run in the background.")
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { state = state.copy(managementMessage = "${friendly(e)} Refresh before retrying; part of the action may have completed.")
            } finally { state = state.copy(managementBusy = false, adding = false) }
        }
    }

    fun add(profile: Profile, folder: RootFolder, search: Boolean, monitor: String) {
        val item = state.selected ?: return
        if (state.detailBusy || item.inLibrary) return
        state = state.copy(detailBusy = true, adding = true, detailMessage = null)
        detailJob = viewModelScope.launch {
            try {
                val added = client.add(state.settings[item.service], item, profile, folder, search, monitor)
                libraryCache = libraryCache.filterNot { it.key == added.key } + added
                searchCache = searchCache.map { if (it.key == added.key) added else it }
                state = state.copy(selected = added, items = state.items.map { if (it.key == added.key) added else it },
                    detailMessage = "Added to ${item.service.label}${if (search) ". Search requested." else "."}")
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                state = state.copy(detailMessage = "${friendly(e)} Refresh the library before retrying if the request timed out.")
            } finally { state = state.copy(detailBusy = false, adding = false) }
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is ArrException, is IllegalArgumentException, is IllegalStateException -> e.message ?: "Check your server settings."
        is IOException -> "Could not reach the server. Check the address, network, and trusted HTTPS certificate."
        else -> "Could not read the server response. Check the URL and server version."
    }
}
