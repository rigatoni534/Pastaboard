package com.rigatoni534.pastaboard.text

/**
 * Experimental autopunctuation (opt-in). Small, predictable rules applied when you finish a word
 * or a sentence:
 *  - apostrophes in contractions ("dont" → "don't", "cant" → "can't") and a capital I ("i'm" → "I'm");
 *  - commas after opening words and phrases ("Yes, ...", "By the way, ...") and before "but",
 *    "although" and the like in longer sentences;
 *  - a question mark instead of a period when the sentence is a question: on double space, when you
 *    type a period, and when you press enter / send.
 */
object Autopunct {
    /**
     * Missing apostrophes. Includes ones autocorrect already fixes (so they work with it off) and
     * ones it leaves alone because they're rare real words ("cant", "wont"). Common words that
     * would be wrong to change ("well", "were", "its", "ill", "lets", "shed") aren't here.
     */
    val contractions = mapOf(
        "cant" to "can't", "wont" to "won't", "dont" to "don't", "doesnt" to "doesn't", "didnt" to "didn't",
        "isnt" to "isn't", "arent" to "aren't", "wasnt" to "wasn't", "werent" to "weren't",
        "havent" to "haven't", "hasnt" to "hasn't", "hadnt" to "hadn't",
        "wouldnt" to "wouldn't", "couldnt" to "couldn't", "shouldnt" to "shouldn't",
        "mustnt" to "mustn't", "neednt" to "needn't", "mightnt" to "mightn't", "aint" to "ain't",
        "im" to "I'm", "ive" to "I've", "youre" to "you're", "youve" to "you've", "youll" to "you'll", "youd" to "you'd",
        "theyre" to "they're", "theyve" to "they've", "theyll" to "they'll", "theyd" to "they'd",
        "weve" to "we've", "hes" to "he's", "hed" to "he'd", "shes" to "she's",
        "thats" to "that's", "whats" to "what's", "wheres" to "where's", "heres" to "here's", "theres" to "there's",
        "whos" to "who's", "hows" to "how's", "whens" to "when's", "whys" to "why's",
        "itll" to "it'll", "thatll" to "that'll", "therell" to "there'll", "wholl" to "who'll", "whatll" to "what'll",
        "itd" to "it'd", "thatd" to "that'd", "whod" to "who'd", "whatd" to "what'd",
        "wouldve" to "would've", "couldve" to "could've", "shouldve" to "should've", "mightve" to "might've", "mustve" to "must've",
        "yall" to "y'all", "oclock" to "o'clock", "maam" to "ma'am",
    )

    /** "i", "i'm", "i'll", ... always get a capital I. */
    private val capitalI = mapOf("i" to "I", "i'm" to "I'm", "i've" to "I've", "i'll" to "I'll", "i'd" to "I'd")

    /** What [word] should become (contraction or capital I), keeping your capitals, or null. */
    fun fixWord(word: String): String? {
        val lower = word.lowercase()
        capitalI[lower]?.let { return it }
        val fixed = contractions[lower] ?: return null
        return Corrector.matchCase(fixed, word)
    }

    /** Opening words followed by a comma: "Yes, I can", "Actually, ...". */
    private val introWords = setOf(
        "yes", "yeah", "yep", "yup", "nope", "okay", "ok", "oh", "hey", "however", "also", "anyway", "anyways",
        "actually", "honestly", "unfortunately", "fortunately", "basically", "sadly", "luckily", "thankfully",
        "finally", "apparently", "obviously", "seriously", "meanwhile", "otherwise", "alright", "besides",
        "therefore", "nevertheless", "nonetheless", "consequently", "furthermore", "moreover", "additionally",
        "hopefully", "instead", "regardless", "personally", "frankly", "ideally", "surprisingly", "interestingly",
        "similarly", "likewise", "lastly", "firstly", "secondly", "originally", "eventually", "ultimately",
        "wow", "oops", "ugh", "hmm", "um", "uh", "ah", "aw", "welp", "lol", "omg", "btw", "tbh", "imo",
    )

    /** Opening phrases followed by a comma: "By the way, ...", "On the other hand, ...". */
    private val introPhrases = listOf(
        "by the way", "in fact", "of course", "for example", "for instance", "in addition", "in other words",
        "on the other hand", "as a result", "after all", "to be honest", "in my opinion", "first of all",
        "in conclusion", "even so", "that said", "on top of that", "all in all", "in the end", "at the same time",
        "in any case", "in that case", "just kidding", "no worries", "oh well", "oh no", "oh yeah", "oh wait",
        "to be fair", "in short", "as usual", "if not", "if so", "if possible", "thank you", "thanks again",
        "good morning", "good night", "good afternoon", "good evening",
    ).map { it.split(' ') }

    /** Words that get a comma before them in longer sentences: "..., but ...". */
    private val joiners = setOf("but", "although", "whereas", "though")

    private val subjects = setOf(
        "i", "you", "we", "they", "he", "she", "it", "this", "that", "these", "those", "there", "anyone", "anybody",
        "someone", "somebody", "everyone", "everybody", "anything", "something", "everything", "the", "a", "an",
        "your", "my", "his", "her", "their", "our", "its", "u", "ya", "y'all", "people", "mom", "dad", "we're",
    )

