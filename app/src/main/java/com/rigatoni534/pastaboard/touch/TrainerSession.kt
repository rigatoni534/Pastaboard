package com.rigatoni534.pastaboard.touch

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rigatoni534.pastaboard.ime.TouchObserver
import com.rigatoni534.pastaboard.ime.TouchSample

/**
 * The touch trainer, shared between the Train screen and the real keyboard (they run in the same
 * app). The screen sets the [phrase]; when Pastaboard is typing into the trainer's text field
 * (marked with [FieldMarker]) the keyboard sends its taps here instead of to everyday learning,
 * and each tap is labeled with the letter you were asked to type.
 */
object TrainerSession : TouchObserver {
    /** Put in the trainer field's private IME options so the keyboard knows it's training. */
    const val FieldMarker = com.rigatoni534.pastaboard.BuildConfig.APPLICATION_ID + ".trainer"

    /** The phrase to type, or null when the Train screen isn't open. */
    var phrase by mutableStateOf<String?>(null)
    var showHitboxes by mutableStateOf(true)

    /** Per typed position: was it the right key? */
    val results = mutableStateListOf<Boolean>()
    var letterTaps by mutableIntStateOf(0)
        private set
    var letterHits by mutableIntStateOf(0)
        private set
    var learned by mutableIntStateOf(0)
        private set

    val done: Boolean get() = phrase?.let { results.size >= it.length } == true

    fun startPhrase(p: String) {
        phrase = p
        results.clear()
    }

    fun resetStats() {
        letterTaps = 0
        letterHits = 0
        learned = 0
    }

    override fun onCharCommitted(sample: TouchSample, key: String) {
        val p = phrase ?: return
        val pos = results.size
        if (pos >= p.length) return
        val expected = p[pos].toString()
        if (p[pos].isLetter()) {
            letterTaps++
            if (key == expected) letterHits++
            sample.offsetFor(expected)?.let {
                TouchModel.addSample(expected, it)
                learned++
            }
        }
        results.add(key == expected)
    }

    override fun onSpecial(id: String) {
        val p = phrase ?: return
        when (id) {
            "space" -> if (results.size < p.length) results.add(p[results.size] == ' ')
            "backspace" -> if (results.isNotEmpty()) results.removeAt(results.lastIndex)
        }
    }
}
