package com.kalx.sentinel.di

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kalx.sentinel.data.time.ClockSource
import com.kalx.sentinel.data.apps.AppIconCache
import com.kalx.sentinel.data.apps.AppRepository
import com.kalx.sentinel.data.device.BatteryMonitor
import com.kalx.sentinel.data.device.ConnectivityMonitor
import com.kalx.sentinel.data.device.DevStatusProvider
import com.kalx.sentinel.data.device.NextAlarmMonitor
import com.kalx.sentinel.data.device.RadioMonitor
import com.kalx.sentinel.data.device.SystemInfoProvider
import com.kalx.sentinel.data.launcher.DefaultHomeHelper
import com.kalx.sentinel.data.settings.SettingsRepository
import com.kalx.sentinel.data.settings.settingsDataStore
import com.kalx.sentinel.data.timer.FocusTimerController
import com.kalx.sentinel.data.usage.UsageAlerts
import com.kalx.sentinel.data.usage.UsageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency injection: one place that builds the app-wide singletons.
 *
 * A DI framework (Hilt) would add build time and generated code for a graph this
 * small. Future modules (voice, ops, map) add their repositories here; if the
 * graph grows large enough to hurt, migrating to Hilt is mechanical.
 */
class AppContainer(val app: Application) {
    /** Lives as long as the process. Used for app-wide state (settings, app index). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(app.settingsDataStore, applicationScope)
    val apps = AppRepository(app, applicationScope) // starts indexing immediately
    val icons = AppIconCache(app, apps)

    val clock = ClockSource(app)
    val battery = BatteryMonitor(app)
    val connectivity = ConnectivityMonitor(app)
    val radios = RadioMonitor(app)
    val nextAlarm = NextAlarmMonitor(app)
    val systemInfo = SystemInfoProvider(app)
    val devStatus = DevStatusProvider(app)
    val defaultHome = DefaultHomeHelper(app)

    val usage = UsageRepository(app)
    val usageAlerts = UsageAlerts(app)
    val timer = FocusTimerController(app, settings, applicationScope)
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }

/** Activity-scoped ViewModel built from the container. */
@Composable
inline fun <reified VM : ViewModel> containerViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = LocalAppContainer.current
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}
