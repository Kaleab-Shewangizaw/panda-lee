package com.kalx.sentinel.data.timer

import android.content.Context
import com.kalx.sentinel.data.notify.Notifications
import com.kalx.sentinel.data.settings.SettingsRepository
import com.kalx.sentinel.domain.FocusTimer
import com.kalx.sentinel.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The single entry point for timer commands. Each command updates the persisted
 * timer atomically, then brings the foreground service in line with it.
 */
class FocusTimerController(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private fun update(transform: (FocusTimer) -> FocusTimer) {
        scope.launch {
            val next = settings.updateTimer(transform)
            val status = next.status(System.currentTimeMillis())
            // Start the service only for a running timer; when it is already running it
            // will see the new state and stop itself (pause / reset).
            if (status == TimerStatus.RUNNING || FocusTimerService.running.value) FocusTimerService.sync(context)
        }
    }

    fun start() = update { it.start(System.currentTimeMillis()) }
    fun pause() = update { it.pause(System.currentTimeMillis()) }
    fun resume() = start()
    fun reset() = update { it.reset() }
    fun setMinutes(minutes: Int) = update { it.withMinutes(minutes) }
    fun startWith(minutes: Int) = update { it.withMinutes(minutes).start(System.currentTimeMillis()) }

    /**
     * Called when SENTINEL comes to the foreground: restarts the service for a
     * running timer whose service was killed, and announces a session that ended
     * while nothing was running (deduplicated, so never twice).
     */
    fun reconcile() {
        scope.launch {
            val timer = settings.current().timer
            when (timer.status(System.currentTimeMillis())) {
                TimerStatus.RUNNING -> if (!FocusTimerService.running.value) FocusTimerService.sync(context)
                TimerStatus.FINISHED -> if (settings.claimTimerNotification(timer.endAtMs)) {
                    Notifications.timerFinished(context, timer.minutes)
                }
                else -> Unit
            }
        }
    }
}
