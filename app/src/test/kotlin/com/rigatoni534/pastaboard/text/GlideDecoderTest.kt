package com.rigatoni534.pastaboard.text

import com.rigatoni534.pastaboard.ime.LetterLayout
import com.rigatoni534.pastaboard.ime.LetterLayouts
import java.io.File
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GlideDecoderTest {
    private val dict = File("src/main/assets/dict_en.tsv").bufferedReader().useLines(Dictionary::fromLines)
    private val decoder = GlideDecoder(dict)

    /** A swipe through [word]: each letter missed by about [slop] keys, corners rounded off. */
    private fun swipe(word: String, layout: LetterLayout = LetterLayouts.Qwerty, slop: Float = 0f, random: Random = Random(1)): GlidePath {
        val corners = GlideDecoder.traceOf(word).map { c ->
            val (x, y) = layout.centers.getValue(c)
            (x + random.nextGaussian().toFloat() * slop) to (y + random.nextGaussian().toFloat() * slop)
        }
        var pts = corners.zipWithNext().flatMap { (a, b) ->
            (0 until 12).map { i -> (a.first + (b.first - a.first) * i / 12f) to (a.second + (b.second - a.second) * i / 12f) }
        } + corners.last()
        if (slop > 0f) repeat(3) {
            pts = pts.mapIndexed { i, p ->
                if (i == 0 || i == pts.lastIndex) p
                else (pts[i - 1].first + p.first + pts[i + 1].first) / 3f to (pts[i - 1].second + p.second + pts[i + 1].second) / 3f
            }
        }
        return GlidePath(
            FloatArray(pts.size) { pts[it].first }, FloatArray(pts.size) { pts[it].second },
            layout.centers.filterKeys { it in 'a'..'z' },
        )
    }

    private val common = ("the and you that was for are with his they this have from one had word but not what all were when your can said " +
        "there use each which she how their will other about out many then them these some her would make like him into time has look two " +
        "more write see number way could people than first water been call who its now find long down day did get come made may part " +
        "keyboard hello thanks please tomorrow morning because really think phone where should great little world school never").split(' ')

    @Test
    fun tracesSkipDoublesAndApostrophes() {
        assertEquals("helo", GlideDecoder.traceOf("hello"))
        assertEquals("dont", GlideDecoder.traceOf("don't"))
        assertEquals("cafe", GlideDecoder.traceOf("café"))
        assertEquals("", GlideDecoder.traceOf("a"))
    }

    @Test
    fun cleanSwipesOnEveryLayout() {
        for (layout in LetterLayouts.all) {
            val found = common.count { w -> decoder.decode(swipe(w, layout)).any { it.equals(w, ignoreCase = true) } }
            assertTrue(found >= common.size * 0.95, "${layout.id}: only $found of ${common.size} words were offered")
        }
    }

    @Test
    fun sloppySwipes() {
        val random = Random(7)
        var first = 0
        var offered = 0
        val rounds = 5
        val missed = ArrayList<String>()
        repeat(rounds) {
            for (w in common) {
                val got = decoder.decode(swipe(w, slop = 0.25f, random = random)).map { it.lowercase() }
                if (got.firstOrNull() == w) first++ else missed += "$w>${got.firstOrNull()}"
                if (w in got.take(3)) offered++
            }
        }
        val total = rounds * common.size
        val again = common.map { swipe(it) }
        val started = System.nanoTime()
        again.forEach { decoder.decode(it) }
        println("glide: ${"%.2f".format((System.nanoTime() - started) / 1e6 / again.size)} ms a word")
        println("glide: first $first/$total, in the strip $offered/$total; missed ${missed.take(60)}")
        assertTrue(first >= total * 0.75, "best guess right only $first of $total")
        assertTrue(offered >= total * 0.9, "offered only $offered of $total")
    }

    @Test
    fun yourOwnWordsAndBlockedWords() {
        assertTrue("pastaboard" in decoder.decode(swipe("pastaboard"), extra = listOf("pastaboard")))
        assertTrue(decoder.decode(swipe("hello"), allowed = { it != "hello" }).none { it == "hello" })
    }

    @Test
    fun tapsAreNotSwipes() {
        val keys = LetterLayouts.Qwerty.centers
        assertTrue(decoder.decode(GlidePath(floatArrayOf(1f, 1.1f), floatArrayOf(1f, 1f), keys)).isEmpty())
    }
}
