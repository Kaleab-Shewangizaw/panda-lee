package com.kalx.sentinel.data.usage

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.kalx.sentinel.SentinelApplication
import com.kalx.sentinel.data.notify.Notifications
import com.kalx.sentinel.domain.usage.DayUsage
import com.kalx.sentinel.domain.usage.Limits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * Checks app limits and the daily goal, posts one notification per limit per
 * day, and schedules the next check with AlarmManager.
 *
 * SENTINEL is not running while you use another app, so checks are scheduled:
 * the next one is due when the app now in the foreground would reach its limit
 * (or the goal would be reached), and at least every 15 minutes while any limit
 * or goal is set. With "Alarms & reminders" access the alarm is exact; without
 * it Android may delay it by several minutes.
 *
 * This only notifies. A home screen cannot close or block other apps.
 */
class UsageAlerts(private val context: Context) {
    private val app get() = context.applicationContext as SentinelApplication
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    private val _nextCheckAt = MutableStateFlow<Long?>(null)
    /** When the next check is scheduled in this process (null: none). */
    val nextCheckAt: StateFlow<Long?> = _nextCheckAt.asStateFlow()

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    /** Runs a check now and schedules the next one. Safe to call often. */
    suspend fun check() = mutex.withLock {
        val c = app.container
        val settings = c.settings.current()
        if (settings.appLimits.isEmpty() && settings.dailyGoalMinutes <= 0) {
            cancel()
            return@withLock
        }
        val usage = c.usage.today()
        if (usage == null) { // no Usage access: nothing to measure
            cancel()
            return@withLock
        }
        val today = LocalDate.now().toString()

        val statuses = Limits.statuses(usage.perApp, settings.appLimits)
        val fresh = Limits.newlyExceeded(statuses, c.settings.notifiedLimits(today))
        if (fresh.isNotEmpty()) {
            fresh.forEach { s ->
                Notifications.limitReached(context, s.packageName, c.apps.labelFor(s.packageName) ?: "An app", s.limitMinutes)
            }
            c.settings.addNotifiedLimits(today, fresh.map { it.packageName })
        }

        val goalMs = settings.dailyGoalMinutes * 60_000L
        if (goalMs > 0 && usage.totalMs >= goalMs && !c.settings.goalNotified(today)) {
            Notifications.goalReached(context, settings.dailyGoalMinutes)
            c.settings.setGoalNotified(today)
        }

        schedule(nextDelay(usage, settings.appLimits, goalMs))
    }

    private fun nextDelay(usage: DayUsage, limits: Map<String, Int>, goalMs: Long): Long {
        var delay = MAX_INTERVAL
        val fg = usage.foreground?.takeIf { it !in app.container.usage.excluded }
        if (fg != null) {
            limits[fg]?.let { min -> (min * 60_000L - (usage.perApp[fg] ?: 0L)).takeIf { it > 0 }?.let { delay = minOf(delay, it) } }
            if (goalMs > 0) (goalMs - usage.totalMs).takeIf { it > 0 }?.let { delay = minOf(delay, it) }
        }
        // A small margin so the limit has been crossed when the check runs.
        return (delay + 5_000L).coerceAtLeast(MIN_INTERVAL)
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, UsageCheckReceiver::class.java).setAction(ACTION_CHECK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun schedule(delayMs: Long) {
        val at = System.currentTimeMillis() + delayMs
        try {
            if (canScheduleExact()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent())
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent())
            }
            _nextCheckAt.value = at
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent())
            _nextCheckAt.value = at
        }
    }

    private fun cancel() {
        alarms.cancel(pendingIntent())
        _nextCheckAt.value = null
    }

    /**
     * Called when SENTINEL goes to the background (the user is opening an app):
     * check again shortly, once the new app is in front, so the following check
     * can be timed to that app's remaining limit.
     */
    fun checkSoon() {
        scope.launch {
            try {
                mutex.withLock {
                    val s = app.container.settings.current()
                    if ((s.appLimits.isNotEmpty() || s.dailyGoalMinutes > 0) && app.container.usage.hasAccess()) schedule(SOON)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not schedule a check", e)
            }
        }
    }

    /** Runs [check] without blocking the caller. */
    fun checkAsync() {
        scope.launch {
            try {
                check()
            } catch (e: Exception) {
                Log.w(TAG, "Usage check failed", e)
            }
        }
    }

    companion object {
        private const val TAG = "SentinelUsageAlerts"
        const val ACTION_CHECK = "com.kalx.sentinel.usage.CHECK"
        private const val MAX_INTERVAL = 15 * 60_000L
        private const val MIN_INTERVAL = 60_000L
        private const val SOON = 60_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

/** Receives scheduled checks, and re-arms them after a reboot, app update or time change. */
class UsageCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        val pending = goAsync()
        val alerts = (context.applicationContext as SentinelApplication).container.usageAlerts
        CoroutineScope(Dispatchers.Default).launch {
            try {
                alerts.check()
            } catch (e: Exception) {
                Log.w("SentinelUsageAlerts", "Check failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED = setOf(
            UsageAlerts.ACTION_CHECK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
