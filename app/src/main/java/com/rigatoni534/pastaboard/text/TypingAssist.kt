package com.rigatoni534.pastaboard.text

import android.content.Context
import android.os.SystemClock
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rigatoni534.pastaboard.ime.TouchSample
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Everything that edits text around the word you're typing: suggestions, autocorrect (with
 * backspace-to-undo), auto-capitalization, double-space period, and experimental autopunctuation.
 */
class TypingAssist(
    context: Context,
    private val scope: CoroutineScope,
    private val connection: () -> InputConnection?,
) {
    var settings = KeyboardSettings()
    /** Off in password, email, URL and "no suggestions" fields. */
    var correctionAllowed = true
    /** Off in password / incognito fields: nothing is remembered there. */
    var learningAllowed = true
    /** The field's input type, for auto-capitalization. */
    var inputType = 0
    /** Modules (e.g. Text Expander) may replace a finished word. */
    var wordHook: ((String) -> String?)? = null

    /** Shown in the toolbar while a word is being typed (null = show the tools). */
    var suggestions by mutableStateOf<Suggestions?>(null)
        private set
    /** True when the next letter should be capitalized (sentence start). */
    var capsRequested by mutableStateOf(false)
        private set

    private val userWords = UserWords(context)
    private var corrector: Corrector? = null
    private var suggestionsFor = ""
    /** One touch per letter of the current word (null for letters we didn't see typed). */
    private val taps = ArrayList<TouchSample?>()
    /** original word, inserted text, what followed it — so backspace can undo an autocorrection. */
    private var lastCorrection: Triple<String, String, String>? = null
    private var lastSpaceAt = 0L
    private var job: Job? = null

    val learnedWordCount: Int get() = userWords.size

    init {
        scope.launch { corrector = Corrector(Dictionary.load(context), userWords) }
    }

    fun clearLearnedWords() = userWords.clear()

    // ---- Called by the service ---------------------------------------------------------------

    fun onLetterTapped(sample: TouchSample?) {
        taps += sample
    }

    /** Call after any key other than backspace (which has its own undo handling). */
    fun onOtherKey() {
        lastCorrection = null
    }

    fun reset() {
        taps.clear()
        lastCorrection = null
        suggestions = null
        suggestionsFor = ""
        job?.cancel()
    }

    /** Re-reads the text around the cursor: updates suggestions and auto-caps. */
    fun refresh() {
        val ic = connection() ?: return
        capsRequested = settings.autoCapitalize && correctionAllowed && inputType != 0 &&
            ic.getCursorCapsMode(inputType) != 0
        val word = currentWord(ic)
        if (taps.size != word.length) {
            // The cursor moved or text changed some other way: we no longer know the taps.
            if (word.isEmpty()) taps.clear() else while (taps.size > word.length) taps.removeAt(taps.lastIndex)
        }
        if (word.isEmpty() || !settings.suggestions || !correctionAllowed) {
            suggestions = null
            suggestionsFor = ""
            return
        }
        val c = corrector ?: return
        val tapsCopy = taps.takeIf { it.size == word.length }?.toList()
        job?.cancel()
        job = scope.launch {
            val s = withContext(Dispatchers.Default) { c.suggest(word, tapsCopy) }
            suggestions = s
            suggestionsFor = word
        }
    }

    /**
     * Before a space or punctuation [separator] is typed: autocorrect the finished word, apply
     * autopunctuation and double-space period. Returns true if it already typed [separator].
     */
    fun finishWord(separator: String): Boolean {
        val ic = connection() ?: return false
        val before = ic.getTextBeforeCursor(400, 0)?.toString() ?: ""
        val word = before.takeLastWhile { it.isLetter() || it == '\'' }
        val now = SystemClock.uptimeMillis()

        // Double space -> ". " (or "? " for questions with autopunctuation).
        if (separator == " " && word.isEmpty() && settings.doubleSpacePeriod && correctionAllowed &&
            now - lastSpaceAt < DoubleSpaceMs && before.endsWith(" ") &&
            before.dropLast(1).lastOrNull()?.isLetterOrDigit() == true
        ) {
            val sentence = Autopunct.currentSentence(before)
            val end = if (settings.autopunctuation && Autopunct.isQuestion(sentence)) "?" else "."
            ic.beginBatchEdit()
            ic.deleteSurroundingText(1, 0)
            ic.commitText("$end ", 1)
            ic.endBatchEdit()
            lastSpaceAt = 0L
            finish()
            return true
        }
        lastSpaceAt = if (separator == " ") now else 0L
        if (word.isEmpty() || !correctionAllowed) {
            finish()
            return false
        }

        var replacement = word
        val hooked = wordHook?.invoke(word)
        if (hooked != null) {
            replacement = hooked
        } else if (settings.autocorrect) {
            val tapsCopy = taps.takeIf { it.size == word.length }?.toList()
            val s = if (suggestionsFor == word) suggestions else corrector?.suggest(word, tapsCopy)
            s?.autocorrect?.let { replacement = it }
        }

        var extraBefore = "" // text to put before the word (", " before "but")
        var deleteBefore = 0 // characters before the word to replace
        if (settings.autopunctuation && separator == " ") {
            Autopunct.contractions[replacement.lowercase()]?.let { replacement = Corrector.matchCase(it, replacement) }
            val sentenceBefore = Autopunct.currentSentence(before.dropLast(word.length))
            if (Autopunct.introComma(sentenceBefore, replacement)) replacement += ","
            if (Autopunct.commaBeforeBut(sentenceBefore, replacement)) {
                val spaces = before.dropLast(word.length).takeLastWhile { it == ' ' }.length
                deleteBefore = spaces
                extraBefore = ", "
            }
        }

        if (replacement == word && extraBefore.isEmpty()) {
            finish()
            return false
        }
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length + deleteBefore, 0)
        ic.commitText(extraBefore + replacement + separator, 1)
        ic.endBatchEdit()
        lastCorrection = Triple(word, extraBefore + replacement, separator).takeIf { replacement != word }
        finish()
        return true
    }

    /** Backspace right after an autocorrection puts your word back (and remembers it). */
    fun onBackspace(): Boolean {
        val (original, inserted, separator) = lastCorrection ?: return false
        lastCorrection = null
        val ic = connection() ?: return false
        val tail = inserted + separator
        if (ic.getTextBeforeCursor(tail.length, 0)?.toString() != tail) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(tail.length, 0)
        ic.commitText(original, 1)
        ic.endBatchEdit()
        if (learningAllowed) userWords.add(original)
        return true
    }

    /** A word tapped in the suggestion strip replaces the word being typed. */
    fun pick(word: String) {
        if (word.isEmpty()) return
        val ic = connection() ?: return
        val typed = currentWord(ic)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(typed.length, 0)
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
        // Choosing your own unknown spelling teaches it.
        if (learningAllowed && word == typed && corrector?.isKnown(word) == false) userWords.add(word)
        lastSpaceAt = SystemClock.uptimeMillis()
        finish()
    }

    private fun finish() {
        taps.clear()
        suggestions = null
        suggestionsFor = ""
    }

    private fun currentWord(ic: InputConnection): String {
        val before = ic.getTextBeforeCursor(48, 0)?.toString() ?: return ""
        return before.takeLastWhile { it.isLetter() || it == '\'' }.trimStart('\'')
    }

    private companion object {
        const val DoubleSpaceMs = 1500L
    }
}
