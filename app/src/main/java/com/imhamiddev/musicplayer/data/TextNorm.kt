package com.imhamiddev.musicplayer.data

import java.text.Normalizer

/**
 * A forgiving form of [this] for searching: lower case, no accents or Arabic marks, Arabic letter
 * variants folded into the Persian ones (ي→ی, ك→ک …), Arabic/Persian digits turned into 0-9, and no
 * zero-width joiners. Both the query and the song text go through it, so they always meet in the middle.
 */
fun String.searchKey(): String {
    val sb = StringBuilder(length)
    for (ch in Normalizer.normalize(this, Normalizer.Form.NFD)) {
        when {
            ch in '\u0300'..'\u036F' -> Unit
            ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640' || ch == '\u200C' || ch == '\u200D' -> Unit
            ch == '\u064A' || ch == '\u0649' -> sb.append('\u06CC')
            ch == '\u0643' -> sb.append('\u06A9')
            ch == '\u0629' -> sb.append('\u0647')
            ch == '\u0623' || ch == '\u0625' || ch == '\u0622' -> sb.append('\u0627')
            ch in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
            ch in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
            else -> sb.append(ch.lowercaseChar())
        }
    }
    return sb.toString()
}
