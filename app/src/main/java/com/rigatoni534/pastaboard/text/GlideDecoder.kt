package com.rigatoni534.pastaboard.text

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * One swipe across the letters. [xs] and [ys] are where the finger went and [keys] is the middle of
 * each letter key, all measured in keys (x in key widths, y in key heights).
 */
class GlidePath(val xs: FloatArray, val ys: FloatArray, val keys: Map<Char, Pair<Float, Float>>)

/**
 * Glide typing: turns a swipe into words. Each word has an ideal path, straight lines through its
 * letters. Words that start and end near where the finger did are compared with the swipe two ways,
 * where it went and what shape it made, and common words get a head start.
 *
 * Nothing here is learned or stored.
 */
class GlideDecoder(private val dict: Dictionary) {
    /** Word numbers by first and last letter. */
    private val buckets = HashMap<Int, IntArray>()
    private val words = ArrayList<String>()
    private val traces = ArrayList<String>()
    private val freqs = ArrayList<Int>()
    /** The letters each of your own words passes, so they're only worked out once. */
    private val ownTraces = HashMap<String, String>()

    init {
        val building = HashMap<Int, ArrayList<Int>>()
        dict.forEachWord { word, freq, offensive ->
            if (offensive || freq < MinFreq) return@forEachWord
            val trace = traceOf(word)
            if (trace.isEmpty()) return@forEachWord
            building.getOrPut(bucket(trace.first(), trace.last())) { ArrayList() } += words.size
            words += word
            traces += trace
            freqs += freq
        }
        building.forEach { (k, v) -> buckets[k] = v.toIntArray() }
    }