    /** Asked with these, it's a question no matter what follows ("What time is it"). */
    private val questionWords = setOf(
        "what", "why", "how", "where", "when", "who", "whom", "whose", "which",
        "what's", "how's", "where's", "who's", "when's", "why's", "how'd", "where'd", "who'd", "what'd",
        "what're", "how'll", "who'll", "whats", "hows", "wheres", "whos", "wanna", "anyone", "anybody",
    )

    /** Asked with these, it's a question when a subject follows ("Can you", not "Do it"). */
    private val auxiliaries = setOf(
        "is", "are", "am", "was", "were", "can", "could", "would", "will", "should", "shall",
        "do", "does", "did", "have", "has", "had", "may", "might", "must",
        "isn't", "aren't", "wasn't", "weren't", "can't", "couldn't", "wouldn't", "won't",
        "shouldn't", "don't", "doesn't", "didn't", "haven't", "hasn't", "hadn't",
        "r", "ru", "u", "ur",
    )

    /** Endings that turn a statement into a question: "You're coming, aren't you". */
    private val tags = listOf(
        "isn't it", "aren't you", "aren't they", "don't you", "doesn't it", "didn't you", "didn't they",
        "won't you", "can't you", "isn't that", "wasn't it", "shouldn't we", "or not", "huh", "or what",
    ).map { it.split(' ') }

    /** Short endings that only count after a comma: "You're coming, right" (but not "Turn right"). */
    private val commaTags = listOf("right", "ok", "okay", "yeah", "yes", "no", "correct", "agreed")

    /** Statements that start like questions: "What a day", "How nice", "Who cares". */
    private val notQuestions = listOf(
        "what a", "what an", "how nice", "how cool", "how fun", "how sweet", "how lovely", "how about that",
        "who cares", "who knows", "how dare", "do it", "do not", "don't worry", "don't forget",
        // Commands that start like questions: "Have a nice day", "Do the dishes".
        "have a", "have an", "have the", "have your", "have fun", "do the", "do a", "do your", "do this", "do that",
        "don't you dare", "can't wait", "could be", "would be", "will do", "should be fine",
    ).map { it.split(' ') }

    /** The current sentence: text after the last . ! ? or line break. */
    fun currentSentence(before: String): String =
        before.substring(before.indexOfLast { it == '.' || it == '!' || it == '?' || it == '\n' } + 1).trimStart()

    private fun wordsOf(sentence: String) =
        sentence.split(' ').map { it.trim(',', ';', ':', '"', '(', ')').lowercase() }.filter { it.isNotBlank() }

    private fun List<String>.startsWith(prefix: List<String>) = size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
    private fun List<String>.endsWith(suffix: List<String>) = size >= suffix.size && suffix.indices.all { this[size - suffix.size + it] == suffix[it] }

    /**
     * A comma after [word] when it completes an opening word or phrase at the very start of the
     * sentence: "Yes", "By the way", "Of course".
     */
    fun introComma(sentenceBeforeWord: String, word: String): Boolean {
        if (sentenceBeforeWord.trimEnd().endsWith(',')) return false
        val words = wordsOf(sentenceBeforeWord) + word.lowercase()
        if (words.size == 1) return words[0] in introWords
        return introPhrases.any { it.size == words.size && words.startsWith(it) }
    }

    /** "...longer clause but ..." gets a comma before "but" (only in sentences of 3+ words). */
    fun commaBeforeBut(sentenceBeforeWord: String, word: String): Boolean {
        if (word.lowercase() !in joiners) return false
        val trimmed = sentenceBeforeWord.trimEnd()
        val last = trimmed.lastOrNull() ?: return false
        val words = wordsOf(trimmed)
        // "even though", "as though", "and but" don't get one.
        if (words.lastOrNull() in setOf("even", "as", "and", "or", "if")) return false
        return words.size >= 3 && last.isLetterOrDigit()
    }

    fun isQuestion(sentence: String): Boolean {
        val words = wordsOf(sentence)
        if (words.size < 2) return false
        if (notQuestions.any { words.startsWith(it) }) return false
        val first = words[0]
        if (first in questionWords) return true
        if (first in auxiliaries && words[1] in subjects) return true
        // "So are you coming", "And did they", "But why", "Ok so where".
        val opener = words.indexOfFirst { it !in setOf("so", "and", "but", "ok", "okay", "hey", "wait", "also", "then", "um", "oh", "well", "anyway") }
        if (opener in 1 until words.size) {
            val w = words[opener]
            if (w in questionWords) return true
            if (w in auxiliaries && opener + 1 < words.size && words[opener + 1] in subjects) return true
        }
        if (words.size >= 3 && tags.any { words.endsWith(it) }) return true
        val lastComma = sentence.trimEnd().lastIndexOf(',')
        if (lastComma > 0) {
            val after = wordsOf(sentence.substring(lastComma + 1))
            if (after.size == 1 && after[0] in commaTags && words.size >= 3) return true
        }
        return false
    }
}
