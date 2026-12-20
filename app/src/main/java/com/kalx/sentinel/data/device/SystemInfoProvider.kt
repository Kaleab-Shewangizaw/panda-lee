package com.kalx.sentinel.data.device

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.runtime.Immutable

@Immutable
data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val device: String,
    val androidRelease: String,
    val sdkInt: Int,
    val securityPatch: String,
    val socModel: String?,
    val abis: String,
    val cpuCores: Int,
)

@Immutable
data class SystemSnapshot(
    val memTotalBytes: Long,
    val memAvailBytes: Long,
    val lowMemory: Boolean,
    val storageTotalBytes: Long,
    val storageFreeBytes: Long,
    val uptimeMillis: Long,
    /** SENTINEL's own footprint: proportional set size of this process. */
    val selfPssKb: Int,
    val selfHeapUsedBytes: Long,
    val selfHeapMaxBytes: Long,
)

@Immutable
data class MemorySample(val totalBytes: Long, val availBytes: Long, val lowMemory: Boolean, val thresholdBytes: Long) {
    val usedFraction: Float get() = if (totalBytes <= 0) 0f else (totalBytes - availBytes).toFloat() / totalBytes
}

/**
 * On-demand device diagnostics using only public APIs. Nothing here polls: the
 * System screen takes a snapshot when opened and when the user taps REFRESH.
 */
class SystemInfoProvider(context: Context) {

    private val activityManager = context.getSystemService(ActivityManager::class.java)

    val deviceInfo: DeviceInfo by lazy {
        DeviceInfo(
            manufacturer = Build.MANUFACTURER.uppercase(),
            model = Build.MODEL,
            device = Build.DEVICE,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
            } else null,
            abis = Build.SUPPORTED_ABIS.joinToString(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
        )
    }

    /** Cheap memory reading for the live monitor (no Debug.getMemoryInfo). */
    fun memory(): MemorySample {
        val mem = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        return MemorySample(mem.totalMem, mem.availMem, mem.lowMemory, mem.threshold)
    }

    /** Call off the main thread: StatFs and Debug.getMemoryInfo do I/O. */
    fun snapshot(): SystemSnapshot {
        val mem = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val stat = StatFs(Environment.getDataDirectory().path)
        val debugMem = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        val rt = Runtime.getRuntime()
        return SystemSnapshot(
            memTotalBytes = mem.totalMem,
            memAvailBytes = mem.availMem,
            lowMemory = mem.lowMemory,
            storageTotalBytes = stat.totalBytes,
            storageFreeBytes = stat.availableBytes,
            uptimeMillis = SystemClock.elapsedRealtime(),
            selfPssKb = debugMem.totalPss,
            selfHeapUsedBytes = rt.totalMemory() - rt.freeMemory(),
            selfHeapMaxBytes = rt.maxMemory(),
        )
    }
}
