package com.kalx.sentinel.domain.tools

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * A number that stays an exact 64-bit integer for as long as it can, and becomes
 * a double only when it must (a fraction, an overflow, a real function).
 */
sealed interface Num {
    data class I(val v: Long) : Num
    data class D(val v: Double) : Num

    val asDouble: Double get() = when (this) { is I -> v.toDouble(); is D -> v }
}

sealed interface EvalResult {
    data class Value(val num: Num) : EvalResult {
        /** The integer value, if the result is integral and fits in 64 bits. */
        val integer: Long? get() = when (num) {
            is Num.I -> num.v
            is Num.D -> num.v.takeIf { it == floor(it) && abs(it) < 9.0e18 }?.toLong()
        }
    }
    data class Error(val message: String) : EvalResult
}

private class EvalException(message: String) : Exception(message)

/**
 * Programmer expression evaluator with C-like precedence:
 *
 *   |  ^  &  << >>  + -  * / %  unary(- + ~)  **  (right-assoc)
 *
 * Literals: 42, 1_000, 3.14, 1e3, 0xFF, 0b1010, 0o17. Constants pi, e.
 * Functions: sqrt, abs. Bitwise operators require integers.
 */
object Expression {

    fun evaluate(input: String): EvalResult = try {
        val p = Parser(input)
        val v = p.parseAll()
        if (v is Num.D && (v.v.isNaN() || v.v.isInfinite())) EvalResult.Error("Not a finite number")
        else EvalResult.Value(v)
    } catch (e: EvalException) {
        EvalResult.Error(e.message ?: "Invalid expression")
    } catch (e: ArithmeticException) {
        EvalResult.Error(e.message ?: "Arithmetic error")
    }

