package dev.sofarr.tv.data

import org.json.JSONObject

data class Episode(val raw: JSONObject) {
    val id get() = raw.getInt("id")
    val season get() = raw.optInt("seasonNumber")
    val number get() = raw.optInt("episodeNumber")
    val title get() = "S${season.toString().padStart(2, '0')} E${number.toString().padStart(2, '0')} · ${raw.optString("title", "Episode")}" 
    val monitored get() = raw.optBoolean("monitored")
    val fileId get() = raw.optInt("episodeFileId")
    val hasFile get() = fileId > 0 || raw.optBoolean("hasFile")
}
data class MediaFile(val raw: JSONObject) {
    val id get() = raw.getInt("id")
    val path get() = raw.optString("path").ifBlank { raw.optString("relativePath", "File") }
    val quality get() = raw.optJSONObject("quality")?.optJSONObject("quality")?.optString("name") ?: "Unknown quality"
    val description get() = "$quality · ${formatFileSize(raw.optLong("size"))}"
}
fun formatFileSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format(java.util.Locale.ROOT, "%.1f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1_048_576.0)
    else -> "${bytes.coerceAtLeast(0) / 1024} KB"
}
data class ManagementData(val episodes: List<Episode> = emptyList(), val files: List<MediaFile> = emptyList())
sealed interface MediaAction {
    data class Monitor(val value: Boolean) : MediaAction
    data object SearchMovie : MediaAction
    data class AddEpisode(val episode: Episode) : MediaAction
    data class MonitorEpisode(val episode: Episode, val value: Boolean) : MediaAction
    data class RemoveEpisode(val episode: Episode) : MediaAction
    data class DeleteFile(val file: MediaFile) : MediaAction
    data class RemoveTitle(val deleteFiles: Boolean) : MediaAction
}
