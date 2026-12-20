package com.kalx.sentinel.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTimerTest {
    private val min = 60_000L

    @Test fun idleShowsFullDuration() {
        val t = FocusTimer().withMinutes(25)
        assertEquals(TimerStatus.IDLE, t.status(0))
        assertEquals(25 * min, t.remaining(0))
        assertEquals(0f, t.progress(0), 0f)
    }

    @Test fun runPauseResumeFinish() {
        var t = FocusTimer().withMinutes(10).start(now = 1_000)
        assertEquals(TimerStatus.RUNNING, t.status(1_000))
        assertEquals(6 * min, t.remaining(1_000 + 4 * min))

        t = t.pause(now = 1_000 + 4 * min)
        assertEquals(TimerStatus.PAUSED, t.status(99 * min)) // paused time doesn't elapse
        assertEquals(6 * min, t.remaining(99 * min))

        t = t.start(now = 100 * min)
        assertEquals(TimerStatus.RUNNING, t.status(100 * min))
        assertEquals(TimerStatus.FINISHED, t.status(106 * min))
        assertEquals(0L, t.remaining(107 * min))
        assertEquals(1f, t.progress(107 * min), 0f)
    }

    @Test fun survivesProcessDeathBecauseStateIsTimestamps() {
        val persisted = FocusTimer().withMinutes(25).start(now = 0)
        val restored = FocusTimer(persisted.durationMs, persisted.endAtMs, persisted.pausedRemainingMs)
        assertEquals(persisted.remaining(10 * min), restored.remaining(10 * min))
    }

    @Test fun resetReturnsToIdle() {
        val t = FocusTimer().withMinutes(15).start(0).reset()
        assertEquals(TimerStatus.IDLE, t.status(5 * min))
        assertEquals(15 * min, t.remaining(5 * min))
    }
}
