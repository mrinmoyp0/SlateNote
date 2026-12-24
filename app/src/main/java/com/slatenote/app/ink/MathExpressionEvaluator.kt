package com.slatenote.app.ink

import java.text.DecimalFormat
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * On-device mathematical expression parser and solver (no network required).
 * Supports arithmetic, powers (`^`), parentheses, `pi`, `e`, and functions
 * (`sqrt`, `abs`, `sin`, `cos`, `tan`, `log`, `ln`, `round`).
 */
object MathExpressionEvaluator {

    private val formatter = DecimalFormat("#.######")

    fun evaluateFormatted(rawExpression: String): String? {
        val result = evaluate(rawExpression) ?: return null
        if (!result.isFinite()) return null
        val roundedLong = result.toLong()
        return if (abs(result - roundedLong.toDouble()) < 1e-10) {
            roundedLong.toString()
        } else {
            formatter.format(result)
        }
    }

    fun evaluate(rawExpression: String): Double? {
        val cleaned = rawExpression.trim().removeSuffix("=").trim()
        if (cleaned.isEmpty()) return null
        return runCatching {
            val parser = Parser(cleaned)
            val value = parser.parseExpression()
            parser.skipWhitespace()
            if (!parser.isAtEnd()) return null
            if (value.isFinite()) value else null
        }.getOrNull()
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? {
            skipWhitespace()
            return if (pos < src.length) src[pos] else null
        }

        private fun match(expected: Char): Boolean {
            if (peek() == expected) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    match('+') -> x + parseTerm()
                    match('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                x = when {
                    match('*') || match('×') -> x * parsePower()
                    match('/') || match('÷') -> {
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException("Division by zero")
                        x / d
                    }
                    match('%') -> {
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException("Modulo by zero")
                        x % d
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (match('^')) base.pow(parsePower()) else base
        }

        private fun parseUnary(): Double {
            return when {
                match('+') -> parseUnary()
                match('-') -> -parseUnary()
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (match('(')) {
                val x = parseExpression()
                if (!match(')')) throw IllegalArgumentException("Missing closing parenthesis")
                return x
            }
            val start = pos
            val ch = peek() ?: throw IllegalArgumentException("Unexpected end")
            if (ch.isDigit() || ch == '.') {
                while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
                return src.substring(start, pos).toDouble()
            }
            if (ch.isLetter()) {
                while (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '_')) pos++
                val name = src.substring(start, pos).lowercase()
                if (name == "pi") return PI
                if (name == "e") return E
                if (!match('(')) throw IllegalArgumentException("Unknown identifier $name")
                val arg = parseExpression()
                if (!match(')')) throw IllegalArgumentException("Missing ) after $name")
                return when (name) {
                    "sqrt" -> sqrt(arg)
                    "abs" -> abs(arg)
                    "sin" -> sin(arg)
                    "cos" -> cos(arg)
                    "tan" -> tan(arg)
                    "log" -> log10(arg)
                    "ln" -> ln(arg)
                    "round" -> round(arg)
                    else -> throw IllegalArgumentException("Unsupported function $name")
                }
            }
            throw IllegalArgumentException("Unexpected character '$ch'")
        }
    }
}
