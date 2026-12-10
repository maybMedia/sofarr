package dev.sofarr.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import coil.compose.AsyncImage
import dev.sofarr.tv.AppState
import dev.sofarr.tv.AppViewModel
import dev.sofarr.tv.Screen
import dev.sofarr.tv.R
import dev.sofarr.tv.data.*
import kotlinx.coroutines.delay

internal val Background = Color(0xFF090E13)
internal val Panel = Color(0xFF182129)
internal val Accent = Color(0xFF87E4BD)
internal val Muted = Color(0xFFABBBBF)
internal val White = Color(0xFFF3F6FA)

@Composable
fun SofarrApp(model: AppViewModel) {
    SofarrContent(model.state, SofarrActions(
        navigate = model::navigate, query = model::query, filter = model::filter,
        refresh = model::refresh, save = model::save, test = model::test,
        open = model::open, close = model::closeDetail,
        retry = { model.state.selected?.let(model::open) }, add = model::add,
        libraryOptions = model::libraryOptions, manageOpen = model::openManagement, manageClose = model::closeManagement, manage = model::manage,
    ))
}

internal data class SofarrActions(
    val navigate: (Screen) -> Unit,
    val query: (String) -> Unit,
    val filter: (Service?) -> Unit,
    val refresh: () -> Unit,
    val save: (Settings) -> Unit,
    val test: (Service, ServerConfig) -> Unit,
    val open: (MediaItem) -> Unit,
    val close: () -> Unit,
    val retry: () -> Unit,
    val add: (Profile, RootFolder, Boolean, String) -> Unit,
    val libraryOptions: (LibraryOptions) -> Unit = {},
    val manageOpen: () -> Unit = {},
    val manageClose: () -> Unit = {},
    val manage: (MediaAction) -> Unit = {},
)

@Composable
internal fun SofarrContent(state: AppState, actions: SofarrActions) {
    val inspection = LocalInspectionMode.current
    var highlighted by remember(state.screen) { mutableStateOf<MediaItem?>(null) }
    val context = LocalContext.current
    val candidate = if (state.screen == Screen.LIBRARY || state.screen == Screen.SEARCH) highlighted?.backdrop ?: state.items.firstOrNull()?.backdrop else null
    var shownBackdrop by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(candidate) {
        if (candidate == null) shownBackdrop = null
        else {
            delay(140)
            val result = context.imageLoader.execute(ImageRequest.Builder(context).data(candidate).size(1280, 720).build())
            if (result is SuccessResult) shownBackdrop = candidate
        }
    }
    val scenes = remember { mutableMapOf<Screen, AppState>() }
    scenes[state.screen] = state
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Background, surface = Panel, onSurface = White)) {
        if (!inspection) {
            BackHandler(enabled = state.selected != null, onBack = actions.close)
            BackHandler(enabled = state.selected == null && state.screen != Screen.LIBRARY) { actions.navigate(Screen.LIBRARY) }
        }
        Box(Modifier.fillMaxSize().background(Background)) {
            Crossfade(targetState = shownBackdrop, animationSpec = tween(650), label = "Backdrop crossfade") { backdrop ->
                AsyncImage(model = remember(backdrop) { ImageRequest.Builder(context).data(backdrop).size(1280, 720).build() }, contentDescription = null, contentScale = ContentScale.Crop,
                    alpha = 0.3f, modifier = Modifier.fillMaxSize())
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xB50C1F20), Background.copy(alpha = 0.94f)))))
            Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 20.dp)) {
                TopNavigation(state, actions.navigate)
                Spacer(Modifier.height(16.dp))
                AnimatedContent(targetState = state.screen, modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = { (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 35 }) togetherWith
                        (fadeOut(tween(130)) + slideOutHorizontally(tween(200)) { -it / 35 }) }, label = "Screen transition") { screen ->
                    val scene = scenes[screen] ?: state
                    Column(Modifier.fillMaxSize()) {
                        when (screen) {
                            Screen.SETTINGS -> SettingsScreen(scene, actions.save, actions.test)
                            Screen.LIBRARY, Screen.SEARCH -> CatalogScreen(scene, actions) { highlighted = it }
                            Screen.DOWNLOADS -> DownloadScreen(scene, actions.refresh, { actions.navigate(Screen.SETTINGS) })
                        }
                    }
                }
            }
            state.selected?.let { item ->
                DetailDialog(item, state, actions.close, actions.retry, actions.add, actions.manageOpen)
                if (state.managementOpen) ManagementDialog(item, state, actions.manageClose, actions.manageOpen, actions.manage)
            }
        }
    }
}

