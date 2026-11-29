package com.rigatoni534.pastaboard.modules.styler

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Styler: restyle every part of the keyboard from settings. Colors left empty follow the theme;
 * shape, font, spacing and animation only apply when their "custom" switch is on.
 *
 * Per-key styles, one per line:  `<key>: <background>, <text color>, <font>, <label>`
 * e.g. `q: #E91E63, #FFFFFF, Lobster` or `space: -, -, -, pasta` ("-" skips a field).
 */
class StylerModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        fun setting(key: String) = host.getSetting(key)?.trim().orEmpty()
        fun on(key: String) = setting(key) == "true"

        // Colors: setting key -> style property.
        val colors = listOf(
            "themeColor" to "theme.seed",
            "keyboardBackground" to "keyboard.background",
            "keyBackground" to "key.background",
            "keyForeground" to "key.foreground",
            "keyPressed" to "key.pressed",
            "specialBackground" to "key.secondary.background",
            "specialForeground" to "key.secondary.foreground",
            "accentBackground" to "key.accent.background",
            "accentForeground" to "key.accent.foreground",
            "hintColor" to "key.hint.color",
            "toolbarBackground" to "toolbar.background",
            "toolbarIcon" to "toolbar.icon",
            "previewBackground" to "preview.background",
            "previewForeground" to "preview.foreground",
        )
        for ((setting, property) in colors) {
            val value = setting(setting)
            if (value.startsWith("#")) host.setStyle(property, value)
        }

        if (on("customShape")) {
            host.setStyle("key.corner", setting("corner"))
            host.setStyle("key.pressedCorner", setting("pressedCorner"))
            host.setStyle("key.border.width", setting("borderWidth"))
            if (setting("borderColor").startsWith("#")) host.setStyle("key.border.color", setting("borderColor"))
            host.setStyle("key.shadow", setting("shadow"))
        }
        if (on("customFont")) {
            if (setting("font").isNotEmpty()) host.setStyle("key.font", setting("font"))
            host.setStyle("key.fontSize", setting("fontSize"))
            host.setStyle("key.fontWeight", WEIGHTS[setting("fontWeight")] ?: "400")
            host.setStyle("key.hint.size", setting("hintSize"))
        }
        if (setting("showHints") == "false") host.setStyle("key.hint.visible", "false")
        if (on("customSpacing")) {
            host.setStyle("key.gap", setting("keyGap"))
            host.setStyle("row.gap", setting("rowGap"))
        }
        if (on("customAnimation")) {
            host.setStyle("press.scale", setting("pressScale"))
            host.setStyle("press.rotation", setting("pressRotation"))
            host.setStyle("press.damping", setting("bounciness").toFloatOrNull()?.let { (1f - it).coerceIn(0.1f, 1f).toString() } ?: "0.6")
            host.setStyle("press.stiffness", setting("speed").toFloatOrNull()?.let { (it * 1500f).coerceAtLeast(50f).toString() } ?: "800")
        }

        // Per-key styles.
        for (raw in setting("perKey").lines()) {
            val line = raw.substringBefore("//").trim()
            if (line.isEmpty() || ':' !in line) continue
            val key = line.substringBefore(':').trim().let { if (it.length == 1) it.lowercase() else it }
            val fields = line.substringAfter(':').split(',').map { it.trim() }
            fun field(i: Int) = fields.getOrNull(i)?.takeIf { it.isNotEmpty() && it != "-" }
            field(0)?.let { host.setStyle("key[$key].background", it) }
            field(1)?.let { host.setStyle("key[$key].foreground", it) }
            field(2)?.let { host.setStyle("key[$key].font", it) }
            field(3)?.let { host.setStyle("key[$key].label", it) }
        }
    }

    private companion object {
        val WEIGHTS = mapOf("Light" to "300", "Regular" to "400", "Medium" to "500", "Bold" to "700", "Black" to "900")
    }
}
