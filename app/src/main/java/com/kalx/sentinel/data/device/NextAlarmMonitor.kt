package com.kalx.sentinel.data.device

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The next user-visible alarm set in *any* clock app (Samsung Clock included),
 * via AlarmManager.getNextAlarmClock(). No permission needed; updates arrive via
 * ACTION_NEXT_ALARM_CLOCK_CHANGED. Emits epoch millis, or null when none is set.
 */
class NextAlarmMonitor(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun observe(): Flow<Long?> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(current())
            }
        }
        trySend(current())
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    fun current(): Long? = alarmManager?.nextAlarmClock?.triggerTime
}
