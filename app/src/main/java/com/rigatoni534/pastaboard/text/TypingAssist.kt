package com.rigatoni534.pastaboard.text

import android.content.Context
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rigatoni534.pastaboard.ime.GlideCaps
import com.rigatoni534.pastaboard.ime.LetterLayouts
import com.rigatoni534.pastaboard.ime.TouchSample
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Something autocorrect or autopunctuation did, kept in memory only so you can say it was wrong. */
data class TextChange(
    val id: Long,
    val typed: String,
    val became: String,
    /** Autopunctuation added [became]; otherwise autocorrect changed [typed]. */
    val punctuation: Boolean = false,
    val wrong: Boolean = false,
    /** What to teach autopunctuation. */
    internal val markKey: String = "",
)

/** A slip, for the typing stats. Only ever counted. */
enum class Mistake { Autocorrected, Undone, Fixed }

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
        set(value) {
            field = value
            corrector?.layout = LetterLayouts.byId(value.letterLayout)
            prepareGlide()
        }
    /** Off in password, email, URL and "no suggestions" fields. */
    var correctionAllowed = true
    /** Off in password / incognito fields: nothing is remembered there. */
    var learningAllowed = true
    /** The field's input type, for auto-capitalization. */
    var inputType = 0
    /** Autopunctuation may end a question with "?" when enter / send is pressed (not in search boxes). */
    var questionOnEnter = true
    /** Modules (e.g. Text Expander) may replace a finished word. */
    var wordHook: ((String) -> String?)? = null
    /**
     * A tap turned out to be meant for a different letter (you fixed the word later, picked a
     * suggestion, or kept an autocorrection). Hooked up to the hitbox learner.
     */
    var onRelabel: ((TouchSample, String, Float) -> Unit)? = null

    /** Counts slips for the stats. */
    var onMistake: ((Mistake) -> Unit)? = null

    /** The last few changes, oldest first, for the Feedback tool. Never saved, never from private fields. */
    val changes = mutableStateListOf<TextChange>()
    private var nextChange = 0L

    private fun noteChange(typed: String, became: String, markKey: String = "") {
        if (!settings.feedbackTool || !learningAllowed) return
        changes += TextChange(nextChange++, typed, became, punctuation = markKey.isNotEmpty(), markKey = markKey)
        while (changes.size > MaxChanges) changes.removeAt(0)
    }

    /** You said [change] was wrong: put back what you typed if it's still there, and don't do it again. */
    fun markWrong(change: TextChange, neverUse: Boolean) {
        val i = changes.indexOfFirst { it.id == change.id }
        if (i < 0 || changes[i].wrong) return
        changes[i] = change.copy(wrong = true)
        if (change.punctuation) {
            punctLearning.edit().putInt(change.markKey, punctLearning.getInt(change.markKey, 0) + 1).apply()
            return
        }
        userWords.add(change.typed)
        userFixes.reject(change.typed, change.became)
        if (neverUse) userFixes.block(change.became)
        onMistake?.invoke(Mistake.Undone)
        recent.removeAll { it.typed == change.typed && it.shown == change.became }
        lastCorrection = null
        val ic = connection() ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) return
        val before = ic.getTextBeforeCursor(400, 0)?.toString() ?: return
        val at = Regex("(?<![\\p{L}'])" + Regex.escape(change.became) + "(?![\\p{L}'])").findAll(before).lastOrNull()?.range?.first ?: return
        val tail = before.substring(at)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(tail.length, 0)
        ic.commitText(change.typed + tail.substring(change.became.length), 1)
        ic.endBatchEdit()
    }

    /** Shown in the toolbar while a word is being typed (null = show the tools). */
    var suggestions by mutableStateOf<Suggestions?>(null)
        private set
    /** True when the next letter should be capitalized (sentence start). */
    var capsRequested by mutableStateOf(false)
        private set

    private val userWords = UserWords.get(context)
    private val userFixes = UserCorrections.get(context)

    /**
     * Autopunctuation learns from backspace. Each place it adds a mark (a comma after "Yes", "?"
     * on a question starting with "how") has a level: delete what it added and the next try uses
     * the next mark in line; keep one and it stays; delete enough and it just types what you type.
     */
    private val punctLearning = context.applicationContext.getSharedPreferences("autopunct_learning", Context.MODE_PRIVATE)
    private class AutoMark(val key: String, val mark: String)
    /** The mark autopunctuation just added, watched until you type something else. */
    private var lastAuto: AutoMark? = null

    private fun markFor(key: String, marks: List<String>): String? = marks.getOrNull(punctLearning.getInt(key, 0))

    private fun rejectMark(a: AutoMark) {
        if (!learningAllowed) return
        punctLearning.edit().putInt(a.key, punctLearning.getInt(a.key, 0) + 1).apply()
    }

    /** How a question should end, given you typed [typed] (or "" for enter): "?" unless you taught it otherwise. */
    private fun questionEnd(sentence: String, typed: String): String {
        val first = sentence.trim().substringBefore(' ').lowercase().trim(',', '"')
        val key = "q:$first"
        val mark = markFor(key, QuestionMarks) ?: return typed
        lastAuto = AutoMark(key, mark)
        return mark
    }

    fun forgetPunctuationLearning() {
        punctLearning.edit().clear().apply()
    }

    /** A finished word we keep an eye on, in case you go back and fix it. */
    private class RecentWord(
        /** Where the word starts in the text field. */
        var start: Int,
        /** What you typed. */
        val typed: String,
        /** What ended up in the text (after autocorrect). */
        val shown: String,
        /** One touch per letter of [typed]. */
        val taps: List<TouchSample?>,
        val autocorrected: Boolean,
    )
    private val recent = ArrayList<RecentWord>()
    /** Text length and cursor at the last check, to tell where an edit happened. */
    private var lastLength = -1
    private var lastCursor = -1
    private var corrector: Corrector? = null
    private var suggestionsFor = ""
    /** One touch per letter of the current word (null for letters we didn't see typed). */
    private val taps = ArrayList<TouchSample?>()
    /** original word, inserted text, what followed it — so backspace can undo an autocorrection. */
    private var lastCorrection: Triple<String, String, String>? = null
    private var lastSpaceAt = 0L
    /** The space after the last word was put there by picking a suggestion, not typed. */
    private var autoSpace = false
    private var job: Job? = null

    private var dictionary: Dictionary? = null
    /** Built the first time glide typing is on: it takes a moment and some memory. */
    private var glide: GlideDecoder? = null
    private var preparingGlide = false

    val learnedWordCount: Int get() = userWords.size

    // ---- Autocomplete ---------------------------------------------------------------------------

    private val phrases = PhraseStore(context.applicationContext.getSharedPreferences("user_phrases", Context.MODE_PRIVATE))
    /** The gray text shown after the cursor ("" = none). It's composing text in the field. */
    var ghost = ""
        private set
    private var ghostJob: Job? = null
    /** Text you swiped a suggestion away at: don't offer it there again. */
    private var declinedAt: String? = null

    /** Offers the rest of the word or phrase once you pause. */
    private fun scheduleGhost(before: String) {
        ghostJob?.cancel()
        if (!settings.autocomplete || !correctionAllowed || !learningAllowed || before.isEmpty() || before == declinedAt) return
        ghostJob = scope.launch {
            delay(GhostDelayMs)
            val ic = connection() ?: return@launch
            if (!ic.getSelectedText(0).isNullOrEmpty() || !ic.getTextAfterCursor(1, 0).isNullOrEmpty()) return@launch
            if (ic.getTextBeforeCursor(200, 0)?.toString() != before) return@launch
            val text = Predictor(dictionary, phrases).complete(before, userWords.all()) ?: return@launch
            val gray = SpannableString(text).apply { setSpan(ForegroundColorSpan(GhostColor), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            ghost = text
            ic.setComposingText(gray, 0) // 0: the cursor stays in front of it
            // Taken away again after a while, so it can't be sent by accident.
            delay(GhostStaysMs)
            clearGhost()
        }
    }

    /** With autocomplete on, autocorrect agrees with it. */
    private fun finishing(s: Suggestions, before: String, word: String) =
        if (settings.autocomplete && learningAllowed) Predictor(dictionary, phrases).finishing(s, before, word, userWords.all()) else s

    /** Removes the gray text. Call before anything else edits the field. */
    fun clearGhost() {
        ghostJob?.cancel()
        if (ghost.isEmpty()) return
        ghost = ""
        connection()?.setComposingText("", 1)
        connection()?.finishComposingText()
    }

    fun acceptGhost() {
        val text = ghost
        if (text.isEmpty()) return
        ghostJob?.cancel()
        ghost = ""
        connection()?.commitText(text, 1)
    }

    fun declineGhost() {
        declinedAt = connection()?.getTextBeforeCursor(200, 0)?.toString()
        clearGhost()
    }

    /** The cursor or composing region changed while gray text was showing. */
    fun onSelectionMoved(cursor: Int, composingStart: Int) {
        if (ghost.isEmpty() || cursor == composingStart) return
        val ic = connection() ?: return
        if (composingStart < 0) {
            // The app turned it into real text: take it back out.
            if (ic.getTextAfterCursor(ghost.length, 0)?.toString() == ghost) ic.deleteSurroundingText(0, ghost.length)
            ghost = ""
            ghostJob?.cancel()
        } else {
            // You tapped somewhere else: remove it and leave the cursor where you put it.
            val length = ghost.length
            val target = if (cursor > composingStart) maxOf(composingStart, cursor - length) else cursor
            clearGhost()
            ic.setSelection(target, target)
        }
    }

    /** Emoji picked from the suggestions, after the word. */
    fun pickEmoji(emoji: String) {
        val ic = connection() ?: return
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        ic.commitText(if (before.isEmpty() || before == " ") "$emoji " else " $emoji", 1)
        finish()
    }

    private fun learnPhrase(before: String, word: String) {
        if (!settings.autocomplete || !learningAllowed) return
        val sentence = before.dropLast(before.takeLastWhile { it.isWordChar() }.length).takeLastWhile { it !in ".!?\n" }
        phrases.learn(Predictor.words(sentence) + word.lowercase())
        phrases.save()
    }

    init {
        scope.launch {
            val dict = Dictionary.load(context)
            dictionary = dict
            corrector = Corrector(dict, userWords, userFixes).also { it.layout = LetterLayouts.byId(settings.letterLayout) }
            prepareGlide()
        }
    }

    // ---- Glide typing --------------------------------------------------------------------------

    /** The word a glide just typed, while it's still right before the cursor. */
    private class Glided(
        /** Everything it added: a space first if one was needed, the word, and a space after. */
        val text: String,
        /** The space put before the word, if any. */
        val lead: String,
        /** What to offer instead: other words, with this one in the middle. */
        val choices: Suggestions,
    )
    private var glided: Glided? = null

    private fun prepareGlide() {
        val dict = dictionary ?: return
        if (!settings.glideTyping || glide != null || preparingGlide) return
        preparingGlide = true
        scope.launch {
            glide = withContext(Dispatchers.Default) { GlideDecoder(dict) }
            preparingGlide = false
        }
    }

    /** Types the word that fits [path] best. Returns it, or null if nothing fits. */
    fun onGlide(path: GlidePath, caps: GlideCaps): String? {
        val decoder = glide ?: return null
        val ic = connection() ?: return null
        val words = decoder.decode(path, extra = userWords.all(), allowed = { !userFixes.isBlocked(it) }).map { w ->
            when (caps) {
                GlideCaps.None -> w
                GlideCaps.First -> w.replaceFirstChar { it.uppercase() }
                GlideCaps.All -> w.uppercase()
            }
        }
        val word = words.firstOrNull() ?: return null
        // Finish a word that was being tapped out, and keep a space between words.
        val before = if (ic.getSelectedText(0).isNullOrEmpty()) ic.getTextBeforeCursor(1, 0)?.lastOrNull() else null
        val lead = if (before != null && (before.isLetterOrDigit() || before in ".,!?;:)\"”%")) " " else ""
        val text = "$lead$word "
        ic.commitText(text, 1)
        finish()
        lastCorrection = null
        lastAuto = null
        lastSpaceAt = 0L
        autoSpace = true
        glided = Glided(text, lead, Suggestions(listOf(words.getOrElse(1) { "" }, word, words.getOrElse(2) { "" }), autocorrect = null))
        suggestions = glided?.choices?.takeIf { settings.suggestions }
        return word
    }

    /** The last glide, if its word is still untouched right before the cursor. */
    private fun currentGlided(ic: InputConnection): Glided? =
        glided?.takeIf { ic.getTextBeforeCursor(it.text.length, 0)?.toString() == it.text }

    fun clearLearnedWords() {
        userWords.clear()
        userFixes.clear()
        phrases.clear()
        forgetPunctuationLearning()
    }

    // ---- Called by the service ---------------------------------------------------------------

    fun onLetterTapped(sample: TouchSample?) {
        taps += sample
    }

    /** Call after any key other than backspace (which has its own undo handling). */
    fun onOtherKey() {
        lastCorrection = null
        // Typed on past it: whatever autopunctuation added stays (and so does what it learned).
        lastAuto = null
    }

    fun reset() {
        clearGhost()
        declinedAt = null
        autoSpace = false
        glided = null
        settleRecent()
        lastLength = -1
        lastCursor = -1
        taps.clear()
        lastCorrection = null
        suggestions = null
        suggestionsFor = ""
        job?.cancel()
    }

    /** Re-reads the text around the cursor: updates suggestions and auto-caps. */
    fun refresh() {
        val ic = connection() ?: return
        if (recent.isNotEmpty()) watchRecent(ic)
        capsRequested = settings.autoCapitalize && correctionAllowed && inputType != 0 &&
            ic.getCursorCapsMode(inputType) != 0
        val word = currentWord(ic)
        if (taps.size != word.length) {
            // The cursor moved or text changed some other way: we no longer know the taps.
            if (word.isEmpty()) taps.clear() else while (taps.size > word.length) taps.removeAt(taps.lastIndex)
        }
        glided = currentGlided(ic)
        val before = ic.getTextBeforeCursor(200, 0)?.toString().orEmpty()
        // With gray text already showing at this spot, leave it be.
        if (ghost.isEmpty()) scheduleGhost(before)
        val emoji = if (settings.emojiSuggestions && correctionAllowed) EmojiSuggest.forWord(EmojiSuggest.lastWord(before)) else emptyList()
        if (word.isEmpty() || !settings.suggestions || !correctionAllowed) {
            job?.cancel()
            // Right after a glide, offer the other words it could have been.
            suggestions = glided?.choices?.takeIf { settings.suggestions }
                ?: emoji.takeIf { it.isNotEmpty() }?.let { Suggestions(listOf("", "", ""), autocorrect = null, emoji = it) }
            suggestionsFor = ""
            return
        }
        val c = corrector ?: return
        val tapsCopy = taps.takeIf { it.size == word.length }?.toList()
        job?.cancel()
        job = scope.launch {
            val s = withContext(Dispatchers.Default) { finishing(c.suggest(word, tapsCopy), before, word) }
            suggestions = s.copy(emoji = emoji)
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

        // A glide already put a space after its word: one you type yourself is that same space.
        val afterGlide = currentGlided(ic) != null
        glided = null
        if (afterGlide && separator == " " && autoSpace) {
            autoSpace = false
            lastSpaceAt = now
            suggestions = null
            return true
        }

        // Double space -> ". " (or "? " for questions with autopunctuation).
        if (separator == " " && word.isEmpty() && settings.doubleSpacePeriod && correctionAllowed &&
            now - lastSpaceAt < DoubleSpaceMs && before.endsWith(" ") &&
            before.dropLast(1).lastOrNull()?.isLetterOrDigit() == true
        ) {
            val sentence = Autopunct.currentSentence(before)
            val end = if (settings.autopunctuation && Autopunct.isQuestion(sentence)) questionEnd(sentence, ".") else "."
            ic.beginBatchEdit()
            ic.deleteSurroundingText(1, 0)
            ic.commitText("$end ", 1)
            ic.endBatchEdit()
            lastSpaceAt = 0L
            finish()
            return true
        }
        lastSpaceAt = if (separator == " ") now else 0L
        val autoSpaced = autoSpace
        autoSpace = false
        if (word.isEmpty() && correctionAllowed) {
            // Punctuation right after a picked suggestion goes against the word: "hello, " not "hello ,".
            val punct = separator.length == 1 && separator[0] in ".,!?;:"
            if (punct && autoSpaced && before.endsWith(" ") && before.dropLast(1).lastOrNull()?.isLetterOrDigit() == true) {
                val sep = questionMark(before.dropLast(1), separator)
                ic.beginBatchEdit()
                ic.deleteSurroundingText(1, 0)
                ic.commitText("$sep ", 1)
                ic.endBatchEdit()
                finish()
                return true
            }
            // Enter / send at the end of a question adds the question mark.
            if (separator == "" && settings.autopunctuation && questionOnEnter) {
                val trimmed = before.trimEnd(' ')
                if (trimmed.lastOrNull()?.isLetterOrDigit() == true && Autopunct.isQuestion(Autopunct.currentSentence(trimmed))) {
                    val end = questionEnd(Autopunct.currentSentence(trimmed), "")
                    if (end.isNotEmpty()) {
                        ic.beginBatchEdit()
                        ic.deleteSurroundingText(before.length - trimmed.length, 0)
                        ic.commitText(end, 1)
                        ic.endBatchEdit()
                    }
                }
            }
        }
        if (word.isEmpty() || !correctionAllowed) {
            finish()
            return false
        }
        val tapsForWord = taps.takeIf { it.size == word.length }?.toList()
        val text = extracted(ic)

        var replacement = word
        var corrected: String? = null
        val hooked = wordHook?.invoke(word)
        if (hooked != null) {
            replacement = hooked
        } else if (settings.autocorrect) {
            val tapsCopy = taps.takeIf { it.size == word.length }?.toList()
            val s = if (suggestionsFor == word) suggestions else corrector?.suggest(word, tapsCopy)?.let { finishing(it, before, word) }
            s?.autocorrect?.let {
                replacement = it
                corrected = it
            }
        }

        var extraBefore = "" // text to put before the word (", " before "but")
        var deleteBefore = 0 // characters before the word to replace
        var sep = separator
        if (settings.autopunctuation) {
            Autopunct.fixWord(replacement)?.let { replacement = it }
            val sentenceBefore = Autopunct.currentSentence(before.dropLast(word.length))
            if (separator == " ") {
                if (Autopunct.introComma(sentenceBefore, replacement)) {
                    val key = "i:" + "$sentenceBefore $replacement".lowercase().split(' ').map { it.trim(',', '"') }.filter(String::isNotBlank).joinToString(" ")
                    markFor(key, IntroMarks)?.let { mark ->
                        replacement += mark
                        lastAuto = AutoMark(key, mark)
                    }
                }
                if (Autopunct.commaBeforeBut(sentenceBefore, replacement)) {
                    val key = "j:" + replacement.lowercase()
                    markFor(key, JoinerMarks)?.let { mark ->
                        val spaces = before.dropLast(word.length).takeLastWhile { it == ' ' }.length
                        deleteBefore = spaces
                        extraBefore = "$mark "
                        lastAuto = AutoMark(key, mark)
                    }
                }
            }
            // A period (or enter) at the end of a question becomes a question mark.
            if ((separator == "." || separator == "" && questionOnEnter) && Autopunct.isQuestion("$sentenceBefore$replacement")) {
                sep = questionEnd("$sentenceBefore$replacement", separator)
            }
        }

        corrected?.takeIf { it != word }?.let {
            onMistake?.invoke(Mistake.Autocorrected)
            noteChange(word, it)
        }
        lastAuto?.let { noteChange("", it.mark, it.key) }

        learnPhrase(before, replacement.trimEnd(',', '!', '.'))

        // Watch this word for a while in case you come back and fix it.
        if (text != null && tapsForWord != null && learningAllowed) {
            val (length, cursor) = text
            val start = cursor - word.length - deleteBefore + extraBefore.length
            val shown = replacement.trimEnd(',', '!', '.')
            remember(RecentWord(start, word, shown, tapsForWord, autocorrected = shown != word))
            lastLength = length
            lastCursor = cursor
        }

        if (replacement == word && extraBefore.isEmpty() && sep == separator) {
            finish()
            return false
        }
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length + deleteBefore, 0)
        ic.commitText(extraBefore + replacement + sep, 1)
        ic.endBatchEdit()
        lastCorrection = Triple(word, extraBefore + replacement, sep).takeIf { replacement != word }
        finish()
        return true
    }

    /** Backspace right after an autocorrection puts your word back (and remembers it). */
    fun onBackspace(): Boolean {
        autoSpace = false
        if (glided != null) {
            // Right after a glide, backspace takes the whole word back.
            val ic = connection()
            val g = ic?.let(::currentGlided)
            glided = null
            suggestions = null
            if (ic != null && g != null && ic.getSelectedText(0).isNullOrEmpty()) {
                ic.deleteSurroundingText(g.text.length, 0)
                return true
            }
        }
        val auto = lastAuto
        if (auto != null && lastCorrection == null) {
            // Deleting the mark autopunctuation just added: try something else next time.
            val ic = connection()
            if (ic != null && ic.getTextBeforeCursor(auto.mark.length, 0)?.toString() == auto.mark) {
                rejectMark(auto)
                lastAuto = null
            }
        }
        val (original, inserted, separator) = lastCorrection ?: return false
        lastCorrection = null
        if (auto != null && (inserted + separator).contains(auto.mark)) {
            rejectMark(auto)
            lastAuto = null
        }
        val ic = connection() ?: return false
        val tail = inserted + separator
        if (ic.getTextBeforeCursor(tail.length, 0)?.toString() != tail) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(tail.length, 0)
        ic.commitText(original, 1)
        ic.endBatchEdit()
        onMistake?.invoke(Mistake.Undone)
        if (learningAllowed) {
            userWords.add(original)
            userFixes.reject(original, inserted.trim(',', ' '))
        }
        // It's back to what you typed: nothing to relabel.
        recent.removeAll { it.typed == original }
        return true
    }

    /** A word tapped in the suggestion strip replaces the word being typed. */
    fun pick(word: String) {
        if (word.isEmpty()) return
        val ic = connection() ?: return
        currentGlided(ic)?.let { g ->
            // Swap the glided word for the one you picked.
            val text = "${g.lead}$word "
            ic.beginBatchEdit()
            ic.deleteSurroundingText(g.text.length, 0)
            ic.commitText(text, 1)
            ic.endBatchEdit()
            finish()
            glided = null
            autoSpace = true
            return
        }
        val typed = currentWord(ic)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(typed.length, 0)
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
        // Choosing your own unknown spelling teaches it.
        if (learningAllowed && word == typed && corrector?.isKnown(word) == false) userWords.add(word)
        // Picking a different word is a fix: learn it, and which letters your taps were meant for.
        if (learningAllowed && word.lowercase() != typed.lowercase() && looksLikeFix(typed, word)) {
            userFixes.learn(typed, word)
            taps.takeIf { it.size == typed.length }?.let { relabel(typed, word, it, 2f) }
        }
        lastSpaceAt = SystemClock.uptimeMillis()
        finish()
        autoSpace = true
    }

    /** [separator], or "?" if it's a period ending a question (with autopunctuation on). */
    private fun questionMark(textBefore: String, separator: String): String =
        if (settings.autopunctuation && separator == "." && Autopunct.isQuestion(Autopunct.currentSentence(textBefore))) {
            questionEnd(Autopunct.currentSentence(textBefore), separator)
        } else {
            separator
        }

    // ---- Learning from fixes made after the word was finished ----------------------------------

    private fun remember(w: RecentWord) {
        recent += w
        while (recent.size > MaxRecent) settle(recent.removeAt(0))
    }

    /** Full text length and cursor position, or null if the app won't say. */
    private fun extracted(ic: InputConnection): Pair<Int, Int>? {
        val et = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = MaxText }, 0) ?: return null
        val text = et.text ?: return null
        if (et.selectionStart < 0) return null
        return (et.startOffset + text.length) to (et.startOffset + et.selectionStart)
    }

    /**
     * After any change: keep track of where recent words are, and when one of them was changed
     * (and you've moved on from it), learn from what you changed it to.
     */
    private fun watchRecent(ic: InputConnection) {
        val et = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = MaxText }, 0)
        val text = et?.text?.toString()
        if (et == null || text == null || et.selectionStart < 0) {
            recent.clear()
            return
        }
        val base = et.startOffset
        val length = base + text.length
        val cursor = base + et.selectionStart
        if (lastLength >= 0 && length != lastLength) {
            // Edits happen at the cursor: words after it moved over.
            val editAt = minOf(lastCursor, cursor)
            val delta = length - lastLength
            recent.forEach { if (it.start > editAt) it.start += delta }
        }
        lastLength = length
        lastCursor = cursor

        val iterator = recent.iterator()
        while (iterator.hasNext()) {
            val w = iterator.next()
            val i = w.start - base
            if (i < 0 || i > text.length) {
                iterator.remove()
                continue
            }
            // The whole word at that spot now (it may have grown or shrunk).
            var s = i
            while (s > 0 && text[s - 1].isWordChar()) s--
            var e = i
            while (e < text.length && text[e].isWordChar()) e++
            if (cursor in (base + s)..(base + e)) continue // still being edited
            val now = text.substring(s, e)
            if (now == w.shown) continue
            iterator.remove()
            if (learningAllowed) onFixed(w, now)
        }
    }

    /** [w] was changed to [now] after it was finished. */
    private fun onFixed(w: RecentWord, now: String) {
        if (now.isEmpty() || !looksLikeFix(w.shown, now) && !looksLikeFix(w.typed, now)) return
        // Carrying on the word ("the" → "then") or trimming it isn't fixing a typo.
        val shown = w.shown.lowercase()
        val fixed = now.lowercase()
        if (fixed.startsWith(shown) || shown.startsWith(fixed)) return
        if (w.autocorrected && now.equals(w.typed, ignoreCase = true)) {
            // You put back what you typed: autocorrect got this one wrong.
            userWords.add(w.typed)
            userFixes.reject(w.typed, w.shown)
            onMistake?.invoke(Mistake.Undone)
            return
        }
        if (w.autocorrected) userFixes.reject(w.typed, w.shown)
        onMistake?.invoke(Mistake.Fixed)
        userFixes.learn(w.typed, now)
        relabel(w.typed, now, w.taps, 2f)
    }

    /** A word you didn't touch again: if autocorrect changed it, you were happy with that. */
    private fun settle(w: RecentWord) {
        if (w.autocorrected && learningAllowed) relabel(w.typed, w.shown, w.taps, 1f)
    }

    private fun settleRecent() {
        recent.forEach(::settle)
        recent.clear()
    }

    /** Tells the learner which letter each mistyped tap was meant for (same-length fixes only). */
    private fun relabel(typed: String, fixed: String, taps: List<TouchSample?>, weight: Float) {
        val hook = onRelabel ?: return
        if (typed.length != fixed.length || taps.size != typed.length) return
        val t = typed.lowercase()
        val f = fixed.lowercase()
        // A swap of two letters is a timing slip, not a missed key.
        val diffs = t.indices.filter { t[it] != f[it] }
        if (diffs.size == 2 && diffs[1] == diffs[0] + 1 && t[diffs[0]] == f[diffs[1]] && t[diffs[1]] == f[diffs[0]]) return
        diffs.forEach { i -> taps[i]?.let { if (f[i] in 'a'..'z') hook(it, f[i].toString(), weight) } }
    }

    /** Close enough to be the same word fixed, rather than a different word entirely. */
    private fun looksLikeFix(a: String, b: String): Boolean {
        val x = a.lowercase()
        val y = b.lowercase()
        if (x == y || kotlin.math.abs(x.length - y.length) > 2 || y.length < 2) return false
        return editDistance(x, y) <= if (x.length <= 4) 1 else 2
    }

    private fun editDistance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }

    private fun Char.isWordChar() = isLetter() || this == '\''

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
        /** What autopunctuation tries, in order, each time you delete what it added. Past the end: what you typed. */
        private val IntroMarks = listOf(",", "!", ".")
        private val JoinerMarks = listOf(",")
        private val QuestionMarks = listOf("?", "?!", "!")

        const val DoubleSpaceMs = 1500L
        const val GhostDelayMs = 350L
        const val GhostStaysMs = 6000L
        const val GhostColor = 0x99808080.toInt()
        /** How many finished words we keep watching. */
        const val MaxRecent = 8
        /** How many changes the Feedback tool lists. */
        const val MaxChanges = 8
        const val MaxText = 10_000
    }
}
