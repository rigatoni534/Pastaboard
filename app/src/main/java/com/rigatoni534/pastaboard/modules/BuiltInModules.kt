package com.rigatoni534.pastaboard.modules

import com.rigatoni534.pastaboard.module.api.PastaboardModule
import com.rigatoni534.pastaboard.modules.calculator.CalculatorModule
import com.rigatoni534.pastaboard.modules.caseconverter.CaseConverterModule
import com.rigatoni534.pastaboard.modules.datetime.DateTimeModule
import com.rigatoni534.pastaboard.modules.fancytext.FancyTextModule
import com.rigatoni534.pastaboard.modules.kaomoji.KaomojiModule
import com.rigatoni534.pastaboard.modules.share.ShareModule
import com.rigatoni534.pastaboard.modules.styler.StylerModule
import com.rigatoni534.pastaboard.modules.styleradvanced.StylerAdvancedModule
import com.rigatoni534.pastaboard.modules.textexpander.TextExpanderModule
import com.rigatoni534.pastaboard.modules.wordcounter.WordCounterModule

/**
 * The modules compiled into this app. Google Play doesn't allow downloading code, so this list is
 * all there is. To add one: list it here, in [create], and in `builtInModules` in app/build.gradle.kts.
 */
object BuiltInModules {
    val ids: List<String> = listOf(
        "calculator", "case-converter", "date-time", "fancy-text", "kaomoji",
        "share-pastaboard", "styler", "styler-advanced", "text-expander", "word-counter",
    )

    /** A new instance of the module, or null if it isn't built in. */
    fun create(id: String): PastaboardModule? = when (id) {
        "calculator" -> CalculatorModule()
        "case-converter" -> CaseConverterModule()
        "date-time" -> DateTimeModule()
        "fancy-text" -> FancyTextModule()
        "kaomoji" -> KaomojiModule()
        "share-pastaboard" -> ShareModule()
        "styler" -> StylerModule()
        "styler-advanced" -> StylerAdvancedModule()
        "text-expander" -> TextExpanderModule()
        "word-counter" -> WordCounterModule()
        else -> null
    }

    /** Toolbar ids look like "m:<module>:<action>". False for ones left by modules this app doesn't have. */
    fun hasToolbarItem(id: String): Boolean = !id.startsWith("m:") || id.split(':').getOrNull(1) in ids
}
