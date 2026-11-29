package com.rigatoni534.pastaboard.module.api

/**
 * Style properties a module can set with [ModuleHost.setStyle]. Values are strings:
 * colors "#RRGGBB" / "#AARRGGBB", sizes in dp or sp as plain numbers ("12"), fonts as a Google
 * Fonts family name (or "system"), booleans "true" / "false".
 *
 * Key-specific properties use `key[<id>].<property>`, where id is a character ("q", ",", "1") or
 * one of: space, enter, shift, backspace, emoji, mode (?123 / =\<), page (?123 / ABC).
 */
object StyleKeys {
    // Whole keyboard
    const val KEYBOARD_BACKGROUND = "keyboard.background"
    const val KEY_GAP = "key.gap"            // dp between keys in a row
    const val ROW_GAP = "row.gap"            // dp between rows

    // All keys (per-key and per-group versions exist, see below)
    const val KEY_BACKGROUND = "key.background"
    const val KEY_FOREGROUND = "key.foreground"
    const val KEY_PRESSED = "key.pressed"    // background while pressed
    const val KEY_CORNER = "key.corner"      // dp
    const val KEY_PRESSED_CORNER = "key.pressedCorner"
    const val KEY_BORDER_WIDTH = "key.border.width"
    const val KEY_BORDER_COLOR = "key.border.color"
    const val KEY_SHADOW = "key.shadow"      // dp elevation
    const val KEY_FONT = "key.font"
    const val KEY_FONT_SIZE = "key.fontSize" // sp
    const val KEY_FONT_WEIGHT = "key.fontWeight" // 100..900
    const val HINT_COLOR = "key.hint.color"
    const val HINT_SIZE = "key.hint.size"
    const val HINT_VISIBLE = "key.hint.visible"

    // Groups: key.secondary.* (shift, backspace, ?123, punctuation), key.accent.* (enter),
    // key.ghost.* (emoji). Each accepts background / foreground / pressed / corner / font ...

    // Press animation
    const val PRESS_SCALE = "press.scale"        // 0.5..1.2
    const val PRESS_ROTATION = "press.rotation"  // degrees
    const val PRESS_DAMPING = "press.damping"    // spring damping ratio, 0.1..1
    const val PRESS_STIFFNESS = "press.stiffness" // spring stiffness, 50..5000

    // Keyboard theme: recolors everything that isn't styled individually (suggestions, emoji,
    // panels, popups...). theme.seed generates a whole Material color scheme from one color;
    // theme.<role> overrides single roles, e.g. theme.primary, theme.secondaryContainer.
    const val THEME_SEED = "theme.seed"

    /** Material color roles accepted as theme.<role>. */
    val themeRoles = setOf(
        "primary", "onPrimary", "primaryContainer", "onPrimaryContainer",
        "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
        "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
        "surface", "onSurface", "onSurfaceVariant", "surfaceContainerLow", "surfaceContainer",
        "surfaceContainerHigh", "surfaceContainerHighest", "outline", "outlineVariant", "error",
    )

    // Toolbar and preview bubble
    const val TOOLBAR_BACKGROUND = "toolbar.background"
    const val TOOLBAR_ICON = "toolbar.icon"
    const val TOOLBAR_ACTIVE = "toolbar.active"
    /** The Omni slot's scallop, its color while open, and its icon. */
    const val TOOLBAR_OMNI = "toolbar.omni"
    const val TOOLBAR_OMNI_ACTIVE = "toolbar.omniActive"
    const val TOOLBAR_OMNI_ICON = "toolbar.omniIcon"
    const val PREVIEW_BACKGROUND = "preview.background"
    const val PREVIEW_FOREGROUND = "preview.foreground"

