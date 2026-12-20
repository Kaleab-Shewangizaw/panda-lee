package com.kalx.sentinel.domain.usage

import androidx.compose.runtime.Immutable

/** The subset of Android UsageEvents SENTINEL uses, mapped to a JVM-only type for testing. */
enum class EventType { RESUMED, PAUSED, SCREEN_OFF, SHUTDOWN, FGS_START, FGS_STOP }

data class UsageEvent(val time: Long, val type: EventType, val packageName: String, val className: String = "")

/** One continuous period an app spent in the foreground. */
@Immutable
data class AppSession(val packageName: String, val start: Long, val end: Long) {
    val durationMs: Long get() = end - start
}

@Immutable
data class DayUsage(
    /** Foreground time per package since local midnight. */
    val perApp: Map<String, Long>,
    /** Sessions clipped to the day, oldest first. */
    val sessions: List<AppSession>,
    /** Foreground time per hour of the day (24 buckets). */
    val hourly: List<Long>,
    val totalMs: Long,
    /** The app in the foreground at query time, if any (excluded packages included). */
    val foreground: String?,
    /** Last time each package left (or is still in) the foreground today. */
    val lastUsed: Map<String, Long>,
    /** Packages with a foreground service still running (started, not stopped) at query time. */
    val runningServices: Set<String>,
) {
    companion object {
        val Empty = DayUsage(emptyMap(), emptyList(), List(24) { 0L }, 0L, null, emptyMap(), emptySet())
    }
}

/**
 * Turns raw usage events into foreground sessions, the same way Android's own
 * screen-time tools do: an app's time runs from its activity resuming until it
 * pauses, another app resumes, or the screen turns off.
 */
object UsageCalculator {
    private const val HOUR = 3_600_000L

    fun compute(
        events: List<UsageEvent>,
        dayStart: Long,
        now: Long,
        excluded: Set<String> = emptySet(),
    ): DayUsage {
        val sessions = ArrayList<AppSession>()
        var current: String? = null
        var currentStart = 0L
        // Activities of the current app that are resumed. An app can resume a second
        // activity before pausing the first; the session ends when none remain.
        val resumed = HashSet<String>()
        val services = HashSet<String>()

        fun close(at: Long) {
            val pkg = current ?: return
            val s = maxOf(currentStart, dayStart)
            val e = minOf(at, now)
            if (e > s) sessions += AppSession(pkg, s, e)
            current = null
            resumed.clear()
        }

        for (ev in events.sortedBy { it.time }) {
            if (ev.time > now) break
            when (ev.type) {
                EventType.RESUMED -> {
                    if (current != ev.packageName) {
                        close(ev.time)
                        current = ev.packageName
                        currentStart = ev.time
                    }
                    resumed += ev.className
                }
                EventType.PAUSED -> if (current == ev.packageName) {
                    resumed -= ev.className
                    if (resumed.isEmpty()) close(ev.time)
                }
                EventType.SCREEN_OFF, EventType.SHUTDOWN -> {
                    close(ev.time)
                    if (ev.type == EventType.SHUTDOWN) services.clear()
                }
                EventType.FGS_START -> services += ev.packageName
                EventType.FGS_STOP -> services -= ev.packageName
            }
        }
        val foreground = current
        close(now)

        val counted = sessions.filter { it.packageName !in excluded }
        val perApp = HashMap<String, Long>()
        val lastUsed = HashMap<String, Long>()
        val hourly = LongArray(24)
        for (s in counted) {
            perApp.merge(s.packageName, s.durationMs, Long::plus)
            lastUsed.merge(s.packageName, s.end, ::maxOf)
            // split across hour boundaries
            var t = s.start
            while (t < s.end) {
                val hour = ((t - dayStart) / HOUR).toInt().coerceIn(0, 23)
                val bucketEnd = dayStart + (hour + 1) * HOUR
                val e = minOf(s.end, bucketEnd).let { if (it <= t) s.end else it }
                hourly[hour] += e - t
                t = e
            }
        }
        return DayUsage(
            perApp = perApp,
            sessions = counted,
            hourly = hourly.toList(),
            totalMs = perApp.values.sum(),
            foreground = foreground,
            lastUsed = lastUsed,
            runningServices = services - excluded,
        )
    }
}

/** Status of one app against its configured daily limit. */
@Immutable
data class LimitStatus(val packageName: String, val limitMinutes: Int, val usedMs: Long) {
    val limitMs: Long get() = limitMinutes * 60_000L
    val remainingMs: Long get() = limitMs - usedMs
    val exceeded: Boolean get() = usedMs >= limitMs
    val fraction: Float get() = if (limitMs <= 0) 0f else (usedMs.toFloat() / limitMs).coerceIn(0f, 1f)
}

object Limits {
    fun statuses(perApp: Map<String, Long>, limits: Map<String, Int>): List<LimitStatus> =
        limits.filterValues { it > 0 }
            .map { (pkg, min) -> LimitStatus(pkg, min, perApp[pkg] ?: 0L) }
            .sortedWith(compareByDescending<LimitStatus> { it.exceeded }.thenBy { it.remainingMs })

    /** Packages whose limit is reached and which haven't been notified yet today. */
    fun newlyExceeded(statuses: List<LimitStatus>, alreadyNotified: Set<String>): List<LimitStatus> =
        statuses.filter { it.exceeded && it.packageName !in alreadyNotified }
}

/** "2h 15m", "45m", "<1m". */
fun formatDuration(ms: Long): String {
    val totalMin = ms / 60_000
    if (ms in 1 until 60_000) return "<1m"
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
