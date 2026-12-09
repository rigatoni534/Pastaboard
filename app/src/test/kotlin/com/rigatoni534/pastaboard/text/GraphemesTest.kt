package com.rigatoni534.pastaboard.text

import kotlin.test.Test
import kotlin.test.assertEquals

class GraphemesTest {
    private fun last(text: String, expected: String) =
        assertEquals(expected.length, Graphemes.lastLength(text), "last grapheme of \"$text\"")

    @Test fun plainText() {
        last("", "")
        last("a", "a")
        last("hello", "o")
    }

    @Test fun combiningAccent() = last("café", "é")

    @Test fun simpleEmoji() = last("hi 😀", "😀")

    @Test fun skinTone() = last("ok 👍🏽", "👍🏽")

    @Test fun zwjFamily() = last("x👩‍👩‍👧", "👩‍👩‍👧")

    @Test fun zwjWithVariationSelector() = last("a🏳️‍🌈", "🏳️‍🌈")

    @Test fun keycap() = last("a1️⃣", "1️⃣")

    @Test fun flags() {
        last("🇬🇧", "🇬🇧")
        last("🇬🇧🇫🇷", "🇫🇷")
        last("a🇬🇧🇫", "🇫") // A lone half after a full flag.
    }

    @Test fun tagFlag() = last("a🏴󠁧󠁢󠁳󠁣󠁴󠁿", "🏴󠁧󠁢󠁳󠁣󠁴󠁿")
}
