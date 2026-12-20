package com.kalx.sentinel.domain.usage

import com.kalx.sentinel.domain.model.AppCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageCalculatorTest {
    private val min = 60_000L
    private val day = 1_000_000_000_000L // arbitrary "midnight"

    private fun ev(t: Long, type: EventType, pkg: String, cls: String = "Main") = UsageEvent(day + t, type, pkg, cls)

    @Test
    fun `resume to pause is one session`() {
        val u = UsageCalculator.compute(
            listOf(ev(10 * min, EventType.RESUMED, "a"), ev(25 * min, EventType.PAUSED, "a")),
            day, day + 60 * min,
        )
        assertEquals(15 * min, u.perApp["a"])
        assertEquals(15 * min, u.totalMs)
        assertNull(u.foreground)
    }

    @Test
    fun `another app resuming closes the previous session`() {
        val u = UsageCalculator.compute(
            listOf(ev(0, EventType.RESUMED, "a"), ev(5 * min, EventType.RESUMED, "b"), ev(6 * min, EventType.PAUSED, "a"), ev(9 * min, EventType.PAUSED, "b")),
            day, day + 60 * min,
        )
        assertEquals(5 * min, u.perApp["a"])
        assertEquals(4 * min, u.perApp["b"])
    }

    @Test
    fun `second activity of the same app keeps the session open`() {
        val u = UsageCalculator.compute(
            listOf(
                ev(0, EventType.RESUMED, "a", "One"),
                ev(2 * min, EventType.RESUMED, "a", "Two"),
                ev(2 * min + 100, EventType.PAUSED, "a", "One"),
                ev(10 * min, EventType.PAUSED, "a", "Two"),
            ),
            day, day + 60 * min,
        )
        assertEquals(10 * min, u.perApp["a"])
        assertEquals(1, u.sessions.size)
    }

    @Test
    fun `screen off ends the session`() {
        val u = UsageCalculator.compute(
            listOf(ev(0, EventType.RESUMED, "a"), ev(3 * min, EventType.SCREEN_OFF, "android")),
            day, day + 60 * min,
        )
        assertEquals(3 * min, u.perApp["a"])
    }

    @Test
    fun `app still in front counts until now and is the foreground`() {
        val u = UsageCalculator.compute(listOf(ev(50 * min, EventType.RESUMED, "a")), day, day + 60 * min)
        assertEquals(10 * min, u.perApp["a"])
        assertEquals("a", u.foreground)
    }

    @Test
    fun `session from before midnight is clipped to the day`() {
        val u = UsageCalculator.compute(
            listOf(ev(-20 * min, EventType.RESUMED, "a"), ev(5 * min, EventType.PAUSED, "a")),
            day, day + 60 * min,
        )
        assertEquals(5 * min, u.perApp["a"])
        assertEquals(5 * min, u.hourly[0])
    }

    @Test
    fun `sessions are split across hours`() {
        val u = UsageCalculator.compute(
            listOf(ev(50 * min, EventType.RESUMED, "a"), ev(70 * min, EventType.PAUSED, "a")),
            day, day + 3 * 60 * min,
        )
        assertEquals(10 * min, u.hourly[0])
        assertEquals(10 * min, u.hourly[1])
        assertEquals(20 * min, u.hourly.sum())
    }

    @Test
    fun `excluded packages are not counted but can be foreground`() {
        val u = UsageCalculator.compute(
            listOf(ev(0, EventType.RESUMED, "a"), ev(5 * min, EventType.RESUMED, "launcher")),
            day, day + 10 * min, excluded = setOf("launcher"),
        )
        assertEquals(5 * min, u.totalMs)
        assertFalse("launcher" in u.perApp)
        assertEquals("launcher", u.foreground)
    }

    @Test
    fun `foreground services are tracked until stopped`() {
        val u = UsageCalculator.compute(
            listOf(ev(0, EventType.FGS_START, "music"), ev(1 * min, EventType.FGS_START, "nav"), ev(2 * min, EventType.FGS_STOP, "nav")),
            day, day + 10 * min,
        )
        assertEquals(setOf("music"), u.runningServices)
    }

    @Test
    fun `events after now are ignored`() {
        val u = UsageCalculator.compute(listOf(ev(5 * min, EventType.RESUMED, "a"), ev(20 * min, EventType.PAUSED, "a")), day, day + 10 * min)
        assertEquals(5 * min, u.perApp["a"])
    }

    @Test
    fun `limit status and newly exceeded`() {
        val statuses = Limits.statuses(mapOf("a" to 31 * min, "b" to 10 * min), mapOf("a" to 30, "b" to 60, "c" to 15))
        assertEquals(listOf("a", "c", "b"), statuses.map { it.packageName })
        val a = statuses.first { it.packageName == "a" }
        assertTrue(a.exceeded)
        assertEquals(-1 * min, a.remainingMs)
        assertEquals(50 * min, statuses.first { it.packageName == "b" }.remainingMs)
        assertEquals(listOf("a"), Limits.newlyExceeded(statuses, emptySet()).map { it.packageName })
        assertTrue(Limits.newlyExceeded(statuses, setOf("a")).isEmpty())
    }

    @Test
    fun `durations format compactly`() {
        assertEquals("0m", formatDuration(0))
        assertEquals("<1m", formatDuration(30_000))
        assertEquals("45m", formatDuration(45 * min))
        assertEquals("2h", formatDuration(120 * min))
        assertEquals("2h 15m", formatDuration(135 * min))
    }

    @Test
    fun `platform categories map to display groups`() {
        assertEquals(AppCategory.GAMES, AppCategory.fromPlatform(0))
        assertEquals(AppCategory.MEDIA, AppCategory.fromPlatform(2))
        assertEquals(AppCategory.PRODUCTIVITY, AppCategory.fromPlatform(7))
        assertEquals(AppCategory.OTHER, AppCategory.fromPlatform(-1))
    }
}
