package com.kalx.sentinel.data.time

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import java.time.ZonedDateTime

/**
 * Emits the current time aligned to the second or minute boundary.
 *
 * Cold flow: it only runs while collected, and the UI collects it only while the
 * launcher is visible. A broadcast receiver adds an immediate emission when the
 * user changes the time or timezone, so the display never lags behind those.
 */
class ClockSource(private val context: Context) {

    fun ticks(everySecond: Boolean): Flow<ZonedDateTime> =
        merge(alignedTicks(everySecond), timeChanges()).map { ZonedDateTime.now() }

    private fun alignedTicks(everySecond: Boolean): Flow<Unit> = flow {
        val period = if (everySecond) 1_000L else 60_000L
        while (true) {
            emit(Unit)
            val now = System.currentTimeMillis()
            delay(period - now % period + 5) // +5ms so we land just after the boundary
        }
    }

    private fun timeChanges(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
    }
}