    /**
     * The best words for [path], best first. [extra] are your own words, which aren't in the
     * dictionary; [allowed] can veto a word.
     */
    fun decode(path: GlidePath, extra: Collection<String> = emptyList(), limit: Int = 4, allowed: (String) -> Boolean = { true }): List<String> {
        if (path.xs.size < 2 || path.keys.isEmpty()) return emptyList()
        val length = lengthOf(path.xs, path.ys)
        if (length < 0.5f) return emptyList()
        val ux = FloatArray(Points)
        val uy = FloatArray(Points)
        resample(path.xs, path.ys, path.xs.size, length, ux, uy)
        val userShape = shapeOf(ux, uy)

        val starts = near(path, path.xs.first(), path.ys.first())
        val ends = near(path, path.xs.last(), path.ys.last())
        val best = HashMap<String, Pair<String, Float>>()
        val scratch = Scratch()

        fun consider(word: String, trace: String, freq: Int) {
            val score = score(trace, freq, path, length, ux, uy, userShape, scratch)
            if (score == Float.NEGATIVE_INFINITY) return
            val key = word.lowercase()
            val old = best[key]
            if ((old == null || score > old.second) && allowed(word)) best[key] = word to score
        }

        for (s in starts) for (e in ends) {
            buckets[bucket(s, e)]?.forEach { i -> consider(words[i], traces[i], freqs[i]) }
        }
        if (ownTraces.size > 2 * UserWords.MaxWords) ownTraces.clear()
        for (word in extra) {
            val trace = ownTraces.getOrPut(word) { traceOf(word) }
            if (trace.isNotEmpty() && trace.first() in starts && trace.last() in ends) consider(word, trace, OwnWordFreq)
        }
        return best.values.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private class Scratch {
        var px = FloatArray(32)
        var py = FloatArray(32)
        val tx = FloatArray(Points)
        val ty = FloatArray(Points)
    }

    private fun score(
        trace: String, freq: Int, path: GlidePath, length: Float,
        ux: FloatArray, uy: FloatArray, userShape: FloatArray, s: Scratch,
    ): Float {
        if (trace.length > s.px.size) return Float.NEGATIVE_INFINITY
        var ideal = 0f
        for (i in trace.indices) {
            val k = path.keys[trace[i]] ?: return Float.NEGATIVE_INFINITY
            s.px[i] = k.first
            s.py[i] = k.second
            if (i > 0) ideal += hypot(s.px[i] - s.px[i - 1], s.py[i] - s.py[i - 1])
        }
        // A swipe cuts corners or overshoots a little, but its length still has to be about right.
        if (abs(ideal - length) > LengthSlack + 0.35f * max(ideal, length)) return Float.NEGATIVE_INFINITY
        resample(s.px, s.py, trace.length, ideal, s.tx, s.ty)

        var location = 0f
        for (i in 0 until Points) location += hypot(ux[i] - s.tx[i], uy[i] - s.ty[i])
        location /= Points
        if (location > MaxDrift) return Float.NEGATIVE_INFINITY

        val t = shapeOf(s.tx, s.ty)
        var shape = 0f
        for (i in 0 until Points) shape += hypot(userShape[2 * i] - t[2 * i], userShape[2 * i + 1] - t[2 * i + 1])
        shape /= Points

        // The ends are the most deliberate part of a swipe.
        val ends = hypot(ux.first() - s.tx.first(), uy.first() - s.ty.first()) + hypot(ux.last() - s.tx.last(), uy.last() - s.ty.last())
        return freq / FreqScale - LocationWeight * location - ShapeWeight * shape - EndWeight * ends
    }

    /** Letters whose keys are close enough to a point to have been meant. */
    private fun near(path: GlidePath, x: Float, y: Float): List<Char> =
        path.keys.filter { (_, k) -> hypot(k.first - x, k.second - y) < Reach }.keys.toList()

    companion object {
        private const val Points = 40
        /** Rarer words than this never come out of a swipe. */
        private const val MinFreq = 45
        private const val OwnWordFreq = 150
        private const val Reach = 1.4f
        private const val LengthSlack = 1.2f
        private const val MaxDrift = 1.6f
        private const val FreqScale = 24f
        private const val LocationWeight = 9f
        private const val ShapeWeight = 14f
        private const val EndWeight = 1.2f

        private fun bucket(first: Char, last: Char) = (first.code shl 16) or last.code

        /**
         * The letters a finger passes for [word]: lowercase, no apostrophes, doubles once
         * ("hello" -> "helo"). Empty if the word can't be swiped.
         */
        internal fun traceOf(word: String): String {
            var plain = word.lowercase()
            if (plain.any { it !in 'a'..'z' && it != '\'' }) {
                plain = Normalizer.normalize(plain, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
            }
            val out = StringBuilder(plain.length)
            for (c in plain) {
                if (c == '\'') continue
                if (c !in 'a'..'z') return ""
                if (out.isEmpty() || out.last() != c) out.append(c)
            }
            // One key isn't a swipe.
            return if (out.length < 2) "" else out.toString()
        }

        private fun lengthOf(xs: FloatArray, ys: FloatArray): Float {
            var sum = 0f
            for (i in 1 until xs.size) sum += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            return sum
        }

        /** [Points] points spread evenly along the first [n] points of a line of [length]. */
        private fun resample(xs: FloatArray, ys: FloatArray, n: Int, length: Float, ox: FloatArray, oy: FloatArray) {
            var i = 1
            var walked = 0f
            var step = if (n > 1) hypot(xs[1] - xs[0], ys[1] - ys[0]) else 0f
            for (p in 0 until Points) {
                val at = length * p / (Points - 1)
                while (i < n - 1 && walked + step < at) {
                    walked += step
                    i++
                    step = hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
                }
                val f = if (step > 0f) min(1f, (at - walked) / step) else 0f
                ox[p] = xs[i - 1] + (xs[i] - xs[i - 1]) * f
                oy[p] = ys[i - 1] + (ys[i] - ys[i - 1]) * f
            }
        }

        /** The same points centered and scaled to a common size: only the shape is left. */
        private fun shapeOf(xs: FloatArray, ys: FloatArray): FloatArray {
            val cx = xs.average().toFloat()
            val cy = ys.average().toFloat()
            val size = max(max(xs.max() - xs.min(), ys.max() - ys.min()), 1f)
            return FloatArray(Points * 2) { k -> if (k % 2 == 0) (xs[k / 2] - cx) / size else (ys[k / 2] - cy) / size }
        }
    }
}
