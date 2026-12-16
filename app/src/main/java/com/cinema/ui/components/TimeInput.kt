package com.cinema.ui.components

/** "1:02:03", "12:30" or a bare number of minutes → milliseconds, or null when it cannot be read. */
fun parseTimeInput(text: String): Long? {
    val parts = text.trim().split(":").map { it.trim().toLongOrNull() ?: return null }
    if (parts.isEmpty() || parts.any { it < 0 }) return null
    val seconds = when (parts.size) {
        1 -> parts[0] * 60
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> return null
    }
    return seconds * 1000L
}
