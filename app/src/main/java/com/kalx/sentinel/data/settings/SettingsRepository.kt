package com.kalx.sentinel.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kalx.sentinel.domain.FocusTimer
import com.kalx.sentinel.domain.model.BackdropOption
import com.kalx.sentinel.domain.model.ClockFormat
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.model.TextScale
import com.kalx.sentinel.domain.model.ThemeOption
import com.kalx.sentinel.domain.planner.PlannerTask
import com.kalx.sentinel.domain.planner.TaskCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "sentinel_settings")

/**
 * Persistent launcher state (Jetpack DataStore: async, transactional, survives
 * reboots). Preferences are one app-wide StateFlow; bulkier data (scratchpad,
 * tasks) are separate flows so editing them doesn't recompose the launcher.
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    scope: CoroutineScope,
) {
    private object Keys {
        val userName = stringPreferencesKey("user_name")
        val clockFormat = stringPreferencesKey("clock_format")
        val showSeconds = booleanPreferencesKey("show_seconds_v2")
        val theme = stringPreferencesKey("theme_v3")
        val backdrop = stringPreferencesKey("backdrop_v3")
        val hideStatusBar = booleanPreferencesKey("hide_status_bar")
        val voiceReplies = booleanPreferencesKey("voice_replies")
        val priority = stringPreferencesKey("favorites") // same key since V0.1: pins carry over
        val focusText = stringPreferencesKey("focus_text")
        val focusDate = stringPreferencesKey("focus_date")
        val timerMinutes = intPreferencesKey("timer_minutes")
        val timerEndAt = longPreferencesKey("timer_end_at")
        val timerPaused = longPreferencesKey("timer_paused_remaining")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val highContrast = booleanPreferencesKey("high_contrast")
        val textScale = stringPreferencesKey("text_scale")
        val worldZones = stringPreferencesKey("world_zones")
        val scratchpad = stringPreferencesKey("scratchpad")
        val dailyGoal = intPreferencesKey("daily_goal_minutes")
        val appLimits = stringPreferencesKey("app_limits")
        val tasks = stringPreferencesKey("tasks_v1")
        /** "yyyy-mm-dd|pkg,pkg" — limits already notified today. */
        val notifiedLimits = stringPreferencesKey("notified_limits")
        val notifiedGoal = stringPreferencesKey("notified_goal_date")
        val notifiedTimerEnd = longPreferencesKey("notified_timer_end")
    }

    private val safeData = dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val settings: StateFlow<LauncherSettings> = safeData
        .map(::toSettings)
        .stateIn(scope, SharingStarted.Eagerly, LauncherSettings())

    /** The persisted value (waits for the first disk read). */
    suspend fun current(): LauncherSettings = toSettings(safeData.first())

    private fun toSettings(p: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            userName = p[Keys.userName] ?: d.userName,
            clockFormat = p[Keys.clockFormat].toEnum(d.clockFormat),
            showSeconds = p[Keys.showSeconds] ?: d.showSeconds,
            theme = p[Keys.theme].toEnum(d.theme),
            backdrop = p[Keys.backdrop].toEnum(d.backdrop),
            hideStatusBar = p[Keys.hideStatusBar] ?: d.hideStatusBar,
            voiceReplies = p[Keys.voiceReplies] ?: d.voiceReplies,
            reduceMotion = p[Keys.reduceMotion] ?: d.reduceMotion,
            highContrast = p[Keys.highContrast] ?: d.highContrast,
            textScale = p[Keys.textScale].toEnum(d.textScale),
            worldZones = p[Keys.worldZones]?.split(',')?.filter { it.isNotBlank() } ?: d.worldZones,
            priorityApps = FavoritesCodec.decode(p[Keys.priority]),
            focusText = p[Keys.focusText] ?: d.focusText,
            focusDate = p[Keys.focusDate] ?: d.focusDate,
            timer = FocusTimer(
                durationMs = (p[Keys.timerMinutes] ?: d.timer.minutes) * 60_000L,
                endAtMs = p[Keys.timerEndAt] ?: 0L,
                pausedRemainingMs = p[Keys.timerPaused] ?: 0L,
            ),
            dailyGoalMinutes = p[Keys.dailyGoal] ?: 0,
            appLimits = decodeLimits(p[Keys.appLimits]),
        )
    }

    private suspend fun set(block: (MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }

    suspend fun setUserName(v: String) = set { it[Keys.userName] = v.trim().take(32) }
    suspend fun setClockFormat(v: ClockFormat) = set { it[Keys.clockFormat] = v.name }
    suspend fun setShowSeconds(v: Boolean) = set { it[Keys.showSeconds] = v }
    suspend fun setTheme(v: ThemeOption) = set { it[Keys.theme] = v.name }
    suspend fun setBackdrop(v: BackdropOption) = set { it[Keys.backdrop] = v.name }
    suspend fun setHideStatusBar(v: Boolean) = set { it[Keys.hideStatusBar] = v }
    suspend fun setVoiceReplies(v: Boolean) = set { it[Keys.voiceReplies] = v }
    suspend fun setReduceMotion(v: Boolean) = set { it[Keys.reduceMotion] = v }
    suspend fun setHighContrast(v: Boolean) = set { it[Keys.highContrast] = v }
    suspend fun setTextScale(v: TextScale) = set { it[Keys.textScale] = v.name }
    suspend fun setWorldZones(v: List<String>) = set { it[Keys.worldZones] = v.distinct().joinToString(",") }

    // ---- scratchpad

    val scratchpad: Flow<String> = safeData.map { it[Keys.scratchpad].orEmpty() }.distinctUntilChanged()

    suspend fun scratchpadNow(): String = safeData.first()[Keys.scratchpad].orEmpty()

    suspend fun setScratchpad(text: String) = set { it[Keys.scratchpad] = text.take(LauncherSettings.MAX_SCRATCH) }

    suspend fun appendNote(line: String) = set {
        val current = it[Keys.scratchpad].orEmpty()
        val next = if (current.isEmpty() || current.endsWith("\n")) current + line else current + "\n" + line
        it[Keys.scratchpad] = next.take(LauncherSettings.MAX_SCRATCH)
    }

    // ---- focus

    suspend fun setFocus(text: String, isoDate: String) = set {
        it[Keys.focusText] = text.trim().take(120)
        it[Keys.focusDate] = isoDate
    }

    suspend fun setTimer(timer: FocusTimer) = set {
        it[Keys.timerMinutes] = timer.minutes
        it[Keys.timerEndAt] = timer.endAtMs
        it[Keys.timerPaused] = timer.pausedRemainingMs
    }

    /** Atomically transforms the persisted timer and returns the new value. */
    suspend fun updateTimer(transform: (FocusTimer) -> FocusTimer): FocusTimer {
        var result = FocusTimer()
        dataStore.edit {
            val next = transform(toSettings(it).timer)
            it[Keys.timerMinutes] = next.minutes
            it[Keys.timerEndAt] = next.endAtMs
            it[Keys.timerPaused] = next.pausedRemainingMs
            result = next
        }
        return result
    }

    /** Marks a finished timer as announced; returns false if it already was (no double notification). */
    suspend fun claimTimerNotification(endAt: Long): Boolean {
        var claimed = false
        dataStore.edit {
            if ((it[Keys.notifiedTimerEnd] ?: 0L) != endAt) {
                it[Keys.notifiedTimerEnd] = endAt
                claimed = true
            }
        }
        return claimed
    }

    // ---- priority apps

    /** Adds/removes a priority app. Returns false if the list was full and nothing changed. */
    suspend fun togglePriority(key: String): Boolean {
        var changed = true
        dataStore.edit { prefs ->
            val current = FavoritesCodec.decode(prefs[Keys.priority])
            val next = FavoritesCodec.toggle(current, key, LauncherSettings.MAX_PRIORITY)
            changed = next != current
            prefs[Keys.priority] = FavoritesCodec.encode(next)
        }
        return changed
    }

    suspend fun setPriorityOrder(keys: List<String>) = set {
        it[Keys.priority] = FavoritesCodec.encode(keys.distinct().take(LauncherSettings.MAX_PRIORITY))
    }

    // ---- screen time

    suspend fun setDailyGoal(minutes: Int) = set { it[Keys.dailyGoal] = minutes.coerceIn(0, 24 * 60) }

    /** Sets (minutes > 0) or clears (0) one app's daily limit. */
    suspend fun setAppLimit(packageName: String, minutes: Int) = set {
        val limits = decodeLimits(it[Keys.appLimits]).toMutableMap()
        if (minutes > 0) limits[packageName] = minutes.coerceAtMost(24 * 60) else limits.remove(packageName)
        it[Keys.appLimits] = limits.entries.joinToString(";") { (k, v) -> "$k=$v" }
    }

    /** Packages already notified today (resets with the local calendar day). */
    suspend fun notifiedLimits(today: String): Set<String> {
        val raw = safeData.first()[Keys.notifiedLimits].orEmpty()
        return if (raw.substringBefore('|') == today) raw.substringAfter('|', "").split(',').filter { it.isNotEmpty() }.toSet() else emptySet()
    }

    suspend fun addNotifiedLimits(today: String, packages: Collection<String>) = set {
        val raw = it[Keys.notifiedLimits].orEmpty()
        val existing = if (raw.substringBefore('|') == today) raw.substringAfter('|', "").split(',').filter { p -> p.isNotEmpty() } else emptyList()
        it[Keys.notifiedLimits] = today + "|" + (existing + packages).distinct().joinToString(",")
    }

    suspend fun goalNotified(today: String): Boolean = safeData.first()[Keys.notifiedGoal] == today

    suspend fun setGoalNotified(today: String) = set { it[Keys.notifiedGoal] = today }

    // ---- planner

    val tasks: Flow<List<PlannerTask>> = safeData.map { it[Keys.tasks] }.distinctUntilChanged().map(TaskCodec::decode)

    suspend fun updateTasks(transform: (List<PlannerTask>) -> List<PlannerTask>) = set {
        it[Keys.tasks] = TaskCodec.encode(transform(TaskCodec.decode(it[Keys.tasks])))
    }

    private fun decodeLimits(raw: String?): Map<String, Int> = raw.orEmpty().split(';').mapNotNull { e ->
        val pkg = e.substringBefore('=', "")
        val min = e.substringAfter('=', "").toIntOrNull()
        if (pkg.isEmpty() || min == null || min <= 0) null else pkg to min
    }.toMap()

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
}
