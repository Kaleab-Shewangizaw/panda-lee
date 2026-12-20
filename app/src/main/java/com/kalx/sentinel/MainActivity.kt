package com.kalx.sentinel

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.kalx.sentinel.data.notify.Notifications
import com.kalx.sentinel.ui.navigation.PermissionState
import com.kalx.sentinel.ui.navigation.WorkspacePage
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import com.kalx.sentinel.ui.components.toast
import com.kalx.sentinel.di.LocalAppContainer
import com.kalx.sentinel.ui.SentinelApp
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.Overlay

/**
 * The single HOME activity.
 *
 * Manifest flags explained:
 *  - singleTask + HOME category: the system reuses this instance; pressing HOME
 *    delivers onNewIntent instead of creating a new activity.
 *  - stateNotNeeded: Android may kill/restart the launcher without restoring
 *    saved state, the standard for home apps.
 *  - excludeFromRecents: the launcher never shows up as a recent task.
 */
class MainActivity : ComponentActivity() {

    private val launcherViewModel: LauncherViewModel by viewModels()
    private val container get() = (application as SentinelApplication).container

    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshDefaultHome()
    }

    private var notificationAskedAt = 0L
    private val notificationRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // An instant denial means Android didn't show its dialog (the user declined it
        // before): send them to SENTINEL's notification settings instead.
        if (!granted && SystemClock.elapsedRealtime() - notificationAskedAt < 400) openNotificationSettings()
        refreshPermissions()
    }

    private var micAskedAt = 0L
    private var micCallback: ((Boolean) -> Unit)? = null
    private val micRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Instant denial: Android no longer shows the dialog, so open SENTINEL's app settings.
        if (!granted && SystemClock.elapsedRealtime() - micAskedAt < 400) {
            startSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
        }
        refreshPermissions()
        micCallback?.invoke(granted)
        micCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val systemActions = object : SystemActions {
            override fun requestDefaultHome() = this@MainActivity.requestDefaultHome()
            override fun openHomeSettings() = startSafely(container.defaultHome.homeSettingsIntent())
            override fun open(intent: Intent) = startSafely(intent)
            override fun requestNotifications() = this@MainActivity.requestNotifications()
            override fun openUsageAccess() {
                val intents = container.usage.accessSettingsIntents()
                val first = intents.firstOrNull { it.resolveActivity(packageManager) != null } ?: intents.last()
                startSafely(first)
            }
            override fun requestMicrophone(onResult: (Boolean) -> Unit) {
                if (hasMicrophone()) { onResult(true); return }
                micCallback = onResult
                micAskedAt = SystemClock.elapsedRealtime()
                micRequest.launch(Manifest.permission.RECORD_AUDIO)
            }
            override fun requestExactAlarms() {
                if (Build.VERSION.SDK_INT >= 31) {
                    startSafely(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:$packageName".toUri()))
                }
            }
        }
        Notifications.ensureChannels(this)
        handlePageExtra(intent)

        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                SentinelApp(navigator = launcherViewModel, systemActions = systemActions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
        refreshPermissions()
        // In the foreground, so the timer service may (re)start; also re-check limits,
        // since returning home is when the user has usually just used an app.
        container.timer.reconcile()
        container.usageAlerts.checkAsync()
    }

    override fun onStop() {
        super.onStop()
        launcherViewModel.onLauncherStopped()
        container.usageAlerts.checkSoon()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            launcherViewModel.onHomePressed()
        }
        handlePageExtra(intent)
    }

    /** Notifications open a specific page (e.g. a limit alert opens Screen time). */
    private fun handlePageExtra(intent: Intent?) {
        val index = intent?.getIntExtra(Notifications.EXTRA_PAGE, -1) ?: -1
        WorkspacePage.entries.getOrNull(index)?.let(launcherViewModel::goTo)
        intent?.removeExtra(Notifications.EXTRA_PAGE)
    }

    /**
     * Hardware keyboard (DeX, Bluetooth keyboards): Ctrl+K opens the command
     * palette, and typing on the bare workspace starts a palette search. Only
     * reached when no text field consumed the key.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val nav = launcherViewModel
        if (event.isCtrlPressed && keyCode == KeyEvent.KEYCODE_K) {
            if (nav.paletteOpen) nav.closePalette() else nav.openPalette()
            return true
        }
        if (!nav.paletteOpen && nav.overlay == Overlay.NONE &&
            (keyCode == KeyEvent.KEYCODE_PAGE_DOWN || keyCode == KeyEvent.KEYCODE_PAGE_UP)
        ) {
            val next = nav.page.ordinal + if (keyCode == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1
            WorkspacePage.entries.getOrNull(next)?.let(nav::goTo)
            return true
        }
        if (!nav.paletteOpen && nav.overlay == Overlay.NONE && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
            val ch = event.unicodeChar
            if (ch > ' '.code && !Character.isISOControl(ch)) {
                nav.openPalette(String(Character.toChars(ch)))
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun refreshPermissions() {
        launcherViewModel.updatePermissions(
            PermissionState(
                notifications = Notifications.canPost(this),
                usageAccess = container.usage.hasAccess(),
                exactAlarms = container.usageAlerts.canScheduleExact(),
                microphone = hasMicrophone(),
            ),
        )
    }

    private fun hasMicrophone() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun requestNotifications() {
        val granted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationAskedAt = SystemClock.elapsedRealtime()
            notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openNotificationSettings() // granted, but notifications are blocked in settings
        }
    }

    private fun openNotificationSettings() {
        startSafely(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private fun refreshDefaultHome() {
        launcherViewModel.updateDefaultHome(container.defaultHome.isDefaultHome())
    }

    private fun requestDefaultHome() {
        val intent = container.defaultHome.requestRoleIntent()
        if (intent == null) {
            startSafely(container.defaultHome.homeSettingsIntent())
            return
        }
        try {
            roleRequest.launch(intent)
        } catch (e: ActivityNotFoundException) {
            startSafely(container.defaultHome.homeSettingsIntent())
        }
    }

    private fun startSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast("Not available on this device")
        } catch (e: SecurityException) {
            toast("Not permitted")
        }
    }
}
