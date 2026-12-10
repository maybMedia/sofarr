package dev.sofarr.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import dev.sofarr.tv.AppState
import dev.sofarr.tv.data.*

@Composable
internal fun ManagementDialog(item: MediaItem, state: AppState, close: () -> Unit, reload: () -> Unit, apply: (MediaAction) -> Unit) {
    var filesTab by remember(item.key) { mutableStateOf(item.service == Service.RADARR) }
    var season by remember(item.key) { mutableStateOf<Int?>(null) }
    var episode by remember(item.key) { mutableStateOf<Episode?>(null) }
    var pending by remember(item.key) { mutableStateOf<MediaAction?>(null) }
    var removing by remember(item.key) { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.94f).clip(RoundedCornerShape(20.dp)).background(Background).padding(24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = White, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Manage your ${if (item.service == Service.RADARR) "movie" else "series"} · ${item.service.label}", color = Muted, fontSize = 11.sp)
                }
                TvButton("Back", enabled = !state.adding, modifier = Modifier.focusRequester(first), onClick = close)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.service == Service.SONARR) TvButton("Episodes", selected = !filesTab) { filesTab = false }
                TvButton("Files (${state.management?.files?.size ?: 0})", selected = filesTab) { filesTab = true }
                TvButton(if (item.raw.optBoolean("monitored")) "Monitored ✓" else "Not monitored", enabled = !state.managementBusy) { apply(MediaAction.Monitor(!item.raw.optBoolean("monitored"))) }
                if (item.service == Service.RADARR) TvButton("Search releases", enabled = !state.managementBusy) { apply(MediaAction.SearchMovie) }
                TvButton("Refresh", enabled = !state.managementBusy, onClick = reload)
                TvButton("Remove from library", enabled = !state.managementBusy) { removing = true }
            }
            state.managementMessage?.let { Notice(it) }
            Spacer(Modifier.height(12.dp))
            val data = state.management
            if (state.managementBusy) Text("Working with ${item.service.label}…", color = Accent, fontSize = 12.sp)
            if (data != null) {
                if (!filesTab) {
                    val seasons = data.episodes.map { it.season }.distinct().sorted()
                    TvDropdown("Season", listOf("All seasons") + seasons.map { if (it == 0) "Specials" else "Season $it" },
                        if (season == null) 0 else seasons.indexOf(season) + 1) { season = if (it == 0) null else seasons[it - 1] }
                    Spacer(Modifier.height(10.dp))
                    if (data.episodes.isEmpty()) Text("No episode metadata is available yet. Refresh after Sonarr finishes updating the series.", color = Muted, fontSize = 13.sp)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(data.episodes.filter { season == null || it.season == season }, key = { it.id }) { ep ->
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Panel).padding(12.dp)) {
                                Row {
                                    Column(Modifier.weight(1f)) {
                                        Text(ep.title, color = White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${if (ep.hasFile) "Downloaded" else "No file"} · ${if (ep.monitored) "Monitored" else "Not monitored"}", color = Muted, fontSize = 11.sp)
                                    }
                                    TvButton("Manage episode", enabled = !state.managementBusy) { episode = ep }
                                }
                            }
                        }
                    }
                } else {
                    Text("Files on your server · select Delete to review before removing a file.", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    if (data.files.isEmpty()) Text("No downloaded files for this title.", color = Muted, fontSize = 15.sp)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(data.files, key = { it.id }) { file ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Panel).padding(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(file.path, color = White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(file.description, color = Accent, fontSize = 11.sp)
                                }
                                TvButton("Delete file", enabled = !state.managementBusy) { pending = MediaAction.DeleteFile(file) }
                            }
                        }
                    }
                }
            } else if (!state.managementBusy) TvButton("Retry loading", onClick = reload)
        }
        LaunchedEffect(Unit) { first.requestFocus() }
    }
    episode?.let { ep ->
        Dialog(onDismissRequest = { episode = null }) {
            Column(Modifier.width(560.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(ep.title, color = White, fontSize = 18.sp)
                Text("${if (ep.hasFile) "Downloaded" else "No file"} · ${if (ep.monitored) "Monitored" else "Not monitored"}", color = Muted, fontSize = 12.sp)
                TvButton("Add / search for episode") { episode = null; apply(MediaAction.AddEpisode(ep)) }
                TvButton(if (ep.monitored) "Stop monitoring" else "Monitor episode") { episode = null; apply(MediaAction.MonitorEpisode(ep, !ep.monitored)) }
                TvButton("Remove download & unmonitor") { episode = null; pending = MediaAction.RemoveEpisode(ep) }
                TvButton("Cancel") { episode = null }
            }
        }
    }
    pending?.let { action ->
        val body = when (action) {
            is MediaAction.DeleteFile -> "Delete this file from disk?\n${action.file.path}\nThe title stays in your library. If monitored, it may download again."
            is MediaAction.RemoveEpisode -> "Unmonitor ${action.episode.title} and delete its downloaded file? A shared file may contain more than one episode. Episode metadata stays in Sonarr."
            else -> "Confirm this change?"
        }
        ConfirmMediaChange("Delete download?", body, { pending = null }, { pending = null; apply(action) })
    }
    if (removing) {
        var deleteFiles by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { removing = false }) {
            val cancel = remember { FocusRequester() }
            Column(Modifier.width(560.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Remove ${item.title}?", color = White, fontSize = 20.sp)
                Text(if (deleteFiles) "Remove the title from ${item.service.label} and permanently delete its files from disk." else "Remove the title from ${item.service.label}. Downloaded files will be kept on disk.", color = Muted, fontSize = 13.sp)
                TvButton(if (deleteFiles) "✓ Also delete files from disk" else "○ Keep files on disk") { deleteFiles = !deleteFiles }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton("Cancel", modifier = Modifier.focusRequester(cancel)) { removing = false }
                    TvButton("Remove title") { removing = false; apply(MediaAction.RemoveTitle(deleteFiles)) }
                }
                LaunchedEffect(Unit) { cancel.requestFocus() }
            }
        }
    }
}

@Composable
private fun ConfirmMediaChange(title: String, body: String, cancel: () -> Unit, confirm: () -> Unit) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = cancel) {
        Column(Modifier.width(560.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, color = White, fontSize = 20.sp)
            Text(body, color = Muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton("Cancel", modifier = Modifier.focusRequester(first), onClick = cancel)
                TvButton("Confirm deletion", onClick = confirm)
            }
        }
        LaunchedEffect(Unit) { first.requestFocus() }
    }
}
