package com.example.domain.calculator

import com.example.domain.utils.BanglaUtils

import kotlin.math.roundToLong

object CalculatorEngine {

    fun calculateItemTotal(quantity: Double, unitPrice: Long, discount: Long = 0L): Long {
        if (!quantity.isFinite() || quantity <= 0.0 || unitPrice <= 0L) return 0L
        val rawGross = quantity * unitPrice.toDouble()
        if (!rawGross.isFinite()) return 0L
        val gross = rawGross.coerceIn(0.0, Long.MAX_VALUE.toDouble()).roundToLong()
        val net = gross - discount.coerceAtLeast(0L)
        return kotlin.math.max(0L, net)
    }

    /**
     * Evaluates a mathematical expression like "5 * 250" or "10 * 120 + 500".
     * Handles both English digits and Bangla digits, and ignores thousand-separator commas.
     */
    fun evaluateExpression(input: String): Long? {
        val normalized = BanglaUtils.toEnglishDigits(input.trim())
            .replace("×", "*")
            .replace("÷", "/")
            .replace(",", "")
            .replace(" ", "")

        if (normalized.isEmpty()) return null

        return try {
            val parser = SimpleExprParser(normalized)
            val result = parser.parse()
            if (!result.isFinite()) return null
            if (result > Long.MAX_VALUE.toDouble() || result < Long.MIN_VALUE.toDouble()) return null
            result.roundToLong()
        } catch (_: Exception) {
            null
        }
    }

    private class SimpleExprParser(private val str: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) throw RuntimeException("Unexpected: " + ch.toChar())
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                if (eat('+'.code)) x += parseTerm()
                else if (eat('-'.code)) x -= parseTerm()
                else return x
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                if (eat('*'.code)) x *= parseFactor()
                else if (eat('/'.code)) {
                    val divisor = parseFactor()
                    if (divisor == 0.0) throw ArithmeticException("Division by zero")
                    x /= divisor
                } else return x
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return +parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw RuntimeException("Missing closing parenthesis")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else {
                throw RuntimeException("Unexpected: " + ch.toChar())
            }
            return x
        }
    }
}
