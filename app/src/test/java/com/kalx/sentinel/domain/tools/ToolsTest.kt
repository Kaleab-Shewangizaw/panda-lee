package com.kalx.sentinel.domain.tools

import com.kalx.sentinel.domain.model.ThemeOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressionTest {
    private fun int(expr: String): Long? = (Expression.evaluate(expr) as EvalResult.Value).integer
    private fun dec(expr: String): String = NumberFormat.decimal((Expression.evaluate(expr) as EvalResult.Value).num)

    @Test fun precedence() {
        assertEquals(14L, int("2 + 3 * 4"))
        assertEquals(20L, int("(2 + 3) * 4"))
        assertEquals(1024L, int("2 ** 10"))
        assertEquals(-8L, int("-2 ** 3"))
        assertEquals(512L, int("2 ** 3 ** 2")) // right associative
    }

    @Test fun basesAndBitwise() {
        assertEquals(255L, int("0xFF"))
        assertEquals(10L, int("0b1010"))
        assertEquals(15L, int("0o17"))
        assertEquals(10L, int("0xFF & 0b1010"))
        assertEquals(0xF0L or 0x0FL, int("0xF0 | 0x0F"))
        assertEquals(6L, int("5 ^ 3"))
        assertEquals(256L, int("1 << 8"))
        assertEquals(-1L, int("~0"))
        assertEquals(-1L, int("0xFFFFFFFFFFFFFFFF"))
        assertEquals(1_000_000L, int("1_000_000"))
    }

    @Test fun realsAndOverflow() {
        assertEquals("2.5", dec("5 / 2"))
        assertEquals("3", dec("6 / 2"))
        assertEquals("3.14159265359", dec("pi"))
        assertEquals("1.41421356237", dec("sqrt(2)"))
        assertEquals("9.22337203685e18".substring(0, 4), dec("9223372036854775807 + 1").substring(0, 4))
    }

    @Test fun errors() {
        assertTrue(Expression.evaluate("1 / 0") is EvalResult.Error)
        assertTrue(Expression.evaluate("(1 + 2") is EvalResult.Error)
        assertTrue(Expression.evaluate("1.5 & 1") is EvalResult.Error)
        assertTrue(Expression.evaluate("foo") is EvalResult.Error)
        assertTrue(Expression.evaluate("") is EvalResult.Error)
    }

    @Test fun formats() {
        assertEquals("0xFF", NumberFormat.hex(255))
        assertEquals("0b1010", NumberFormat.binary(10))
        assertEquals("0b0001 0000", NumberFormat.binary(16))
        assertEquals("0o17", NumberFormat.octal(15))
        assertEquals("1 048 576", NumberFormat.grouped(1_048_576))
        assertEquals("-1 000", NumberFormat.grouped(-1000))
    }

    @Test fun looksLikeMath() {
        assertTrue(Expression.looksLikeMath("2+2"))
        assertTrue(Expression.looksLikeMath("0xff"))
        assertTrue(!Expression.looksLikeMath("chrome"))
        assertTrue(!Expression.looksLikeMath("42"))
    }
}

class CodecTest {
    @Test fun roundTrips() {
        assertEquals("aGVsbG8=", Codec.apply(CodecOp.BASE64_ENCODE, "hello"))
        assertEquals("hello", Codec.apply(CodecOp.BASE64_DECODE, "aGVsbG8="))
        assertNull(Codec.apply(CodecOp.BASE64_DECODE, "!!!"))
        assertEquals("a+b%26c", Codec.apply(CodecOp.URL_ENCODE, "a b&c"))
        assertEquals("a b&c", Codec.apply(CodecOp.URL_DECODE, "a+b%26c"))
    }

    @Test fun hashes() {
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", Codec.hash("SHA-256", "hello"))
        assertEquals("5d41402abc4b2a76b9719d911017c592", Codec.hash("MD5", "hello"))
    }

    @Test fun generators() {
        assertTrue(Codec.uuid().matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")))
        assertEquals(32, Codec.token(16).length)
    }
}

class CommandParserTest {
    @Test fun math() {
        val r = CommandParser.parse("0xFF + 1").first() as Command.Calculate
        assertEquals(256L, r.result.integer)
        val hex = CommandParser.parse("hex 255").first() as Command.Calculate
        assertEquals(16, hex.preferBase)
        assertTrue(CommandParser.parse("= 1/0").first() is Command.Invalid)
    }

    @Test fun commands() {
        assertEquals(Command.StartTimer(25), CommandParser.parse("timer 25").first())
        assertTrue(CommandParser.parse("timer 9999").first() is Command.Invalid)
        assertEquals(Command.AddNote("buy milk"), CommandParser.parse("note buy milk").first())
        assertEquals(Command.Open(Destination.DEVELOPER), CommandParser.parse("dev").first())
        assertEquals(Command.SetTheme(ThemeOption.TERMINAL), CommandParser.parse("theme terminal").first())
        assertEquals(Command.Help, CommandParser.parse("help").first())
        val epoch = CommandParser.parse("epoch 0").first() as Command.Copy
        assertEquals("1970-01-01T00:00:00Z", epoch.value)
        val now = CommandParser.parse("epoch", nowMillis = 1_700_000_000_123).first() as Command.Copy
        assertEquals("1700000000", now.value)
    }

    @Test fun suggestionsAndPlainWords() {
        val r = CommandParser.parse("ti")
        assertTrue(r.any { it is Command.Suggest && it.spec.keyword == "timer" })
        assertTrue(r.any { it is Command.Suggest && it.spec.keyword == "time" })
        // an app name isn't a command
        assertTrue(CommandParser.parse("chrome").isEmpty())
    }
}

class WorkspaceCommandTest {
    @Test
    fun `task and page commands parse`() {
        org.junit.Assert.assertEquals(Command.AddTask("buy milk"), CommandParser.parse("task buy milk").first())
        org.junit.Assert.assertEquals(Command.Open(Destination.SCREEN_TIME), CommandParser.parse("screentime").first())
        org.junit.Assert.assertEquals(Command.Open(Destination.PLANNER), CommandParser.parse("planner").first())
        org.junit.Assert.assertEquals(Command.SetTheme(ThemeOption.PAPER), CommandParser.parse("theme paper").first())
    }
}
