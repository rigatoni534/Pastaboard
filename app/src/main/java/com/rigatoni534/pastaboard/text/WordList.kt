package com.rigatoni534.pastaboard.text

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Your own words as plain text, one per line, so any app can make or read the list. */
object WordList {
    /** [words] are ready to add; [skipped] weren't words; [notSwiped] of [words] can only be tapped out. */
    class Parsed(val words: List<String>, val skipped: Int, val notSwiped: Int)

    private const val MaxLength = 30
    private const val MaxChars = 1_000_000
    private val Separators = Regex("[\\s,;]+")

    /** Reads words split by lines, spaces, commas or semicolons. Lines starting with # are comments. */
    fun parse(text: String): Parsed {
        val found = LinkedHashMap<String, String>()
        var skipped = 0
        for (line in text.removePrefix("\uFEFF").lineSequence()) {
            if (line.trimStart().startsWith("#")) continue
            for (raw in line.split(Separators)) {
                if (raw.isEmpty()) continue
                val word = raw.replace('’', '\'').trim { !it.isLetter() }
                if (word.length !in 2..MaxLength || word.any { !it.isLetter() && it != '\'' }) skipped++
                else found.putIfAbsent(word.lowercase(), word)
            }
        }
        val words = found.values.toList()
        return Parsed(words, skipped, words.count { GlideDecoder.traceOf(it).isEmpty() })
    }

    /** What to tell you about words that didn't fully work, or null if they all did. */
    fun problem(p: Parsed): String? = listOfNotNull(
        if (p.skipped > 0) "Skipped ${p.skipped} that ${if (p.skipped == 1) "isn't a word" else "aren't words"} (letters only, 2 to $MaxLength)" else null,
        if (p.notSwiped > 0) "${p.notSwiped} can be typed but not swiped" else null,
    ).joinToString(". ").ifEmpty { null }

    fun format(words: List<String>): String = words.joinToString("\n", postfix = "\n")

    fun suggestedName(): String = "Pastaboard-words-${java.time.LocalDate.now()}.txt"

    fun read(context: Context, uri: Uri): Parsed {
        val input = context.contentResolver.openInputStream(uri) ?: error("couldn't open it")
        val text = StringBuilder()
        input.bufferedReader().use { r ->
            val buf = CharArray(16 * 1024)
            while (true) {
                val n = r.read(buf)
                if (n < 0) break
                text.appendRange(buf, 0, n)
                require(text.length <= MaxChars) { "it's too big" }
            }
        }
        return parse(text.toString())
    }

    fun write(context: Context, uri: Uri, words: List<String>) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("couldn't open the file")
        out.bufferedWriter().use { it.write(format(words)) }
    }

    fun share(context: Context, words: List<String>) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Pastaboard words")
            .putExtra(Intent.EXTRA_TEXT, format(words))
        context.startActivity(Intent.createChooser(send, "Share your words").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
