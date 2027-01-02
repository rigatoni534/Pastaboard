package com.rigatoni534.pastaboard.ime

import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.R

/** Which number-only field we're in, from the field's input type. */
enum class NumpadMode { Number, Decimal, Signed, SignedDecimal, Phone }

/** A dialer numpad for number-only fields, or null to use the normal keyboard. */
fun numpadModeFor(info: EditorInfo?): NumpadMode? {
    val type = info?.inputType ?: return null
    return when (type and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_PHONE -> NumpadMode.Phone
        InputType.TYPE_CLASS_NUMBER -> {
            val signed = type and InputType.TYPE_NUMBER_FLAG_SIGNED != 0
            val decimal = type and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0
            when {
                signed && decimal -> NumpadMode.SignedDecimal
                decimal -> NumpadMode.Decimal
                signed -> NumpadMode.Signed
                else -> NumpadMode.Number
            }
        }
        else -> null
    }
}

/** Every digit turns into its own shape while it's pressed, 0 to 9. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val DigitShapes by lazy {
    with(MaterialShapes) {
        listOf(Cookie12Sided, Cookie4Sided, Triangle, Cookie6Sided, Clover4Leaf, Sunny, Cookie7Sided, Gem, SoftBurst, Cookie9Sided)
    }
}

private val DialerLetters = mapOf(
    "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
    "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ", "0" to "+",
)

/**
 * Phone-dialer style numpad: 1–9 with their letters, the bottom row depends on the field
 * (* 0 # for phone numbers, . or − for decimals / signed numbers), and tall backspace + enter keys.
 */
@Composable
internal fun Numpad(mode: NumpadMode, enterAction: Int, onKey: (Key) -> Unit) {
    val bottomLeft = when (mode) {
        NumpadMode.Phone -> "*"
        NumpadMode.Decimal, NumpadMode.SignedDecimal -> "."
        NumpadMode.Signed -> "-"
        NumpadMode.Number -> null
    }
    val bottomRight = when (mode) {
        NumpadMode.Phone -> "#"
        NumpadMode.SignedDecimal -> "-"
        else -> null
    }

    BoxWithConstraints(Modifier.fillMaxWidth().height(KeyAreaHeight)) {
        val sideWidth = (maxWidth - KeyGap * 3) / 4.6f
        val digitWidth = (maxWidth - KeyGap * 3 - sideWidth) / 3
        val tall = KeyHeight * 2 + RowGap

        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                    Row(Modifier.height(KeyHeight), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                        row.forEach { DigitKey(it, digitWidth, onKey) }
                    }
                }
                Row(Modifier.height(KeyHeight), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    if (bottomLeft != null) SymbolKey(bottomLeft, digitWidth, onKey) else Spacer(Modifier.width(digitWidth))
                    DigitKey("0", digitWidth, onKey, plusOnLongPress = mode == NumpadMode.Phone)
                    if (bottomRight != null) SymbolKey(bottomRight, digitWidth, onKey) else Spacer(Modifier.width(digitWidth))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
                Column(Modifier.height(tall)) {
                    IconKey(
                        width = sideWidth,
                        icon = R.drawable.ms_backspace,
                        iconFilled = R.drawable.ms_backspace_fill,
                        description = "Backspace",
                        style = KeyStyle.Secondary,
                        repeat = true,
                    ) { onKey(Key.Backspace) }
                }
                Column(Modifier.height(tall)) {
                    val (icon, iconFilled) = enterIcons(enterAction)
                    IconKey(
                        width = sideWidth,
                        icon = icon,
                        iconFilled = iconFilled,
                        description = "Enter",
                        style = KeyStyle.Accent,
                    ) { onKey(Key.Enter) }
                }
            }
        }
    }
}

@Composable
private fun DigitKey(digit: String, width: Dp, onKey: (Key) -> Unit, plusOnLongPress: Boolean = false) {
    KeyBase(
        width = width,
        style = KeyStyle.Normal,
        pill = true,
        onTap = { onKey(Key.Char(digit)) },
        onLongPress = if (plusOnLongPress) ({ onKey(Key.Char("+")) }) else null,
        pressPreview = null,
        longPressPreview = if (plusOnLongPress) "+" else null,
        pressShape = DigitShapes[digit.toInt()],
    ) { pressed ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            KeyText(digit, 26.sp, MaterialTheme.typography.headlineSmall.copy(lineHeight = 28.sp), pressed)
            val letters = DialerLetters[digit]
            if (letters != null && (digit != "0" || plusOnLongPress)) {
                Text(
                    letters,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 1.sp,
                    color = LocalContentColor.current.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun SymbolKey(symbol: String, width: Dp, onKey: (Key) -> Unit) {
    KeyBase(width = width, style = KeyStyle.Secondary, pill = true, onTap = { onKey(Key.Char(symbol)) }) { pressed ->
        KeyText(symbol, 24.sp, MaterialTheme.typography.headlineSmall, pressed)
    }
}

