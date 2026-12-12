package com.imhamiddev.musicplayer.data

import android.content.Context
import android.net.Uri
import java.io.File

/** One line of lyrics; [timeMs] is -1 when the file has no timestamps (plain text). */
data class LyricLine(val timeMs: Long, val text: String)

/**
 * Lyrics from `.lrc` files. A copy attached inside the app wins; otherwise a `.lrc` with the same
 * name next to the song is used when the system lets the app read it.
 */
object Lyrics {
    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]""")
    private val offsetTag = Regex("""\[offset:\s*(-?\d+)\]""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): List<LyricLine> {
        val text = raw.removePrefix("\uFEFF")
        val synced = stamp.containsMatchIn(text)
        val out = ArrayList<LyricLine>()
        var offset = 0L
        for (line in text.lineSequence()) {
            val t = line.trim()
            if (t.isEmpty()) continue
            if (!synced) {
                out.add(LyricLine(-1L, t))
                continue
            }
            val marks = stamp.findAll(t).toList()
            if (marks.isEmpty()) {
                offsetTag.find(t)?.let { offset = it.groupValues[1].toLongOrNull() ?: 0L }
                continue
            }
            val words = t.substring(marks.last().range.last + 1).trim()
            if (words.isEmpty()) continue
            for (m in marks) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3].padEnd(3, '0').take(3).toLong()
                out.add(LyricLine(min * 60_000L + sec * 1000L + frac, words))
            }
        }
        if (!synced) return out
        return out.sortedBy { it.timeMs }.map { LyricLine((it.timeMs + offset).coerceAtLeast(0L), it.text) }
    }

    private fun attachedFile(ctx: Context, songId: Long) = File(File(ctx.filesDir, "lyrics"), "$songId.lrc")

    fun load(ctx: Context, song: Song): List<LyricLine>? {
        val candidates = listOf(attachedFile(ctx, song.id), File(song.path.substringBeforeLast('.') + ".lrc"))
        for (f in candidates) {
            val raw = runCatching { if (f.isFile && f.canRead()) f.readText() else null }.getOrNull() ?: continue
            val lines = parse(raw)
            if (lines.isNotEmpty()) return lines
        }
        return null
    }

    /** Copies a picked `.lrc` into the app so it can always be read later. */
    fun attach(ctx: Context, song: Song, uri: Uri): Boolean = runCatching {
        val raw = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return false
        if (parse(raw).isEmpty()) return false
        val f = attachedFile(ctx, song.id)
        f.parentFile?.mkdirs()
        f.writeText(raw)
        true
    }.getOrDefault(false)
}
