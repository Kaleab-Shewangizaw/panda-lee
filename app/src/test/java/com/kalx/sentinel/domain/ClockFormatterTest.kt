package com.kalx.sentinel.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class ClockFormatterTest {
    private val t = ZonedDateTime.of(2026, 12, 20, 14, 7, 9, 0, ZoneId.of("Africa/Addis_Ababa"))

    @Test fun twentyFourHour() {
        val c = ClockFormatter.clock(t, use24Hour = true, showSeconds = true)
        assertEquals("14:07", c.hoursMinutes)
        assertEquals("09", c.seconds)
        assertNull(c.meridiem)
    }

    @Test fun twelveHour() {
        val c = ClockFormatter.clock(t, use24Hour = false, showSeconds = false)
        assertEquals("2:07", c.hoursMinutes)
        assertNull(c.seconds)
        assertEquals("PM", c.meridiem)
        assertEquals("12:07", ClockFormatter.clock(t.withHour(0), false, false).hoursMinutes)
        assertEquals("2:07 PM", ClockFormatter.shortTime(t, false))
        assertEquals("14:07", ClockFormatter.shortTime(t, true))
    }

    @Test fun greetings() {
        assertEquals("Good morning", ClockFormatter.greeting(5))
        assertEquals("Good morning", ClockFormatter.greeting(11))
        assertEquals("Good afternoon", ClockFormatter.greeting(12))
        assertEquals("Good evening", ClockFormatter.greeting(21))
        assertEquals("Good night", ClockFormatter.greeting(23))
        assertEquals("Good night", ClockFormatter.greeting(2))
    }

    @Test fun dates() {
        assertEquals("Sunday, 20 December", ClockFormatter.fullDate(t, Locale.US))
        assertEquals("December 2026", ClockFormatter.monthTitle(t, Locale.US))
    }

    @Test fun dayProgress() {
        assertEquals(0f, ClockFormatter.dayProgress(t.withHour(0).withMinute(0).withSecond(0)), 0.0001f)
        assertEquals(0.5f, ClockFormatter.dayProgress(t.withHour(12).withMinute(0).withSecond(0)), 0.0001f)
    }

    @Test fun relativeAndTimerFormats() {
        assertEquals("now", Format.relative(10_000))
        assertEquals("in 12m", Format.relative(11 * 60_000L + 30_000))
        assertEquals("in 5h 42m", Format.relative((5 * 60 + 42) * 60_000L))
        assertEquals("in 2d 3h", Format.relative(((2 * 24 + 3) * 60) * 60_000L))
        assertEquals("25:00", Format.timer(25 * 60_000L))
        assertEquals("00:01", Format.timer(1))
    }
}