@Composable
private fun TopNavigation(state: AppState, navigate: (Screen) -> Unit) {
    val initial = remember { FocusRequester() }
    val inspection = LocalInspectionMode.current
    LaunchedEffect(Unit) { if (!inspection) initial.requestFocus() }
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.ic_launcher), contentDescription = "Sofarr logo", modifier = Modifier.size(34.dp))
            Text("Sofarr", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.clip(RoundedCornerShape(50)).background(White.copy(alpha = 0.08f)).padding(4.dp).focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(Screen.LIBRARY to "Library", Screen.SEARCH to "Search", Screen.DOWNLOADS to "Downloads", Screen.SETTINGS to "Settings").forEach { (screen, label) ->
                TvButton(label, selected = state.screen == screen, enabled = !state.adding && state.testing == null,
                    modifier = if (state.screen == screen) Modifier.focusRequester(initial) else Modifier) { navigate(screen) }
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Service.entries.forEach { service ->
                Text("${if (state.settings[service].configured) "●" else "○"} ${service.label}", color = if (state.settings[service].configured) Accent else Muted,
                    fontSize = 10.sp, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

@Composable
private fun ScreenTitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, color = White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ColumnScope.CatalogScreen(state: AppState, actions: SofarrActions, highlight: (MediaItem) -> Unit) {
    val isSearch = state.screen == Screen.SEARCH
    val visible = remember(state.items, state.filter, state.libraryOptions, isSearch) {
        if (isSearch) state.items.filter { state.filter == null || it.service == state.filter }
        else librarySelection(state.items, state.libraryOptions, state.filter)
    }
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScreenTitle(if (isSearch) "Find your next watch" else "Your library",
            if (state.busy) "Connecting… temporary failures retry automatically" else "${visible.size} titles · browse with left and right", Modifier.weight(1f))
        listOf(null to "All", Service.RADARR to "Movies", Service.SONARR to "TV shows").forEach { (filter, label) ->
            TvButton(label, selected = state.filter == filter) { actions.filter(filter) }
        }
        if (!isSearch) TvButton("Refresh", enabled = !state.busy, onClick = actions.refresh)
    }
    if (state.settings.configured.isEmpty()) {
        EmptyPanel("Your servers, on the big screen.", "Connect Radarr or Sonarr to find your next watch.") {
            TvButton("Connect a server", selected = true) { actions.navigate(Screen.SETTINGS) }
        }
        return
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InputField(if (isSearch) "Search movies and shows" else "Search your library",
            if (isSearch) state.query else state.libraryOptions.query,
            { if (isSearch) actions.query(it) else actions.libraryOptions(state.libraryOptions.copy(query = it)) },
            Modifier.weight(1f), imeAction = if (isSearch) ImeAction.Search else ImeAction.Done,
            onSubmit = if (isSearch) actions.refresh else ({}))
        if (isSearch) TvButton(if (state.busy) "Searching…" else "Search", enabled = !state.busy && state.query.isNotBlank(), selected = true, onClick = actions.refresh)
        else {
            TvDropdown("Sort", LibrarySort.entries.map { it.label }, state.libraryOptions.sort.ordinal) { actions.libraryOptions(state.libraryOptions.copy(sort = LibrarySort.entries[it])) }
            TvDropdown("Filter", LibraryFilter.entries.map { it.label }, state.libraryOptions.availability.ordinal) { actions.libraryOptions(state.libraryOptions.copy(availability = LibraryFilter.entries[it])) }
            val genres = listOf("All genres") + libraryGenres(state.items)
            TvDropdown("Genre", genres, genres.indexOf(state.libraryOptions.genre ?: "All genres").coerceAtLeast(0)) {
                actions.libraryOptions(state.libraryOptions.copy(genre = genres[it].takeUnless { it == "All genres" }))
            }
        }
    }
    state.message?.let { Notice(it) }
    Spacer(Modifier.height(8.dp))
    if (state.busy && state.items.isEmpty()) CatalogSkeleton()
    else if (visible.isEmpty()) {
        EmptyPanel(if (isSearch && !state.searched) "A good night starts with a title." else "No matching titles",
            if (isSearch) "Select the search field to open the keyboard." else "Try another search or change the type, availability, or genre filters.")
    } else CatalogRail(visible, actions.open, highlight, state.filter to if (isSearch) LibraryOptions(query = state.query) else state.libraryOptions)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.CatalogRail(items: List<MediaItem>, open: (MediaItem) -> Unit, highlight: (MediaItem) -> Unit, resetKey: Pair<Service?, LibraryOptions>) {
    val scroll = rememberLazyGridState()
    var focusedKey by remember { mutableStateOf<String?>(null) }
    val focusedIndex = remember(items, focusedKey) { items.indexOfFirst { it.key == focusedKey } }
    // Preserve browsing position when the other server finishes loading or a file changes.
    LaunchedEffect(resetKey) { scroll.scrollToItem(0) }
    LaunchedEffect(items) {
        // A second server may insert titles before the first response. Start at A until
        // the user begins browsing; subsequently keep the focused item anchored.
        if (focusedKey == null) scroll.scrollToItem(0)
    }
    val bringIntoView = remember { object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
            offset < 14f -> offset - 14f
            offset + size > containerSize - 14f -> offset + size - containerSize + 14f
            else -> 0f
        }
    } }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val metrics = CatalogLayout.fit(maxWidth.value.coerceAtLeast(1f), maxHeight.value.coerceAtLeast(1f), LocalDensity.current.fontScale)
        CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoView) {
            LazyHorizontalGrid(rows = GridCells.Fixed(metrics.rows), state = scroll,
                modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items.size, key = { items[it].key }) { index ->
                    val item = items[index]
                    MediaCard(item, metrics, Modifier.animateItem(fadeInSpec = tween(180), placementSpec = tween(240), fadeOutSpec = tween(120)),
                        onFocus = { focusedKey = item.key; highlight(item) }, onClick = { open(item) })
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (focusedIndex >= 0) "${focusedIndex + 1} of ${items.size}" else "${items.size} titles", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text("‹  Browse with your remote  ›", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun ColumnScope.CatalogSkeleton() {
    val pulse = rememberInfiniteTransition(label = "Loading skeletons")
    val alpha by pulse.animateFloat(0.22f, 0.55f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "Skeleton pulse")
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(6.dp)) {
        val metrics = CatalogLayout.fit(maxWidth.value, maxHeight.value)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(metrics.rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(metrics.columns) {
                        Column(Modifier.width(metrics.cardWidth.dp).height(metrics.cardHeight.dp).clip(RoundedCornerShape(10.dp)).background(Panel)) {
                            Box(Modifier.weight(1f).fillMaxWidth().background(White.copy(alpha = alpha * 0.25f)))
                            Column(Modifier.height(metrics.metadataHeight.dp).padding(8.dp)) {
                                Box(Modifier.fillMaxWidth(0.8f).height(10.dp).background(White.copy(alpha = alpha * 0.3f), RoundedCornerShape(4.dp)))
                                Spacer(Modifier.height(10.dp))
                                Box(Modifier.fillMaxWidth(0.5f).height(8.dp).background(Accent.copy(alpha = alpha * 0.2f), RoundedCornerShape(4.dp)))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaCard(item: MediaItem, metrics: CatalogLayout, modifier: Modifier, onFocus: () -> Unit, onClick: () -> Unit) {
    FocusTile(modifier.width(metrics.cardWidth.dp).height(metrics.cardHeight.dp), onFocus, onClick) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF345A55), Panel)))) {
            Text(item.title.take(1), color = Accent.copy(alpha = 0.45f), fontSize = 32.sp, modifier = Modifier.align(Alignment.Center))
            AsyncImage(model = item.backdrop ?: item.poster, contentDescription = "${item.title} artwork", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Text(if (item.service == Service.RADARR) "FILM" else "SERIES", color = White, fontSize = 8.sp,
                modifier = Modifier.padding(5.dp).background(Background.copy(alpha = 0.8f), RoundedCornerShape(4.dp)).padding(5.dp, 2.dp))
            if (item.year.isNotBlank()) Text(item.year, color = White, fontSize = 8.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).background(Background.copy(alpha = 0.8f), RoundedCornerShape(4.dp)).padding(5.dp, 2.dp))
        }
        Column(Modifier.fillMaxWidth().height(metrics.metadataHeight.dp).padding(8.dp)) {
            Text(item.title, color = White, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height((28 * LocalDensity.current.fontScale).dp))
            Text(item.status, color = if (item.inLibrary) Accent else Muted,
                fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FocusTile(modifier: Modifier = Modifier, onFocus: () -> Unit = {}, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val scale by animateFloatAsState(if (focused) 1.025f else 1f, tween(180), label = "Card focus scale")
    val color by animateColorAsState(if (focused) Color(0xFF244638) else Panel.copy(alpha = 0.94f), tween(180), label = "Card focus tint")
    Column(modifier.graphicsLayer { scaleX = scale; scaleY = scale }.onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
        .clip(shape).background(color)
        .border(if (focused) 2.dp else 1.dp, if (focused) Accent else White.copy(alpha = 0.08f), shape)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick), content = content)
}

@Composable
private fun DownloadScreen(state: AppState, refresh: () -> Unit, settings: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        ScreenTitle("Downloads", "${state.queue.size} in queue · refresh for the latest progress", Modifier.weight(1f))
        TvButton(if (state.busy) "Refreshing…" else "Refresh queue", enabled = !state.busy, onClick = refresh)
    }
    if (state.settings.configured.isEmpty()) {
        EmptyPanel("Connect a server first", "Your download queues will appear here.") { TvButton("Open Settings", onClick = settings) }
        return
    }
    state.message?.let { Notice(it) }
    Spacer(Modifier.height(10.dp))
    if (state.queue.isEmpty()) EmptyPanel(if (state.busy) "Checking your queue…" else "The queue is clear", "New downloads appear here when your server sends a release to a download client.")
    else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(4.dp, 4.dp, 4.dp, 12.dp)) {
        items(state.queue, key = { it.key }) { entry ->
            FocusTile(Modifier.fillMaxWidth(), onClick = {}) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.title, color = White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${entry.progress}%", color = Accent, fontSize = 17.sp, modifier = Modifier.padding(start = 16.dp))
                    }
                    Text(listOfNotNull(entry.service.label, entry.status, entry.timeLeft?.let { "$it left" }).joinToString(" · "), color = Muted,
                        fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 12.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)).background(White.copy(alpha = 0.12f))) {
                        if (entry.progress > 0) Box(Modifier.fillMaxWidth(entry.progress / 100f).fillMaxHeight().background(Accent))
                    }
                    val warnings = entry.raw.optJSONArray("statusMessages")?.objects().orEmpty().flatMap { warning ->
                        val messages = warning.optJSONArray("messages")
                        if (messages == null) emptyList() else (0 until messages.length()).map { messages.optString(it) }
                    }
                    if (warnings.isNotEmpty()) Text(warnings.joinToString(" · "), color = Color(0xFFFFCD91), fontSize = 11.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SettingsScreen(state: AppState, save: (Settings) -> Unit, test: (Service, ServerConfig) -> Unit) {
    var radarrUrl by remember(state.settings) { mutableStateOf(state.settings.radarr.url) }
    var radarrKey by remember(state.settings) { mutableStateOf(state.settings.radarr.apiKey) }
    var sonarrUrl by remember(state.settings) { mutableStateOf(state.settings.sonarr.url) }
    var sonarrKey by remember(state.settings) { mutableStateOf(state.settings.sonarr.apiKey) }
    ScreenTitle("Your connections", "Radarr for movies. Sonarr for television. Saved securely on this TV.", Modifier.height(52.dp))
    Spacer(Modifier.height(12.dp))
    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Service.entries.forEach { service ->
            val radarr = service == Service.RADARR
            Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(Panel.copy(alpha = 0.88f))
                .border(1.dp, White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)).padding(18.dp).focusGroup()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(service.label, color = White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (radarr) "YOUR MOVIE COLLECTION" else "YOUR TV COLLECTION", color = Accent, fontSize = 9.sp, letterSpacing = 1.sp)
                    }
                    Text(if (state.settings[service].configured) "Saved" else "Not set up", color = Muted, fontSize = 10.sp)
                }
                Spacer(Modifier.height(12.dp))
                InputField("Server URL", if (radarr) radarrUrl else sonarrUrl, { if (radarr) radarrUrl = it else sonarrUrl = it },
                    Modifier.fillMaxWidth(), keyboardType = KeyboardType.Uri)
                Spacer(Modifier.height(10.dp))
                InputField("API key", if (radarr) radarrKey else sonarrKey, { if (radarr) radarrKey = it else sonarrKey = it }, Modifier.fillMaxWidth(), secret = true)
                Spacer(Modifier.height(14.dp))
                TvButton(if (state.testing == service) "Connecting…" else "Test ${service.label}", enabled = state.testing == null) {
                    test(service, if (radarr) ServerConfig(radarrUrl, radarrKey) else ServerConfig(sonarrUrl, sonarrKey))
                }
                Spacer(Modifier.weight(1f))
                Text(if (radarr) "Example: http://192.168.1.100:7878" else "Example: http://192.168.1.100:8989", color = Muted, fontSize = 10.sp)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(state.testMessage ?: "API keys: server Settings → General → Security. Clear both fields to disconnect a service.",
            color = if (state.testMessage == null) Muted else Accent, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        TvButton("Save connections", selected = true, enabled = state.testing == null) {
            save(Settings(ServerConfig(radarrUrl, radarrKey), ServerConfig(sonarrUrl, sonarrKey)))
        }
    }
    Text("Use a server address reachable from your TV. “localhost” refers to the TV itself.", color = Muted, fontSize = 10.sp, modifier = Modifier.height(16.dp))
}

@Composable
private fun DetailDialog(item: MediaItem, state: AppState, close: () -> Unit, retry: () -> Unit,
                         add: (Profile, RootFolder, Boolean, String) -> Unit, manage: () -> Unit) {
    var profileIndex by remember(item.key) { mutableIntStateOf(0) }
    var folderIndex by remember(item.key) { mutableIntStateOf(0) }
    var monitorIndex by remember(item.key) { mutableIntStateOf(0) }
    var search by remember(item.key) { mutableStateOf(true) }
    val initial = remember { FocusRequester() }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(Unit) { delay(100); initial.requestFocus() }
        Row(Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.9f).clip(RoundedCornerShape(18.dp)).background(Background).padding(26.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(Modifier.width(168.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)).background(Panel)) {
                Text(item.title.take(1), color = Accent, fontSize = 80.sp, modifier = Modifier.align(Alignment.Center))
                AsyncImage(model = item.poster, contentDescription = "${item.title} poster", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text("${item.service.label.uppercase()}  /  ${item.year}", color = Accent, fontSize = 10.sp, letterSpacing = 1.5.sp)
                Text(item.title, color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Text(item.status, color = Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(14.dp))
                // Keep a close action in the initial viewport, with predictable remote focus.
                TvButton(if (state.adding) "Adding, please wait…" else "Back to titles", modifier = Modifier.focusRequester(initial), onClick = close)
                if (item.inLibrary) {
                    Spacer(Modifier.height(12.dp))
                    TvButton("Manage library / episodes / files", selected = true, onClick = manage)
                }
                Text(item.overview, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 18.dp, bottom = 16.dp))
                if (state.detailBusy) Text("Working with ${item.service.label}…", color = Accent, fontSize = 13.sp)
                state.detailMessage?.let { Notice(it) }
                if (!item.inLibrary) {
                    val options = state.options
                    if (options != null) {
                        val profile = options.profiles[profileIndex % options.profiles.size]
                        val folder = options.folders[folderIndex % options.folders.size]
                        Text("ADD TO YOUR LIBRARY", color = White, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.padding(vertical = 12.dp))
                        TvDropdown("Quality", options.profiles.map { it.name }, profileIndex % options.profiles.size, enabled = !state.detailBusy) { profileIndex = it }
                        Spacer(Modifier.height(12.dp))
                        TvDropdown("Folder", options.folders.map { it.path }, folderIndex % options.folders.size, enabled = !state.detailBusy) { folderIndex = it }
                        Spacer(Modifier.height(12.dp))
                        val monitors = listOf("all" to "All episodes", "future" to "Future episodes", "missing" to "Missing episodes", "none" to "No episodes")
                        if (item.service == Service.SONARR) {
                            TvDropdown("Monitor", monitors.map { it.second }, monitorIndex, enabled = !state.detailBusy) { monitorIndex = it }
                            Spacer(Modifier.height(12.dp))
                        }
                        TvButton("${if (search) "✓" else "○"}  Search for releases after adding", enabled = !state.detailBusy) { search = !search }
                        Text("Select a setting to choose from its options.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp, bottom = 16.dp))
                        TvButton(if (state.detailBusy) "Adding…" else "Add to ${item.service.label}", enabled = !state.detailBusy, selected = true) {
                            add(profile, folder, search, monitors[monitorIndex].first)
                        }
                        Text("This adds the title and may start downloads on your server.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp))
                    } else if (!state.detailBusy) TvButton("Retry loading profiles", onClick = retry)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun InputField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
                       secret: Boolean = false, keyboardType: KeyboardType = KeyboardType.Text,
                       imeAction: ImeAction = ImeAction.Done, onSubmit: () -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, color = if (focused) Accent else Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Box(Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(9.dp)).background(Background.copy(alpha = 0.7f))
            .border(if (focused) 2.dp else 1.dp, if (focused) Accent else White.copy(alpha = 0.17f), RoundedCornerShape(9.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { editing = true }
            .padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(if (value.isBlank()) "Select to enter…" else if (secret) "•".repeat(value.length.coerceAtMost(32)) else value,
                color = if (value.isBlank()) Muted else White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (editing) {
        var draft by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
        val field = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val apply = { onChange(draft.text); keyboard?.hide(); editing = false; if (draft.text.isNotBlank()) onSubmit() }
        Dialog(onDismissRequest = { keyboard?.hide(); editing = false }) {
            Column(Modifier.width(480.dp).clip(RoundedCornerShape(18.dp)).background(Panel).padding(24.dp)) {
                Text(label, color = White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                BasicTextField(value = draft, onValueChange = { draft = it }, singleLine = true,
                    textStyle = TextStyle(color = White, fontSize = 17.sp), cursorBrush = SolidColor(Accent),
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = if (secret) KeyboardType.Password else keyboardType, imeAction = imeAction),
                    keyboardActions = KeyboardActions(onSearch = { apply() }, onDone = { apply() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(field).border(2.dp, Accent, RoundedCornerShape(8.dp)).padding(14.dp))
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton("Apply", selected = true, onClick = { apply() })
                    TvButton("Cancel") { keyboard?.hide(); editing = false }
                }
                LaunchedEffect(Unit) { delay(100); field.requestFocus(); keyboard?.show() }
            }
        }
    }
}

@Composable
internal fun TvDropdown(label: String, options: List<String>, selected: Int, enabled: Boolean = true, choose: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(false) }
    val anchor = remember { FocusRequester() }
    val active = remember { FocusRequester() }
    val position = remember { object : PopupPositionProvider {
        override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
            val x = anchorBounds.left.coerceIn(8, (windowSize.width - popupContentSize.width - 8).coerceAtLeast(8))
            val y = if (anchorBounds.bottom + popupContentSize.height + 8 < windowSize.height) anchorBounds.bottom + 8
                else (anchorBounds.top - popupContentSize.height - 8).coerceAtLeast(8)
            return IntOffset(x, y)
        }
    } }
    Box {
        TvButton("$label: ${options.getOrElse(selected) { "Choose" }} ▾", enabled = enabled, modifier = Modifier.focusRequester(anchor)) { opened = true; expanded = true }
        if (expanded) Popup(popupPositionProvider = position, onDismissRequest = { expanded = false }, properties = PopupProperties(focusable = true)) {
            Column(Modifier.width(290.dp).heightIn(max = 260.dp).clip(RoundedCornerShape(12.dp)).background(Panel)
                .border(1.dp, Accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(10.dp)) {
                Text(label, color = Accent, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                LazyColumn(state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, (options.size - 1).coerceAtLeast(0))), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(options.size) { index ->
                        TvButton("${if (selected == index) "✓ " else ""}${options[index]}", selected = selected == index,
                            modifier = Modifier.fillMaxWidth().then(if (selected == index) Modifier.focusRequester(active) else Modifier)) {
                            choose(index); expanded = false
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(expanded) {
        if (expanded) { delay(80); active.requestFocus() } else if (opened) anchor.requestFocus()
    }
}

@Composable
internal fun TvButton(label: String, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.height(34.dp),
        scale = ButtonDefaults.scale(focusedScale = 1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        colors = ButtonDefaults.colors(containerColor = if (selected) Accent.copy(alpha = 0.18f) else White.copy(alpha = 0.06f),
            contentColor = if (selected) Accent else White, focusedContainerColor = White, focusedContentColor = Background)) {
        Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Notice(message: String) {
    Text(message, color = Color(0xFFFFD59D), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(vertical = 6.dp).fillMaxWidth().background(Color(0xFF302A22), RoundedCornerShape(8.dp)).padding(8.dp))
}

@Composable
private fun EmptyPanel(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel.copy(alpha = 0.8f)).padding(24.dp)) {
        Text(title, color = White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(body, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        action?.let { Spacer(Modifier.height(16.dp)); it() }
    }
}
