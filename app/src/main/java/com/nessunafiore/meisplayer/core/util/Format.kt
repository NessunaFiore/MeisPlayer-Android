package com.nessunafiore.meisplayer.core.util

import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%d:%02d", m, s)
}

/** Lo que dura una lista: «1 h 5 min». Con [partial] falta sumar alguna canción sin duración conocida. */
fun formatLength(ms: Long, partial: Boolean = false): String {
    val minutes = (ms + 30_000) / 60_000
    val text = when {
        minutes >= 60 -> "${minutes / 60} h" + if (minutes % 60 > 0) " ${minutes % 60} min" else ""
        minutes > 0 -> "$minutes min"
        else -> "${ms / 1000} s"
    }
    return if (partial) "$text +" else text
}

/** Tamaño de archivo en KB, MB o GB. */
fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        mb >= 1024 -> String.format(Locale.ROOT, "%.2f GB", mb / 1024)
        mb >= 1 -> String.format(Locale.ROOT, "%.1f MB", mb)
        else -> "${bytes / 1024} KB"
    }
}

/** Quita acentos y signos para comparar títulos. */
fun normalize(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
