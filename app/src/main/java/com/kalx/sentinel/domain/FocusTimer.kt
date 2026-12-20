package com.kalx.sentinel.domain

import androidx.compose.runtime.Immutable

enum class TimerStatus { IDLE, RUNNING, PAUSED, FINISHED }

/**
 * Focus timer as pure, persisted state. It stores an *end timestamp*, never a
 * running counter, so it stays correct while SENTINEL is in the background or
 * after the process is killed, with no background work at all.
 */
@Immutable
data class FocusTimer(
    val durationMs: Long = 25 * 60_000L,
    val endAtMs: Long = 0L,
    val pausedRemainingMs: Long = 0L,
) {
    fun status(now: Long): TimerStatus = when {
        endAtMs > 0 && now >= endAtMs -> TimerStatus.FINISHED
        endAtMs > 0 -> TimerStatus.RUNNING
        pausedRemainingMs > 0 -> TimerStatus.PAUSED
        else -> TimerStatus.IDLE
    }

    fun remaining(now: Long): Long = when (status(now)) {
        TimerStatus.RUNNING -> endAtMs - now
        TimerStatus.PAUSED -> pausedRemainingMs
        TimerStatus.FINISHED -> 0L
        TimerStatus.IDLE -> durationMs
    }

    /** 0 at start, 1 when finished. */
    fun progress(now: Long): Float =
        if (durationMs <= 0) 0f else (1f - remaining(now).toFloat() / durationMs).coerceIn(0f, 1f)

    fun start(now: Long): FocusTimer =
        copy(endAtMs = now + if (pausedRemainingMs > 0) pausedRemainingMs else durationMs, pausedRemainingMs = 0L)

    fun pause(now: Long): FocusTimer =
        if (status(now) == TimerStatus.RUNNING) copy(endAtMs = 0L, pausedRemainingMs = (endAtMs - now).coerceAtLeast(1L)) else this

    fun reset(): FocusTimer = copy(endAtMs = 0L, pausedRemainingMs = 0L)

    fun withMinutes(minutes: Int): FocusTimer = FocusTimer(durationMs = minutes * 60_000L)

    val minutes: Int get() = (durationMs / 60_000L).toInt()
}
