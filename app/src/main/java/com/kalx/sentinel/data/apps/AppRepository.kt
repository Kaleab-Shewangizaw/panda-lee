package com.kalx.sentinel.data.apps

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.kalx.sentinel.domain.model.AppCategory
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.AppKey
import com.kalx.sentinel.domain.AppSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap

/**
 * Single source of truth for launchable applications.
 *
 * Uses [LauncherApps] (the system service designed for home apps) rather than
 * raw PackageManager queries because it:
 *  - covers every user profile (work profile, Samsung Secure Folder when exposed),
 *  - launches activities correctly for the owning profile,
 *  - pushes package add/remove/update callbacks, so we never poll.
 *
 * The index is loaded once on a background thread and reloaded only when the
 * system reports a package change. Requests are conflated: a burst of callbacks
 * (e.g. a Play Store batch update) results in at most one extra reload.
 */
class AppRepository(
    context: Context,
    scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val ownPackage = appContext.packageName

    private val _apps = MutableStateFlow<List<AppEntry>?>(null) // null = first load pending
    val apps: StateFlow<List<AppEntry>?> = _apps.asStateFlow()

    /** Latest activity info per key, needed to load icons lazily. */
    private val activityInfo = ConcurrentHashMap<AppKey, LauncherActivityInfo>()
    private val profiles = ConcurrentHashMap<Long, UserHandle>()
    private val packageVersions = ConcurrentHashMap<String, Int>()

    private val reloadRequests = Channel<Unit>(Channel.CONFLATED)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach(::changed)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach(::changed)
    }

    /** Work profile paused/resumed, added/removed. */
    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reload()
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(
            appContext,
            profileReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
                addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
                addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scope.launch(Dispatchers.IO) {
            // Publish the last known index immediately; the live reload follows.
            readCache()?.let { cached -> if (_apps.value == null) _apps.value = cached }
            for (request in reloadRequests) {
                try {
                    _apps.value = load()
                } catch (t: Throwable) {
                    Log.e(TAG, "App index load failed", t)
                    if (_apps.value == null) _apps.value = emptyList()
                }
            }
        }
        reload()
    }

    fun reload() {
        reloadRequests.trySend(Unit)
    }

    private fun changed(packageName: String) {
        packageVersions.merge(packageName, 1, Int::plus)
        reload()
    }

    private fun load(): List<AppEntry> {
        val start = System.nanoTime()
        val mainUser = Process.myUserHandle()
        val freshInfo = HashMap<AppKey, LauncherActivityInfo>()
        val entries = ArrayList<AppEntry>(256)

        for (user in launcherApps.profiles) {
            // A paused work profile's apps can't be launched; hide them until resumed.
            if (user != mainUser && userManager.isQuietModeEnabled(user)) continue
            val serial = userManager.getSerialNumberForUser(user)
            profiles[serial] = user
            for (info in launcherApps.getActivityList(null, user)) {
                val component = info.componentName
                if (component.packageName == ownPackage) continue
                val key = AppKey(component.packageName, component.className, serial)
                val label = info.label?.toString()?.trim().orEmpty().ifEmpty { component.packageName }
                freshInfo[key] = info
                entries += AppEntry(
                    key = key,
                    label = label,
                    searchLabel = AppSearch.normalize(label),
                    isSystemApp = info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    isWorkProfile = user != mainUser,
                    iconVersion = packageVersions[component.packageName] ?: 0,
                    category = AppCategory.fromPlatform(info.applicationInfo.category),
                )
            }
        }

        activityInfo.keys.retainAll(freshInfo.keys)
        activityInfo.putAll(freshInfo)

        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        entries.sortWith(compareBy(collator) { it.label })
        Log.i(TAG, "Indexed ${entries.size} apps in ${(System.nanoTime() - start) / 1_000_000} ms")
        writeCache(entries)
        return entries
    }

    // ---- on-disk index cache
    //
    // Reading every app's label can take seconds on a cold, mid-range phone
    // (each label loads that app's resources). We keep the last index as a
    // tiny TSV so the workspace is populated instantly at process start.

    private val cacheFile = File(appContext.filesDir, "app_index_v2.tsv")

    private fun readCache(): List<AppEntry>? = try {
        if (!cacheFile.exists()) null else cacheFile.readLines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 6) return@mapNotNull null
            val flags = p[3].toIntOrNull() ?: 0
            val category = AppCategory.entries.getOrNull(p[4].toIntOrNull() ?: -1) ?: AppCategory.OTHER
            val label = p.subList(5, p.size).joinToString("\t")
            AppEntry(
                key = AppKey(p[0], p[1], p[2].toLongOrNull() ?: return@mapNotNull null),
                label = label,
                searchLabel = AppSearch.normalize(label),
                isSystemApp = flags and 1 != 0,
                isWorkProfile = flags and 2 != 0,
                category = category,
            )
        }.takeIf { it.isNotEmpty() }
    } catch (e: Exception) {
        Log.w(TAG, "Index cache unreadable", e)
        null
    }

    private fun writeCache(entries: List<AppEntry>) {
        try {
            val tmp = File(cacheFile.path + ".tmp")
            tmp.writeText(entries.joinToString("\n") { e ->
                val flags = (if (e.isSystemApp) 1 else 0) or (if (e.isWorkProfile) 2 else 0)
                "${e.key.packageName}\t${e.key.className}\t${e.key.userSerial}\t$flags\t${e.category.ordinal}\t${e.label.replace('\n', ' ')}"
            })
            tmp.renameTo(cacheFile)
        } catch (e: Exception) {
            Log.w(TAG, "Index cache not written", e)
        }
    }

    /** Activity info for icons; resolves a single app directly if the full index isn't loaded yet. */
    internal fun activityInfo(key: AppKey): LauncherActivityInfo? = activityInfo[key] ?: run {
        val user = userFor(key) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(key.packageName, key.className))
        launcherApps.resolveActivity(intent, user)?.also { activityInfo[key] = it }
    }

    private fun userFor(key: AppKey): UserHandle? = profiles[key.userSerial]
        ?: userManager.getUserForSerialNumber(key.userSerial)?.also { profiles[key.userSerial] = it }

    /** Launch an app. Returns false if the activity no longer exists or the profile is locked. */
    fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?): Boolean {
        val user = userFor(key) ?: return false
        return try {
            launcherApps.startMainActivity(ComponentName(key.packageName, key.className), user, sourceBounds, options)
            true
        } catch (e: Exception) { // ActivityNotFoundException, SecurityException
            Log.w(TAG, "Launch failed for ${key.flatten()}", e)
            reload()
            false
        }
    }

    /** Opens the system "App info" page for the app's owning profile. */
    fun openAppDetails(key: AppKey, sourceBounds: Rect?): Boolean {
        val user = userFor(key) ?: return false
        return try {
            launcherApps.startAppDetailsActivity(ComponentName(key.packageName, key.className), user, sourceBounds, null)
            true
        } catch (e: Exception) {
            Log.w(TAG, "App details failed for ${key.flatten()}", e)
            false
        }
    }

    fun userHandle(key: AppKey): UserHandle? = userFor(key)

    /** Best display label for a package: the launcher label, else the app label, else null. */
    fun labelFor(packageName: String): String? {
        _apps.value?.firstOrNull { it.packageName == packageName }?.let { return it.label }
        return try {
            val pm = appContext.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString().takeIf { it.isNotBlank() && it != packageName }
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val TAG = "SentinelApps"
    }
}
