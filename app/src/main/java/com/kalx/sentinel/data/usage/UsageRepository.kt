package com.kalx.sentinel.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri
import com.kalx.sentinel.domain.usage.DayUsage
import com.kalx.sentinel.domain.usage.EventType
import com.kalx.sentinel.domain.usage.UsageCalculator
import com.kalx.sentinel.domain.usage.UsageEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/**
 * Today's app usage, read on the device from UsageStatsManager. Needs the
 * special "Usage access" permission (PACKAGE_USAGE_STATS), which only the
 * user can grant in system settings. Nothing is stored or sent anywhere:
 * every query reads the system's own event log.
 */
class UsageRepository(context: Context) {
    private val app = context.applicationContext
    private val usm = app.getSystemService(UsageStatsManager::class.java)
    private val appOps = app.getSystemService(AppOpsManager::class.java)

    /** Packages left out of screen-time totals: SENTINEL itself (the home screen) and the system UI. */
    val excluded: Set<String> = setOf(app.packageName, "com.android.systemui")

    @Suppress("DEPRECATION") // still the documented check for API 29+; no replacement covers minSdk 29
    fun hasAccess(): Boolean = try {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName) ==
            AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) {
        false
    }

    /** The Usage access page, opened on SENTINEL's entry where the device supports it. */
    fun accessSettingsIntents(): List<Intent> = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData("package:${app.packageName}".toUri()),
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
    )

    fun dayStart(zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Today's usage, or null without permission. Runs on the IO dispatcher. */
    suspend fun today(now: Long = System.currentTimeMillis()): DayUsage? = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext null
        val start = dayStart()
        // Start a little before midnight so an app already open at midnight is counted from 00:00.
        val events = readEvents(start - LOOKBACK_MS, now) ?: return@withContext null
        UsageCalculator.compute(events, start, now, excluded)
    }

    private fun readEvents(from: Long, to: Long): List<UsageEvent>? = try {
        val out = ArrayList<UsageEvent>(2048)
        val raw = usm.queryEvents(from, to)
        val e = UsageEvents.Event()
        while (raw.hasNextEvent()) {
            raw.getNextEvent(e)
            val type = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> EventType.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> EventType.PAUSED
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> EventType.SCREEN_OFF
                UsageEvents.Event.DEVICE_SHUTDOWN -> EventType.SHUTDOWN
                UsageEvents.Event.FOREGROUND_SERVICE_START -> EventType.FGS_START
                UsageEvents.Event.FOREGROUND_SERVICE_STOP -> EventType.FGS_STOP
                else -> null
            } ?: continue
            out += UsageEvent(e.timeStamp, type, e.packageName ?: continue, e.className.orEmpty())
        }
        out
    } catch (e: SecurityException) {
        Log.w(TAG, "Usage access revoked", e)
        null
    }

    private companion object {
        const val TAG = "SentinelUsage"
        const val LOOKBACK_MS = 2 * 3_600_000L
    }
}
