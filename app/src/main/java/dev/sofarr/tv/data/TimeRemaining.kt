package dev.sofarr.tv.data

/** Servarr uses .NET TimeSpan: [days.]hours:minutes:seconds[.fraction]. */
fun formatTimeRemaining(value: String?): String? {
    val match = Regex("^(?:(\\d+)\\.)?(\\d+):([0-5]\\d):([0-5]\\d)(?:\\.\\d{1,7})?$")
        .matchEntire(value?.trim().orEmpty()) ?: return null
    val explicitDays = match.groupValues[1].ifEmpty { "0" }.toLongOrNull() ?: return null
    val totalHours = match.groupValues[2].toLongOrNull() ?: return null
    if (Long.MAX_VALUE - explicitDays < totalHours / 24) return null
    val days = explicitDays + totalHours / 24
    val hours = totalHours % 24
    val minutes = match.groupValues[3].toInt()
    val seconds = match.groupValues[4].toInt()
    return buildList {
        if (days > 0) add("${days}d")
        if (hours > 0) add("${hours}h")
        if (minutes > 0) add("${minutes}m")
        if (days == 0L && hours == 0L && seconds > 0) add("${seconds}s")
    }.joinToString(" ").ifEmpty { "Less than 1s" }
}
