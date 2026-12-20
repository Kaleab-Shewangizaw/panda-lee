package com.kalx.sentinel.data.timer

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.kalx.sentinel.R
import com.kalx.sentinel.SentinelApplication
import com.kalx.sentinel.data.notify.Notifications
import com.kalx.sentinel.domain.FocusTimer
import com.kalx.sentinel.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps a running focus session alive while the user is in other apps or the
 * screen is off, then announces it. A foreground service is the platform's
 * supported mechanism for user-started, user-visible timing work:
 *
 *  - the ongoing notification shows a live countdown (system chronometer, so no
 *    per-second updates from us) with Pause and Stop actions,
 *  - a partial wake lock, held only until the end time, lets the completion
 *    fire on time even if the device would otherwise sleep,
 *  - the timer itself is persisted as an end timestamp, so if the process dies
 *    nothing is lost: START_STICKY or the next app start re-syncs from storage.
 */
class FocusTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var scheduledEnd = 0L
    private val repo get() = (application as SentinelApplication).container.settings

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must enter the foreground promptly after startForegroundService().
        if (!goForeground(null)) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_PAUSE -> scope.launch { repo.updateTimer { it.pause(System.currentTimeMillis()) }; sync() }
            ACTION_STOP -> scope.launch { repo.updateTimer { it.reset() }; sync() }
            else -> scope.launch { sync() }
        }
        return START_STICKY
    }

    /** Aligns the service with the persisted timer: run until the end, or finish and stop. */
    private suspend fun sync() {
        val timer = repo.current().timer
        val now = System.currentTimeMillis()
        when (timer.status(now)) {
            TimerStatus.RUNNING -> {
                goForeground(timer)
                schedule(timer.endAtMs)
            }
            TimerStatus.FINISHED -> finish(timer)
            TimerStatus.PAUSED, TimerStatus.IDLE -> stop()
        }
    }

    private fun schedule(endAt: Long) {
        if (scheduledEnd == endAt) return
        scheduledEnd = endAt
        handler.removeCallbacksAndMessages(null)
        val remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
        acquireWakeLock(remaining + 15_000L)
        handler.postDelayed({ scope.launch { sync() } }, remaining)
    }

    private suspend fun finish(timer: FocusTimer) {
        if (repo.claimTimerNotification(timer.endAtMs)) Notifications.timerFinished(this, timer.minutes)
        stop()
    }

    private fun stop() {
        handler.removeCallbacksAndMessages(null)
        scheduledEnd = 0L
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(timer: FocusTimer?): Boolean = try {
        Notifications.ensureChannels(this)
        ServiceCompat.startForeground(
            this, Notifications.ID_TIMER_RUNNING, buildNotification(timer),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        _running.value = true
        true
    } catch (e: Exception) {
        // ForegroundServiceStartNotAllowedException (started from the background) or a
        // missing permission: the persisted timer still completes when SENTINEL is reopened.
        Log.w(TAG, "Could not start the timer service", e)
        stopSelf()
        false
    }

    private fun buildNotification(timer: FocusTimer?): Notification {
        val b = NotificationCompat.Builder(this, Notifications.CHANNEL_TIMER_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Focus session")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(Notifications.openApp(this, page = 0, requestCode = 1))
        if (timer != null) {
            b.setContentText("${timer.minutes}-minute session in progress")
                .setWhen(timer.endAtMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .addAction(0, "Pause", action(ACTION_PAUSE, 10))
                .addAction(0, "Stop", action(ACTION_STOP, 11))
        } else {
            b.setContentText("Starting…")
        }
        return b.build()
    }

    private fun action(name: String, code: Int): PendingIntent =
        PendingIntent.getService(
            this, code, Intent(this, FocusTimerService::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun acquireWakeLock(timeoutMs: Long) {
        releaseWakeLock()
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sentinel:focus-timer").apply {
            setReferenceCounted(false)
            acquire(timeoutMs)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseWakeLock()
        scope.cancel()
        _running.value = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SentinelTimer"
        const val ACTION_SYNC = "com.kalx.sentinel.timer.SYNC"
        const val ACTION_PAUSE = "com.kalx.sentinel.timer.PAUSE"
        const val ACTION_STOP = "com.kalx.sentinel.timer.STOP"

        private val _running = MutableStateFlow(false)
        /** Whether the service is alive in this process (shown on the Activity page). */
        val running: StateFlow<Boolean> = _running.asStateFlow()

        /** Call only while SENTINEL is in the foreground (Android 12+ background-start rules). */
        fun sync(context: Context) {
            try {
                context.startForegroundService(Intent(context, FocusTimerService::class.java).setAction(ACTION_SYNC))
            } catch (e: Exception) {
                Log.w(TAG, "Timer service start refused", e)
            }
        }
    }
}
