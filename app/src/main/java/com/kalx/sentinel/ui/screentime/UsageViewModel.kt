package com.kalx.sentinel.ui.screentime

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.usage.DayUsage
import com.kalx.sentinel.domain.usage.LimitStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One app's usage today, with its limit if it has one. */
@Immutable
data class AppUsage(
    val packageName: String,
    val label: String,
    val entry: AppEntry?,
    val usedMs: Long,
    val limit: LimitStatus?,
)

@Immutable
data class UsageUi(
    /** False until the first read finishes. */
    val loaded: Boolean = false,
    val hasAccess: Boolean = false,
    val day: DayUsage = DayUsage.Empty,
    val updatedAt: Long = 0L,
    /** Apps used today plus apps with a limit, most used first. */
    val apps: List<AppUsage> = emptyList(),
    /** Time in packages SENTINEL can't name (no launcher entry), shown as one line. */
    val unlistedMs: Long = 0L,
    val goalMinutes: Int = 0,
    val limits: Map<String, Int> = emptyMap(),
) {
    val goalMs: Long get() = goalMinutes * 60_000L
    val exceeded: List<AppUsage> get() = apps.filter { it.limit?.exceeded == true }
    private val byPackage: Map<String, AppUsage> by lazy { apps.associateBy { it.packageName } }
    fun usage(pkg: String): AppUsage? = byPackage[pkg]
}

/**
 * Today's usage for the Screen time, Activity and Applications pages. Reads
 * are on demand: when a page becomes visible, every minute while it stays
 * visible, and on manual refresh. Nothing is stored.
 */
class UsageViewModel(private val container: AppContainer) : ViewModel() {

    private data class Raw(val loaded: Boolean, val access: Boolean, val day: DayUsage?, val at: Long)

    private val raw = MutableStateFlow(Raw(false, container.usage.hasAccess(), null, 0L))
    private val mutex = Mutex()

    val state: StateFlow<UsageUi> = combine(raw, container.settings.settings, container.apps.apps) { r, s, apps ->
        val day = r.day ?: DayUsage.Empty
        val entries = HashMap<String, AppEntry>()
        apps.orEmpty().sortedBy { it.isWorkProfile }.forEach { entries.putIfAbsent(it.packageName, it) }
        val packages = day.perApp.keys + s.appLimits.keys
        var unlisted = 0L
        val rows = packages.mapNotNull { pkg ->
            val used = day.perApp[pkg] ?: 0L
            val entry = entries[pkg]
            val label = entry?.label ?: container.apps.labelFor(pkg)
            if (label == null) {
                unlisted += used
                return@mapNotNull null
            }
            val limit = s.appLimits[pkg]?.let { LimitStatus(pkg, it, used) }
            AppUsage(pkg, label, entry, used, limit)
        }.sortedWith(compareByDescending<AppUsage> { it.usedMs }.thenBy { it.label })
        UsageUi(
            loaded = r.loaded,
            hasAccess = r.access,
            day = day,
            updatedAt = r.at,
            apps = rows,
            unlistedMs = unlisted,
            goalMinutes = s.dailyGoalMinutes,
            limits = s.appLimits,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UsageUi())

    fun refresh() {
        viewModelScope.launch {
            mutex.withLock {
                val access = container.usage.hasAccess()
                val day = if (access) container.usage.today() else null
                raw.value = Raw(true, access, day, System.currentTimeMillis())
            }
        }
    }

    fun setGoal(minutes: Int) {
        viewModelScope.launch {
            container.settings.setDailyGoal(minutes)
            container.usageAlerts.check()
        }
    }

    fun setLimit(packageName: String, minutes: Int) {
        viewModelScope.launch {
            container.settings.setAppLimit(packageName, minutes)
            container.usageAlerts.check()
        }
    }
}
