package com.rigatoni534.pastaboard.modules.kaomoji

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/** Kaomoji: a toolbar button that types a kaomoji in the mood you pick (tap again for another). */
class KaomojiModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("kaomoji") {
            val mood = host.getSetting("mood") ?: "Random"
            val list = MOODS[mood] ?: MOODS.values.flatten()
            // Don't repeat the last one.
            val last = host.storage.get("last")
            val pick = list.filter { it != last }.random()
            host.storage.put("last", pick)
            val before = host.textBeforeCursor(1)
            host.commitText(if (before.isEmpty() || before.last().isWhitespace()) pick else " $pick")
        }
    }

    private companion object {
        val MOODS = mapOf(
            "Happy" to listOf("(◕‿◕)", "(＾▽＾)", "ヽ(・∀・)ﾉ", "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "(✿◠‿◠)", "＼(^o^)／"),
            "Love" to listOf("(♥ω♥)", "(´∀`)♡", "(｡♥‿♥｡)", "(づ￣ ³￣)づ", "♡(◡‿◡)"),
            "Sad" to listOf("(╥﹏╥)", "(っ˘̩╭╮˘̩)っ", "(ಥ﹏ಥ)", "(｡•́︿•̀｡)", "(T_T)"),
            "Shrug" to listOf("¯\\_(ツ)_/¯", "┐(´ー｀)┌", "¯\\_(°ペ)_/¯", "ʅ(°_°)ʃ"),
            "Angry" to listOf("(╬ಠ益ಠ)", "(ノಠ益ಠ)ノ彡┻━┻", "ヽ(`Д´)ﾉ", "(눈_눈)"),
            "Animals" to listOf("ʕ•ᴥ•ʔ", "(=^･ω･^=)", "U・ᴥ・U", "(・⊝・)", "ʕ•̀ω•́ʔ✧"),
        )
    }
}
