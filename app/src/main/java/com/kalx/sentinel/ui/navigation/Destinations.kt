package com.kalx.sentinel.ui.navigation

import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import com.kalx.sentinel.domain.tools.Destination
import com.kalx.sentinel.ui.SystemActions

/** Performs a [Destination]: either a launcher layer or a public Android settings screen. */
fun LauncherViewModel.go(destination: Destination, systemActions: SystemActions) {
    when (destination) {
        Destination.HOME -> goTo(WorkspacePage.HOME)
        Destination.APPS -> goTo(WorkspacePage.APPS)
        Destination.SCREEN_TIME -> goTo(WorkspacePage.SCREEN_TIME)
        Destination.ACTIVITY -> goTo(WorkspacePage.ACTIVITY)
        Destination.PLANNER -> goTo(WorkspacePage.PLANNER)
        Destination.TOOLBOX -> openToolbox()
        Destination.CALCULATOR -> openToolbox(ToolboxTool.CALCULATOR)
        Destination.SCRATCHPAD -> openToolbox(ToolboxTool.SCRATCHPAD)
        Destination.DEVELOPER -> openToolbox(ToolboxTool.DEVELOPER)
        Destination.TIME -> openToolbox(ToolboxTool.TIME)
        Destination.CODEC -> openToolbox(ToolboxTool.CODEC)
        Destination.MONITOR -> openToolbox(ToolboxTool.MONITOR)
        Destination.LAUNCHER_SETTINGS -> openSettings()
        Destination.ARRANGE -> changeEditMode(true)
        else -> {
            closePalette()
            systemActions.open(systemIntent(destination) ?: return)
        }
    }
}

fun systemIntent(destination: Destination): Intent? = when (destination) {
    Destination.WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
    Destination.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
    Destination.DEVELOPER_OPTIONS -> Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
    Destination.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
    Destination.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
    Destination.SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
    Destination.ANDROID_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
    Destination.ALARMS -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
    else -> null
}
