package com.dama.editor.util

import java.util.Locale

/** Formats milliseconds as m:ss or h:mm:ss. */
fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0) / 1000).toInt()
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

/** Formats milliseconds as m:ss.mmm for the fine timeline readout. */
fun formatTimeFine(ms: Long): String {
    val safe = ms.coerceAtLeast(0)
    val totalSeconds = (safe / 1000).toInt()
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    val cs = (safe % 1000) / 10
    return String.format(Locale.US, "%d:%02d.%02d", m, s, cs)
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0)
    else -> String.format(Locale.US, "%d KB", bytes / 1000)
}
