package com.rigatoni534.pastaboard.modules.styleradvanced

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule
import com.rigatoni534.pastaboard.module.api.StyleScript

/**
 * Styler Advanced: style the keyboard with Kotlin-looking code. The code is parsed by
 * [StyleScript] (never run), so it can't do anything except set style properties. Mistakes are
 * shown in the module's settings as you type; lines with mistakes are skipped.
 */
class StylerAdvancedModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        val code = host.getSetting("code").orEmpty()
        val result = StyleScript.parse(code)
        for ((property, value) in result.properties) host.setStyle(property, value)
    }
}
