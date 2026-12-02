package com.ultimate.launcher.data.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.pow

/**
 * Small recursive-descent expression evaluator: + - * / % ^ parentheses, unary minus, percentages,
 * constants (pi, e) and functions (sqrt, sin, cos, tan, log, ln, abs, round). Returns null for
 * anything that is not a valid arithmetic expression.
 */
object Calculator {
    fun looksLikeExpression(s: String): Boolean {
        val t = s.replace(" ", "").replace('×', '*').replace('÷', '/')
        if (t.length < 2) return false
        if (!t.any { it.isDigit() }) return false
        return t.any { it in "+-*/^%()" } || t.startsWith("sqrt") || t.contains("pi")
    }

    fun evaluate(input: String): Double? = runCatching {
        val p = Parser(input.lowercase().replace('×', '*').replace('÷', '/').replace(',', '.').replace(" ", ""))
        val v = p.parseExpression()
        if (p.pos != p.s.length) null else v.takeIf { it.isFinite() }
    }.getOrNull()

    fun format(v: Double): String {
        if (v == Math.rint(v) && kotlin.math.abs(v) < 1e15) return v.toLong().toString()
        return BigDecimal(v).round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString()
    }

    private class Parser(val s: String) {
        var pos = 0
        fun peek() = if (pos < s.length) s[pos] else '\u0000'
        fun eat(c: Char): Boolean { if (peek() == c) { pos++; return true }; return false }

        fun parseExpression(): Double {
            var v = parseTerm()
            while (true) {
                v = when {
                    eat('+') -> v + parseTerm()
                    eat('-') -> v - parseTerm()
                    else -> return v
                }
            }
        }

        fun parseTerm(): Double {
            var v = parseFactor()
            while (true) {
                v = when {
                    eat('*') -> v * parseFactor()
                    eat('/') -> v / parseFactor()
                    peek() == '(' || peek().isLetter() -> v * parseFactor() // implicit multiplication: 2(3), 2pi
                    else -> return v
                }
            }
        }

        fun parseFactor(): Double {
            var v = parseUnary()
            if (eat('^')) v = v.pow(parseFactor())
            return v
        }

        fun parseUnary(): Double = when {
            eat('-') -> -parseUnary()
            eat('+') -> parseUnary()
            else -> parsePostfix()
        }

        fun parsePostfix(): Double {
            var v = parsePrimary()
            while (eat('%')) v /= 100.0
            return v
        }

        fun parsePrimary(): Double {
            if (eat('(')) { val v = parseExpression(); require(eat(')')); return v }
            val start = pos
            if (peek().isDigit() || peek() == '.') {
                while (peek().isDigit() || peek() == '.') pos++
                return s.substring(start, pos).toDouble()
            }
            if (peek().isLetter()) {
                while (peek().isLetter()) pos++
                val name = s.substring(start, pos)
                return when (name) {
                    "pi" -> PI
                    "e" -> E
                    else -> {
                        require(eat('('))
                        val a = parseExpression()
                        require(eat(')'))
                        when (name) {
                            "sqrt" -> kotlin.math.sqrt(a)
                            "sin" -> kotlin.math.sin(Math.toRadians(a))
                            "cos" -> kotlin.math.cos(Math.toRadians(a))
                            "tan" -> kotlin.math.tan(Math.toRadians(a))
                            "log" -> kotlin.math.log10(a)
                            "ln" -> kotlin.math.ln(a)
                            "abs" -> kotlin.math.abs(a)
                            "round" -> kotlin.math.round(a)
                            else -> error("unknown function")
                        }
                    }
                }
            }
            error("unexpected")
        }
    }
}
