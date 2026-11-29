package com.rigatoni534.pastaboard.touch

import com.rigatoni534.pastaboard.ime.TouchObserver
import com.rigatoni534.pastaboard.ime.TouchSample

/**
 * Learns hitboxes from everyday typing (opt-in). Only tap offsets are stored, never text.
 *
 *  - Corrections: one backspace followed by a different, nearby key means the deleted tap was
 *    really meant for the new key. Strong signal.
 *  - Kept letters: once a word is finished (space / enter), its taps are counted as correct.
 *    Anything deleted before that is discarded.
 */
class TypingLearner : TouchObserver {
    /** Off unless the user opted in, and always off in password / incognito fields. */
    var enabled = false
        set(value) {
            field = value
            if (!value) clear()
        }

    private val pending = ArrayDeque<Pair<TouchSample, String>>()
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
        if (pending.size > 40) confirm(pending.removeFirst())
    }

    override fun onSpecial(id: String) {
        if (!enabled) return
        when (id) {
            "backspace" -> {
                backspaceRun++
                deleted = pending.removeLastOrNull()
            }
            "space", "enter" -> {
                while (pending.isNotEmpty()) confirm(pending.removeFirst())
                deleted = null
                backspaceRun = 0
            }
            else -> Unit
        }
    }

    /** Called when the text field changes: unfinished words are dropped, not learned. */
    fun clear() {
        pending.clear()
        deleted = null
        backspaceRun = 0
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
}
