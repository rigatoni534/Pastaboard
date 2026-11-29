package com.rigatoni534.pastaboard.modules.calculator

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Calculator: type a sum like `12*(3+4)` (or `12*(3+4)=`) and tap the toolbar button to add the
 * answer. Supports + - * / ^ %, parentheses, decimals, and × ÷.
 */
class CalculatorModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("calculate") {
            val before = host.textBeforeCursor(200)
            val tail = before.takeLastWhile { it.isDigit() || it in "+-*/^%().,=×÷x " }.trimStart()
            val expr = tail.trimEnd().removeSuffix("=").trim()
            if (expr.isEmpty() || expr.none { it.isDigit() }) {
                host.showMessage("Type a sum like 12*3 first")
                return@onToolbarAction
            }
            val result = runCatching { Parser(expr.replace('×', '*').replace('÷', '/').replace('x', '*').replace(",", "")).parse() }.getOrNull()
            if (result == null || result.isNaN() || result.isInfinite()) {
                host.showMessage("Couldn't work that out")
                return@onToolbarAction
            }
            val places = host.getSetting("decimals")?.toIntOrNull() ?: 4
            val text = format(result, places)
            host.commitText(if (tail.trimEnd().endsWith("=")) text else " = $text")
        }
    }

    private fun format(v: Double, places: Int): String {
        if (v == v.roundToLong().toDouble() && kotlin.math.abs(v) < 1e15) return v.roundToLong().toString()
        val f = 10.0.pow(places)
        return ((v * f).roundToLong() / f).toString().trimEnd('0').trimEnd('.')
    }

    /** Tiny recursive-descent parser: expr = term (+|- term)*, term = factor (*|/|% factor)*, factor = unary (^ factor)? */
    private class Parser(val s: String) {
        var i = 0

        fun parse(): Double {
            val v = expr()
            skip()
            require(i == s.length) { "Unexpected '${s[i]}'" }
            return v
        }

        fun skip() { while (i < s.length && s[i] == ' ') i++ }

        fun expr(): Double {
            var v = term()
            while (true) {
                skip()
                v = when (s.getOrNull(i)) {
                    '+' -> { i++; v + term() }
                    '-' -> { i++; v - term() }
                    else -> return v
                }
            }
        }

        fun term(): Double {
            var v = factor()
            while (true) {
                skip()
                v = when (s.getOrNull(i)) {
                    '*' -> { i++; v * factor() }
                    '/' -> { i++; v / factor() }
                    '%' -> { i++; v % factor() }
                    else -> return v
                }
            }
        }

        fun factor(): Double {
            val base = unary()
            skip()
            if (s.getOrNull(i) == '^') {
                i++
                return base.pow(factor())
            }
            return base
        }

        fun unary(): Double {
            skip()
            if (s.getOrNull(i) == '-') { i++; return -unary() }
            if (s.getOrNull(i) == '(') {
                i++
                val v = expr()
                skip()
                require(s.getOrNull(i) == ')') { "Missing )" }
                i++
                return v
            }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start) { "Expected a number" }
            return s.substring(start, i).toDouble()
        }
    }
}