    /** True if [input] looks like arithmetic rather than words (used by the command palette). */
    fun looksLikeMath(input: String): Boolean {
        val s = input.trim()
        if (s.isEmpty() || s.none { it.isDigit() }) return false
        val stripped = s.replace(Regex("0[xX][0-9a-fA-F_]+|0[bB][01_]+|0[oO][0-7_]+|\\bpi\\b|\\be\\b|sqrt|abs"), "0")
        return stripped.all { it.isDigit() || it in "+-*/%^&|~<>()._ eE" } &&
            (stripped.any { it in "+-*/%^&|~<>" } || s.startsWith("0x", true) || s.startsWith("0b", true) || s.startsWith("0o", true))
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun parseAll(): Num {
            skip()
            if (i >= s.length) throw EvalException("Empty expression")
            val v = or()
            skip()
            if (i < s.length) throw EvalException("Unexpected '${s[i]}'")
            return v
        }

        private fun skip() { while (i < s.length && s[i].isWhitespace()) i++ }

        private fun peek(token: String): Boolean {
            skip()
            return s.startsWith(token, i)
        }

        private fun eat(token: String): Boolean {
            if (peek(token)) { i += token.length; return true }
            return false
        }

        private fun or(): Num {
            var l = xor()
            while (!peek("||") && eat("|")) l = bit(l, xor()) { a, b -> a or b }
            return l
        }

        private fun xor(): Num {
            var l = and()
            while (eat("^")) l = bit(l, and()) { a, b -> a xor b }
            return l
        }

        private fun and(): Num {
            var l = shift()
            while (!peek("&&") && eat("&")) l = bit(l, shift()) { a, b -> a and b }
            return l
        }

        private fun shift(): Num {
            var l = add()
            while (true) {
                l = when {
                    eat("<<") -> bit(l, add()) { a, b -> a shl b.toInt() }
                    eat(">>") -> bit(l, add()) { a, b -> a shr b.toInt() }
                    else -> return l
                }
            }
        }

        private fun add(): Num {
            var l = mul()
            while (true) {
                l = when {
                    eat("+") -> arith(l, mul(), Math::addExact) { a, b -> a + b }
                    eat("-") -> arith(l, mul(), Math::subtractExact) { a, b -> a - b }
                    else -> return l
                }
            }
        }

        private fun mul(): Num {
            var l = unary()
            while (true) {
                l = when {
                    peek("**") -> return l
                    eat("*") -> arith(l, unary(), Math::multiplyExact) { a, b -> a * b }
                    eat("/") -> divide(l, unary())
                    eat("%") -> {
                        val r = unary()
                        if (r.asDouble == 0.0) throw EvalException("Division by zero")
                        if (l is Num.I && r is Num.I) Num.I(l.v % r.v) else Num.D(l.asDouble % r.asDouble)
                    }
                    else -> return l
                }
            }
        }

        private fun unary(): Num = when {
            eat("-") -> when (val v = unary()) {
                is Num.I -> if (v.v == Long.MIN_VALUE) Num.D(-v.v.toDouble()) else Num.I(-v.v)
                is Num.D -> Num.D(-v.v)
            }
            eat("+") -> unary()
            eat("~") -> Num.I(integer(unary()).inv())
            else -> power()
        }

        private fun power(): Num {
            val base = primary()
            if (!eat("**")) return base
            val exp = unary() // right associative
            if (base is Num.I && exp is Num.I && exp.v in 0..62) {
                var r = 1L
                try {
                    repeat(exp.v.toInt()) { r = Math.multiplyExact(r, base.v) }
                    return Num.I(r)
                } catch (_: ArithmeticException) { /* fall through to double */ }
            }
            return Num.D(base.asDouble.pow(exp.asDouble))
        }

        private fun primary(): Num {
            skip()
            if (i >= s.length) throw EvalException("Expression ends early")
            val ch = s[i]
            if (ch == '(') {
                i++
                val v = or()
                if (!eat(")")) throw EvalException("Missing ')'")
                return v
            }
            if (ch.isDigit() || ch == '.') return number()
            if (ch.isLetter()) {
                val start = i
                while (i < s.length && s[i].isLetterOrDigit()) i++
                return when (val name = s.substring(start, i).lowercase()) {
                    "pi" -> Num.D(Math.PI)
                    "e" -> Num.D(Math.E)
                    "sqrt", "abs" -> {
                        if (!eat("(")) throw EvalException("$name needs ( )")
                        val arg = or()
                        if (!eat(")")) throw EvalException("Missing ')'")
                        if (name == "abs") {
                            if (arg is Num.I && arg.v != Long.MIN_VALUE) Num.I(abs(arg.v)) else Num.D(abs(arg.asDouble))
                        } else {
                            if (arg.asDouble < 0) throw EvalException("sqrt of a negative number")
                            val r = sqrt(arg.asDouble)
                            if (r == floor(r) && r < 3.0e9) Num.I(r.toLong()) else Num.D(r)
                        }
                    }
                    else -> throw EvalException("Unknown name '$name'")
                }
            }
            throw EvalException("Unexpected '$ch'")
        }

        private fun number(): Num {
            if (s[i] == '0' && i + 1 < s.length && s[i + 1].lowercaseChar() in "xbo") {
                val radix = when (s[i + 1].lowercaseChar()) { 'x' -> 16; 'b' -> 2; else -> 8 }
                i += 2
                val start = i
                while (i < s.length && (s[i] == '_' || Character.digit(s[i], radix) >= 0)) i++
                val digits = s.substring(start, i).replace("_", "")
                if (digits.isEmpty()) throw EvalException("Missing digits after prefix")
                // Parse as unsigned so 0xFFFFFFFFFFFFFFFF is -1 (two's complement), like a CPU register.
                return try {
                    Num.I(java.lang.Long.parseUnsignedLong(digits, radix))
                } catch (_: NumberFormatException) {
                    throw EvalException("Number too large for 64 bits")
                }
            }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '_')) i++
            var isDouble = false
            if (i < s.length && s[i] == '.') {
                isDouble = true
                i++
                while (i < s.length && (s[i].isDigit() || s[i] == '_')) i++
            }
            if (i < s.length && s[i].lowercaseChar() == 'e' && i + 1 < s.length &&
                (s[i + 1].isDigit() || (s[i + 1] in "+-" && i + 2 < s.length && s[i + 2].isDigit()))
            ) {
                isDouble = true
                i += 2
                while (i < s.length && s[i].isDigit()) i++
            }
            val text = s.substring(start, i).replace("_", "")
            if (text == ".") throw EvalException("Unexpected '.'")
            return if (isDouble) Num.D(text.toDouble())
            else text.toLongOrNull()?.let { Num.I(it) } ?: Num.D(text.toDouble())
        }

        private inline fun arith(l: Num, r: Num, exact: (Long, Long) -> Long, real: (Double, Double) -> Double): Num {
            if (l is Num.I && r is Num.I) {
                try { return Num.I(exact(l.v, r.v)) } catch (_: ArithmeticException) { /* overflow → double */ }
            }
            return Num.D(real(l.asDouble, r.asDouble))
        }

        private fun divide(l: Num, r: Num): Num {
            if (r.asDouble == 0.0) throw EvalException("Division by zero")
            if (l is Num.I && r is Num.I && l.v % r.v == 0L) return Num.I(l.v / r.v)
            return Num.D(l.asDouble / r.asDouble)
        }

        private fun integer(n: Num): Long = when (n) {
            is Num.I -> n.v
            is Num.D -> if (n.v == floor(n.v) && abs(n.v) < 9.0e18) n.v.toLong()
            else throw EvalException("Bitwise operators need whole numbers")
        }

        private inline fun bit(l: Num, r: Num, op: (Long, Long) -> Long): Num = Num.I(op(integer(l), integer(r)))
    }
}

/** Display formats for calculator results. */
object NumberFormat {
    fun decimal(num: Num): String = when (num) {
        is Num.I -> num.v.toString()
        is Num.D -> {
            val v = num.v
            if (v == 0.0) "0"
            else if (abs(v) >= 1e15 || abs(v) < 1e-6) String.format(java.util.Locale.US, "%.8e", v).replace(Regex("\\.?0+e"), "e")
            else BigDecimal(v).round(MathContext(12)).stripTrailingZeros().toPlainString()
        }
    }

    fun hex(v: Long): String = "0x" + java.lang.Long.toHexString(v).uppercase()
    fun octal(v: Long): String = "0o" + java.lang.Long.toOctalString(v)

    /** Binary grouped in nibbles: 0b1010 1111. */
    fun binary(v: Long): String {
        val raw = java.lang.Long.toBinaryString(v)
        val padded = raw.padStart((raw.length + 3) / 4 * 4, '0')
        return "0b" + padded.chunked(4).joinToString(" ")
    }

    /** Decimal with thin grouping, for reading big numbers: 1 048 576. */
    fun grouped(v: Long): String {
        val neg = v < 0
        val digits = if (neg) v.toString().drop(1) else v.toString()
        val g = digits.reversed().chunked(3).joinToString(" ").reversed()
        return if (neg) "-$g" else g
    }
}
