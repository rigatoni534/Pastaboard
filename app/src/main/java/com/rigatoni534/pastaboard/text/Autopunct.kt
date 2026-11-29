package com.rigatoni534.pastaboard.text

/**
 * Experimental autopunctuation (opt-in). Small, predictable rules applied when you finish a word:
 * contractions that are also rare real words, commas after common opening words and before "but",
 * and a question mark instead of a period for questions.
 */
object Autopunct {
    /** Missing-apostrophe words that autocorrect leaves alone because they're (rare) real words. */
    val contractions = mapOf(
        "cant" to "can't",
        "wont" to "won't",
        "hed" to "he'd",
        "theyll" to "they'll",
        "youd" to "you'd",
    )

    /** Opening words followed by a comma: "Yes, I can", "Actually, ...". */
    private val introWords = setOf(
        "yes", "yeah", "yep", "nope", "okay", "ok", "oh", "hey", "however", "also", "anyway",
        "actually", "honestly", "unfortunately", "fortunately", "basically", "sadly", "luckily",
        "finally", "apparently", "obviously", "seriously", "meanwhile", "otherwise",
    )

    private val questionStarters = setOf(
        "what", "why", "how", "where", "when", "who", "whom", "whose", "which",
        "is", "are", "am", "was", "were", "can", "could", "would", "will", "should", "shall",
        "do", "does", "did", "have", "has", "had", "may", "might",
        "isn't", "aren't", "wasn't", "weren't", "can't", "couldn't", "wouldn't", "won't",
        "shouldn't", "don't", "doesn't", "didn't", "haven't", "hasn't",
    )

    /** The current sentence: text after the last . ! ? or line break. */
    fun currentSentence(before: String): String =
        before.substring(before.indexOfLast { it == '.' || it == '!' || it == '?' || it == '\n' } + 1).trimStart()

    private fun wordsOf(sentence: String) = sentence.split(' ').filter { it.isNotBlank() }

    /** Adds a comma after [word] if it's an opening word at the very start of the sentence. */
    fun introComma(sentenceBeforeWord: String, word: String): Boolean =
        wordsOf(sentenceBeforeWord).isEmpty() && word.lowercase() in introWords

    /** "...longer clause but ..." gets a comma before "but" (only in sentences of 3+ words). */
    fun commaBeforeBut(sentenceBeforeWord: String, word: String): Boolean {
        if (!word.equals("but", ignoreCase = true)) return false
        val trimmed = sentenceBeforeWord.trimEnd()
        val last = trimmed.lastOrNull() ?: return false
        return wordsOf(trimmed).size >= 3 && last.isLetterOrDigit()
    }

    fun isQuestion(sentence: String): Boolean =
        wordsOf(sentence).firstOrNull()?.lowercase()?.trim(',') in questionStarters
}
