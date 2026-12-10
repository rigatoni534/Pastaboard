package com.rigatoni534.pastaboard.ime.emoji

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An emoji's name and search words, from Unicode CLDR (bundled as assets/emoji_names.tsv). */
data class EmojiInfo(val name: String, val keywords: List<String>)

/** Emoji names and keyword search. */
object EmojiSearch {
    @Volatile private var data: Map<String, EmojiInfo>? = null

    private fun norm(e: String) = e.replace("️", "")

    suspend fun load(context: Context): Map<String, EmojiInfo> = data ?: withContext(Dispatchers.IO) {
        data ?: context.assets.open("emoji_names.tsv").bufferedReader().useLines { lines ->
            lines.mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 2) null
                else parts[0] to EmojiInfo(parts[1], parts.getOrNull(2)?.split('|')?.filter(String::isNotEmpty).orEmpty())
            }.toMap()
        }.also { data = it }
    }

    /** The emoji's name ("dog face"), if known. Skin tones and the like fall back to the plain emoji's name. */
    fun info(emoji: String): EmojiInfo? {
        val d = data ?: return null
        val n = norm(emoji)
        return d[n] ?: d[stripTones(n)]
    }

    private fun stripTones(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            if (cp !in 0x1F3FB..0x1F3FF) sb.appendCodePoint(cp)
            i += Character.charCount(cp)
        }
        return sb.toString()
    }

    /**
     * Emojis matching [query], best first. Every word of the query has to match the start of a word
     * in the name or a keyword; matches on the name count most.
     */
    fun search(query: String, available: List<Emoji>, limit: Int = 60): List<Emoji> {
        val d = data ?: return emptyList()
        val words = query.lowercase().split(' ').filter(String::isNotBlank)
        if (words.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<Emoji, Int>>()
        for (e in available) {
            val info = d[norm(e.base)] ?: continue
            val name = info.name.lowercase()
            val nameWords = name.split(' ', '-', ':')
            var score = 0
            var all = true
            for (w in words) {
                val s = when {
                    name == w -> 100
                    nameWords.any { it == w } -> 40
                    nameWords.any { it.startsWith(w) } -> 25
                    info.keywords.any { it.equals(w, ignoreCase = true) } -> 18
                    info.keywords.any { it.lowercase().startsWith(w) } -> 10
                    w.length >= 3 && name.contains(w) -> 4
                    else -> 0
                }
                if (s == 0) { all = false; break }
                score += s
            }
            if (!all) continue
            // Shorter names are usually the plainer, likelier pick ("dog" before "service dog").
            scored += e to (score * 100 - name.length)
        }
        return scored.sortedByDescending { it.second }.take(limit).map { it.first }
    }
}
