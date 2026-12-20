package com.kalx.sentinel.ui

import android.content.Intent

/** Actions that need the Activity: system dialogs, permission requests and settings pages. */
interface SystemActions {
    fun requestDefaultHome()
    fun openHomeSettings()
    fun open(intent: Intent)

    /** Android 13+ runtime prompt; falls back to SENTINEL's notification settings once the prompt is unavailable. */
    fun requestNotifications()

    /** Settings › Usage access, where only the user can allow SENTINEL to read usage history. */
    fun openUsageAccess()

    /** Settings › Alarms & reminders (Android 12+), for on-time limit checks. */
    fun requestExactAlarms()

    /** Runtime microphone prompt for voice commands; [onResult] gets whether it is now granted. */
    fun requestMicrophone(onResult: (Boolean) -> Unit)
}
