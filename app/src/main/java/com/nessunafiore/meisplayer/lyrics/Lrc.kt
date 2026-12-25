package com.nessunafiore.meisplayer.lyrics

data class LyricLine(val timeMs: Long, val text: String)
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean, val offsetMs: Long = 0)

/** Analizador LRC: [mm:ss.xx], varias marcas por línea y la etiqueta [offset:]. */
object Lrc {
    /** Las líneas se activan un poco antes de su marca: compensa el retraso de refresco y de lectura. */
    private const val LEAD_MS = 250L
    private val stamp = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val offsetTag = Regex("\\[offset:\\s*(-?\\d+)\\s*]", RegexOption.IGNORE_CASE)

    fun parse(text: String): Lyrics {
        val offset = offsetTag.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val lines = ArrayList<LyricLine>()
        for (raw in text.lineSequence()) {
            val marks = stamp.findAll(raw).toList()
            if (marks.isEmpty()) continue
            val body = raw.substring(marks.last().range.last + 1).replace(Regex("<\\d+:\\d+(?:[.:]\\d+)?>"), "").trim()
            for (m in marks) {
                val (mm, ss, frac) = m.destructured
                val fracMs = if (frac.isEmpty()) 0L else (frac.padEnd(3, '0').take(3)).toLong()
                lines.add(LyricLine(mm.toLong() * 60_000 + ss.toLong() * 1000 + fracMs, body))
            }
        }
        if (lines.isEmpty()) return plain(text)
        return Lyrics(lines.sortedBy { it.timeMs }, true, offset)
    }

    fun plain(text: String): Lyrics =
        Lyrics(text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { LyricLine(0, it) }, false)

    /** Índice de la línea activa para una posición (con desfase del usuario). */
    fun activeIndex(l: Lyrics, positionMs: Long, extraOffsetMs: Long): Int {
        if (!l.synced) return -1
        val t = positionMs + l.offsetMs + extraOffsetMs + LEAD_MS
        var lo = 0; var hi = l.lines.lastIndex; var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (l.lines[mid].timeMs <= t) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }
}
