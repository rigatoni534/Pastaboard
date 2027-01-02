package com.rigatoni534.pastaboard.text

/** Emoji that go with the word you're typing. A hand-picked list, so it only speaks up when it fits. */
object EmojiSuggest {
    private val table: Map<String, String> = """
        love ❤️ 😍|loved ❤️ 🥰|like 👍|heart ❤️|lol 😂 🤣|lmao 🤣 💀|haha 😂 😄|funny 😂|happy 😊 🎉|sad 😢 😔|
        cry 😭 😢|crying 😭|angry 😠 😤|mad 😠|wow 😮 🤯|omg 😱 😮|cool 😎|nice 👌 😎|great 🎉 👍|good 👍 😊|
        bad 👎|yes ✅ 👍|no ❌ 🙅|ok 👌 👍|okay 👌 👍|thanks 🙏 😊|thank 🙏|please 🙏 🥺|sorry 😔 🙏|
        hi 👋|hello 👋|hey 👋|bye 👋|goodnight 🌙 😴|night 🌙|morning ☀️|sleep 😴|tired 😴 🥱|sick 🤒 🤢|
        think 🤔|thinking 🤔|idk 🤷|fire 🔥|hot 🥵 🔥|cold 🥶 ❄️|snow ❄️ ⛄|rain 🌧️|sun ☀️|moon 🌙|star ⭐|
        party 🎉 🥳|birthday 🎂 🥳|congrats 🎉 👏|congratulations 🎉 👏|christmas 🎄 🎅|halloween 🎃|
        pizza 🍕|pasta 🍝|burger 🍔|fries 🍟|taco 🌮|sushi 🍣|cake 🍰 🎂|cookie 🍪|coffee ☕|tea 🍵|beer 🍺|
        food 🍽️ 😋|hungry 😋 🍔|yum 😋|dog 🐶|cat 🐱|bird 🐦|fish 🐟|money 💰 💸|work 💼|school 🏫 📚|
        book 📖|music 🎵 🎶|song 🎵|game 🎮|phone 📱|car 🚗|plane ✈️|home 🏠|house 🏠|time ⏰|idea 💡|
        win 🏆|king 👑|strong 💪|pray 🙏|clap 👏|eyes 👀|look 👀|dead 💀|skull 💀|ghost 👻|poop 💩|
        kiss 😘 💋|hug 🤗|wink 😉|smile 😊|laugh 😂|scared 😨|nervous 😬|awkward 😬|bored 🥱|
        excited 🤩 🎉|perfect 👌 💯|real 💯|check ✅|warning ⚠️|question ❓|gift 🎁|flower 🌸|rose 🌹
    """.trimIndent().split('|').map { it.trim() }.filter { it.isNotEmpty() }.associate { entry ->
        entry.substringBefore(' ') to entry.substringAfter(' ')
    }

    /** Up to two emoji for [word], or none. */
    fun forWord(word: String): List<String> = table[word.lowercase()]?.split(' ').orEmpty()

    /** The word emoji should go with: the one being typed, or the one just finished. */
    fun lastWord(before: String): String = before.removeSuffix(" ").takeLastWhile { it.isLetter() }
}