    /** Properties a key (or key group) understands, after the `key.` / `key[id].` prefix. */
    val keyProperties = setOf(
        "background", "foreground", "pressed", "corner", "pressedCorner", "border.width", "border.color",
        "shadow", "font", "fontSize", "fontWeight", "label",
        "hint.color", "hint.size", "hint.visible",
        "secondary.background", "secondary.foreground", "secondary.pressed", "secondary.corner", "secondary.font",
        "accent.background", "accent.foreground", "accent.pressed", "accent.corner", "accent.font",
        "ghost.background", "ghost.foreground", "ghost.pressed",
        "gap",
    )

    private val otherProperties = setOf(
        KEYBOARD_BACKGROUND, ROW_GAP, PRESS_SCALE, PRESS_ROTATION, PRESS_DAMPING, PRESS_STIFFNESS,
        TOOLBAR_BACKGROUND, TOOLBAR_ICON, TOOLBAR_ACTIVE, PREVIEW_BACKGROUND, PREVIEW_FOREGROUND,
    )

    /** True if [property] is something the keyboard knows how to style. */
    fun isKnown(property: String): Boolean {
        if (property in otherProperties) return true
        if (property == THEME_SEED || (property.startsWith("theme.") && property.removePrefix("theme.") in themeRoles)) return true
        if (property.startsWith("key[")) {
            val close = property.indexOf("].")
            return close > 4 && property.substring(close + 2) in keyProperties
        }
        return property.startsWith("key.") && property.removePrefix("key.") in keyProperties
    }
}

/**
 * Reads Styler Advanced scripts: Kotlin-looking style code that is **parsed, never run**.
 *
 * ```
 * keyboard { background = Color(0xFF1B1B1F) }
 * keys {
 *     background = Color(0xFF2B2B33)
 *     foreground = Color.White
 *     corner = 14.dp
 *     font = "Lexend"
 *     border { width = 1.dp; color = Color(0x33FFFFFF) }
 * }
 * accentKeys { background = Color(0xFFFF7043) }
 * key("q") { background = Color.Magenta; label = "Q!" }
 * press { scale = 0.8f; rotation = 6f; spring(dampingRatio = 0.3f, stiffness = 600f) }
 * ```
 *
 * Blocks: theme, keyboard, keys, key("x"), secondaryKeys, accentKeys, ghostKeys, hints, border,
 * press, toolbar, preview. `theme { seed = Color.Blue }` recolors everything not styled directly. Values: Color(0xAARRGGBB), Color("#RRGGBB"), Color(r, g, b), Color.Red etc.,
 * 12.dp, 24.sp, 0.8f, numbers, "strings", true / false, FontWeight.Bold.
 */
object StyleScript {
    data class Result(val properties: Map<String, String>, val errors: List<String>)

    fun parse(code: String): Result = Parser(tokenize(code)).run()

    // ---- Lexer -------------------------------------------------------------------------------

    private enum class T { Ident, Number, Str, Sym, End }
    private data class Tok(val type: T, val text: String, val line: Int)

