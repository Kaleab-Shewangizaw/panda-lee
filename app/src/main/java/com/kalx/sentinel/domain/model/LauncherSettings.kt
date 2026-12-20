package com.kalx.sentinel.domain.model

import androidx.compose.runtime.Immutable
import com.kalx.sentinel.domain.FocusTimer

enum class ClockFormat { SYSTEM, H24, H12 }

/** Solid colour themes: one neutral base each, with a single restrained accent. */
enum class ThemeOption(val displayName: String, val isLight: Boolean = false) {
    GRAPHITE("Graphite"),
    TERMINAL("Terminal"),
    AMBER("Amber"),
    PAPER("Paper", isLight = true),
}

/** What is rendered behind the workspace. */
enum class BackdropOption(val displayName: String) {
    AMBIENT("Ambient"),
    SOLID("Solid"),
    WALLPAPER("Wallpaper"),
}

/** Extra text scaling on top of the system font size. */
enum class TextScale(val displayName: String, val factor: Float) {
    DEFAULT("Default", 1f),
    LARGE("Large", 1.12f),
    LARGER("Larger", 1.25f),
}

@Immutable
data class LauncherSettings(
    val userName: String = "",
    val clockFormat: ClockFormat = ClockFormat.SYSTEM,
    val showSeconds: Boolean = false,
    val theme: ThemeOption = ThemeOption.GRAPHITE,
    val backdrop: BackdropOption = BackdropOption.AMBIENT,
    /** Hide the status bar on the home screen (it still appears with a swipe). */
    val hideStatusBar: Boolean = true,
    /** Voice commands answer out loud. */
    val voiceReplies: Boolean = true,
    // accessibility
    val reduceMotion: Boolean = false,
    val highContrast: Boolean = false,
    val textScale: TextScale = TextScale.DEFAULT,
    /** Ordered flattened [AppKey]s shown in the priority area. */
    val priorityApps: List<String> = emptyList(),
    /** Today's focus text and the ISO date it was written for. */
    val focusText: String = "",
    val focusDate: String = "",
    val timer: FocusTimer = FocusTimer(),
    /** Time-zone ids shown in the Time tool. */
    val worldZones: List<String> = DefaultZones,
    /** Overall daily screen-time goal in minutes; 0 = no goal. */
    val dailyGoalMinutes: Int = 0,
    /** Per-app daily limits: package name → minutes. */
    val appLimits: Map<String, Int> = emptyMap(),
) {
    companion object {
        const val MAX_PRIORITY = 12
        const val MAX_SCRATCH = 20_000
        val FocusDurations = listOf(10, 15, 25, 30, 45, 60, 90)
        val LimitChoices = listOf(15, 30, 45, 60, 90, 120, 180)
        val GoalChoices = listOf(60, 120, 180, 240, 300, 360)
        val DefaultZones = listOf("UTC", "America/Los_Angeles", "America/New_York", "Europe/London", "Asia/Tokyo")
        val ZoneChoices = listOf(
            "UTC", "America/Los_Angeles", "America/Denver", "America/Chicago", "America/New_York", "America/Sao_Paulo",
            "Europe/London", "Europe/Berlin", "Europe/Istanbul", "Africa/Lagos", "Africa/Cairo", "Africa/Addis_Ababa",
            "Africa/Nairobi", "Asia/Dubai", "Asia/Kolkata", "Asia/Singapore", "Asia/Shanghai", "Asia/Tokyo",
            "Australia/Sydney", "Pacific/Auckland",
        )
    }
}
