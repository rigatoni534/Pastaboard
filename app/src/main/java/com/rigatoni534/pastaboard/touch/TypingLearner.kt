package com.rigatoni534.pastaboard.touch

import com.rigatoni534.pastaboard.ime.TouchObserver
import com.rigatoni534.pastaboard.ime.TouchSample

/**
 * Learns hitboxes from everyday typing (opt-in). Only tap offsets are stored, never text.
 *
 *  - Backspace fixes: one backspace followed by a different, nearby key means the deleted tap was
 *    really meant for the new key. Strong signal.
 *  - Later fixes: finished words are held for a while before they count. If you go back and fix
 *    one (or pick a suggestion, or keep an autocorrection), [relabel] moves those taps to the
 *    letters you really meant, so mistakes don't get learned as if they were right.
 *  - Kept letters: once a finished word has gone untouched for a while, its taps count as correct.
 */
class TypingLearner : TouchObserver {
    /** Off unless the user opted in, and always off in password / incognito fields. */
    var enabled = false
        set(value) {
            field = value
            if (!value) discard()
        }

    /** Taps of the word being typed. */
    private val pending = ArrayDeque<Pair<TouchSample, String>>()
    /** Taps of recently finished words, waiting in case you fix them. */
    private val held = ArrayDeque<Pair<TouchSample, String>>()
    private var deleted: Pair<TouchSample, String>? = null
    private var backspaceRun = 0

    override fun onCharCommitted(sample: TouchSample, key: String) {
        if (!enabled) return
        deleted?.let { (oldSample, oldKey) ->
            if (backspaceRun == 1 && key != oldKey && isNear(oldSample, sample)) {
                oldSample.offsetFor(key)?.let { TouchModel.addSample(key, it, weight = 2f) }
            }
        }
        deleted = null
        backspaceRun = 0
        pending.addLast(sample to key)
        if (pending.size > 40) hold(pending.removeFirst())
    }

    override fun onSpecial(id: String) {
        if (!enabled) return
        when (id) {
            "backspace" -> {
                backspaceRun++
                deleted = pending.removeLastOrNull()
            }
            "space", "enter" -> {
                while (pending.isNotEmpty()) hold(pending.removeFirst())
                deleted = null
                backspaceRun = 0
            }
            else -> Unit
        }
    }

    /**
     * A tap you made was really meant for [intended] (found after the fact). Replaces what the
     * tap was going to teach; [weight] is how sure we are.
     */
    fun relabel(sample: TouchSample, intended: String, weight: Float = 2f) {
        if (!enabled) return
        held.removeAll { it.first === sample }
        pending.removeAll { it.first === sample }
        sample.offsetFor(intended)?.let { TouchModel.addSample(intended, it, weight) }
    }

    /** The text field changed or closed: unfinished words are dropped, finished ones count. */
    fun clear() {
        pending.clear()
        while (held.isNotEmpty()) confirm(held.removeFirst())
        deleted = null
        backspaceRun = 0
    }

    private fun discard() {
        pending.clear()
        held.clear()
        deleted = null
        backspaceRun = 0
    }

    private fun hold(item: Pair<TouchSample, String>) {
        held.addLast(item)
        while (held.size > HeldTaps) confirm(held.removeFirst())
    }

    private fun confirm(item: Pair<TouchSample, String>) {
        val (sample, key) = item
        sample.offsetFor(key)?.let { TouchModel.addSample(key, it) }
    }

    /** The retyped tap landed within ~1.3 keys of the deleted one. */
    private fun isNear(a: TouchSample, b: TouchSample): Boolean {
        val w = a.candidates.firstOrNull()?.rect?.width ?: return false
        val h = a.candidates.first().rect.height
        val dx = (a.point.x - b.point.x) / w
        val dy = (a.point.y - b.point.y) / h
        return dx * dx + dy * dy < 1.3f * 1.3f
    }

    private companion object {
        /** About the last ten words. */
        const val HeldTaps = 60
    }
}