    private fun tokenize(src: String): List<Tok> {
        val out = ArrayList<Tok>()
        var i = 0
        var line = 1
        while (i < src.length) {
            val c = src[i]
            when {
                c == '\n' -> { line++; i++ }
                c.isWhitespace() || c == ';' -> i++
                src.startsWith("//", i) -> while (i < src.length && src[i] != '\n') i++
                src.startsWith("/*", i) -> {
                    val end = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 2 }
                    line += src.substring(i, end).count { it == '\n' }
                    i = end
                }
                c == '"' -> {
                    val end = src.indexOf('"', i + 1).let { if (it < 0) src.length else it }
                    out += Tok(T.Str, src.substring(i + 1, end), line)
                    i = end + 1
                }
                c.isDigit() || (c == '-' && i + 1 < src.length && src[i + 1].isDigit()) -> {
                    val start = i
                    i++
                    if (src.startsWith("0x", start) || src.startsWith("0X", start)) {
                        i = start + 2
                        while (i < src.length && (src[i].isLetterOrDigit())) i++
                    } else {
                        while (i < src.length && src[i].isDigit()) i++
                        if (i + 1 < src.length && src[i] == '.' && src[i + 1].isDigit()) {
                            i++
                            while (i < src.length && src[i].isDigit()) i++
                        }
                        if (i < src.length && src[i] in "fFL") i++
                    }
                    out += Tok(T.Number, src.substring(start, i), line)
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                    out += Tok(T.Ident, src.substring(start, i), line)
                }
                else -> { out += Tok(T.Sym, c.toString(), line); i++ }
            }
        }
        out += Tok(T.End, "", line)
        return out
    }

    // ---- Parser ------------------------------------------------------------------------------

    private class Parser(val toks: List<Tok>) {
        var pos = 0
        val props = LinkedHashMap<String, String>()
        val errors = ArrayList<String>()

        fun peek(offset: Int = 0) = toks[minOf(pos + offset, toks.lastIndex)]
        fun next() = toks[pos].also { if (pos < toks.lastIndex) pos++ }
        fun isSym(s: String, offset: Int = 0) = peek(offset).type == T.Sym && peek(offset).text == s
        fun expect(s: String): Boolean {
            if (isSym(s)) { next(); return true }
            errors += "Line ${peek().line}: expected '$s'"
            return false
        }

        fun run(): Result {
            statements(prefix = "")
            if (peek().type != T.End) errors += "Line ${peek().line}: unexpected '${peek().text}'"
            return Result(props, errors)
        }

        fun statements(prefix: String) {
            while (peek().type != T.End && !isSym("}")) {
                val start = pos
                statement(prefix)
                if (pos == start) next() // never get stuck
            }
        }

        fun statement(prefix: String) {
            val tok = peek()
            if (tok.type != T.Ident) {
                errors += "Line ${tok.line}: unexpected '${tok.text}'"
                next()
                return
            }
            val name = next().text
            when {
                isSym("=") -> {
                    next()
                    val value = value() ?: return
                    set(prefix, name, value, tok.line)
                }
                isSym("{") -> block(prefix, name, null, tok.line)
                isSym("(") -> {
                    val args = args()
                    if (isSym("{")) block(prefix, name, args.firstOrNull()?.second, tok.line)
                    else call(prefix, name, args, tok.line)
                }
                else -> errors += "Line ${tok.line}: expected '=' or '{' after '$name'"
            }
        }

        fun block(prefix: String, name: String, arg: String?, line: Int) {
            next() // {
            val inner = when (name) {
                "keyboard" -> "keyboard"
                "keys" -> "key"
                "key" -> if (arg.isNullOrBlank()) { errors += "Line $line: key(...) needs a key, like key(\"q\")"; "key" } else "key[$arg]"
                "secondaryKeys" -> "key.secondary"
                "accentKeys" -> "key.accent"
                "ghostKeys" -> "key.ghost"
                "hints" -> if (prefix.startsWith("key")) "$prefix.hint" else "key.hint"
                "press", "toolbar", "preview", "theme" -> name
                "border" -> if (prefix.isEmpty()) "key.border" else "$prefix.border"
                else -> { errors += "Line $line: unknown block '$name'"; if (prefix.isEmpty()) name else "$prefix.$name" }
            }
            statements(inner)
            expect("}")
        }

        fun call(prefix: String, name: String, args: List<Pair<String?, String>>, line: Int) {
            if (name == "spring") {
                val base = if (prefix.isEmpty()) "press" else prefix
                args.forEachIndexed { i, (k, v) ->
                    when (k ?: if (i == 0) "dampingRatio" else "stiffness") {
                        "dampingRatio" -> set(base, "damping", v, line)
                        "stiffness" -> set(base, "stiffness", v, line)
                        else -> errors += "Line $line: spring() takes dampingRatio and stiffness"
                    }
                }
            } else {
                errors += "Line $line: unknown function '$name'"
            }
        }

        fun set(prefix: String, name: String, value: String, line: Int) {
            val key = if (prefix.isEmpty()) name else "$prefix.$name"
            if (!StyleKeys.isKnown(key)) errors += "Line $line: '$key' isn't a style property"
            props[key] = value
        }

        fun args(): List<Pair<String?, String>> {
            val out = ArrayList<Pair<String?, String>>()
            next() // (
            while (!isSym(")") && peek().type != T.End) {
                val named = peek().type == T.Ident && isSym("=", 1)
                val key = if (named) next().text.also { next() } else null
                value()?.let { out += key to it }
                if (isSym(",")) next() else break
            }
            expect(")")
            return out
        }

        /** Reads a value and turns it into the string form the keyboard understands. */
        fun value(): String? {
            val tok = next()
            return when (tok.type) {
                T.Str -> tok.text
                T.Number -> {
                    val n = tok.text
                    if (isSym(".") && peek(1).type == T.Ident && peek(1).text in Units) { next(); next() }
                    number(n)
                }
                T.Ident -> when (tok.text) {
                    "true", "false" -> tok.text
                    "Color" -> color(tok.line)
                    "FontWeight" -> {
                        if (!isSym(".")) return null.also { errors += "Line ${tok.line}: FontWeight needs a weight, like FontWeight.Bold" }
                        next()
                        Weights[next().text]?.toString() ?: null.also { errors += "Line ${tok.line}: unknown FontWeight" }
                    }
                    else -> tok.text
                }
                else -> null.also { errors += "Line ${tok.line}: expected a value, found '${tok.text}'" }
            }
        }

        fun color(line: Int): String? {
            if (isSym(".")) {
                next()
                val n = next().text
                return NamedColors[n] ?: null.also { errors += "Line $line: unknown color Color.$n" }
            }
            if (!isSym("(")) return null.also { errors += "Line $line: expected Color(...)" }
            val args = args().map { it.second }
            return when {
                args.size == 1 && args[0].startsWith("#") -> args[0]
                args.size == 1 -> args[0].toLongOrNull()?.let { "#%08X".format(it) } ?: null.also { errors += "Line $line: bad color" }
                args.size >= 3 -> {
                    val rgb = args.take(3).map { (it.toFloatOrNull() ?: 0f).let { v -> if (v <= 1f && args.any { a -> a.contains('.') }) v * 255 else v }.toInt().coerceIn(0, 255) }
                    "#FF%02X%02X%02X".format(rgb[0], rgb[1], rgb[2])
                }
                else -> null.also { errors += "Line $line: Color() takes 0xAARRGGBB, \"#hex\" or r, g, b" }
            }
        }

        fun number(raw: String): String {
            if (raw.startsWith("0x") || raw.startsWith("0X")) {
                // Hex digits include F, so don't strip a float suffix here.
                return raw.substring(2).trimEnd('L').toLongOrNull(16)?.toString() ?: raw
            }
            return raw.trimEnd('f', 'F', 'L')
        }
    }

    private val Units = setOf("dp", "sp")

    private val Weights = mapOf(
        "Thin" to 100, "ExtraLight" to 200, "Light" to 300, "Normal" to 400, "Medium" to 500,
        "SemiBold" to 600, "Bold" to 700, "ExtraBold" to 800, "Black" to 900,
    )

    private val NamedColors = mapOf(
        "Black" to "#FF000000", "White" to "#FFFFFFFF", "Transparent" to "#00000000",
        "Red" to "#FFF44336", "Pink" to "#FFE91E63", "Magenta" to "#FFFF00FF", "Purple" to "#FF9C27B0",
        "Blue" to "#FF2196F3", "Cyan" to "#FF00BCD4", "Teal" to "#FF009688", "Green" to "#FF4CAF50",
        "Yellow" to "#FFFFEB3B", "Orange" to "#FFFF9800", "Brown" to "#FF795548", "Gray" to "#FF9E9E9E",
        "DarkGray" to "#FF424242", "LightGray" to "#FFE0E0E0",
    )
}
