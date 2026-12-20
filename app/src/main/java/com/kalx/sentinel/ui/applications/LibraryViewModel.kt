package com.kalx.sentinel.ui.applications

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.data.apps.AppRepository
import com.kalx.sentinel.data.settings.SettingsRepository
import com.kalx.sentinel.domain.AppSearch
import com.kalx.sentinel.domain.model.AppCategory
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.AppKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ways to narrow the application list. */
sealed interface AppFilter {
    val label: String

    data object All : AppFilter { override val label = "All apps" }
    data object Pinned : AppFilter { override val label = "Pinned" }
    data object Limited : AppFilter { override val label = "With limits" }
    data class Category(val category: AppCategory) : AppFilter { override val label = category.label }
    data object Installed : AppFilter { override val label = "Installed by you" }
    data object System : AppFilter { override val label = "System" }
    data object Work : AppFilter { override val label = "Work profile" }
}

@Immutable
data class LibraryUiState(
    val loading: Boolean = true,
    val apps: List<AppEntry> = emptyList(),
    /** Filters worth showing (non-empty ones, plus the fixed ones), with counts. */
    val filters: List<Pair<AppFilter, Int>> = emptyList(),
    val pinned: Set<String> = emptySet(),
    val limits: Map<String, Int> = emptyMap(),
    val total: Int = 0,
    val topResult: AppEntry? = null,
)

class LibraryViewModel(
    appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val query = TextFieldState()
    var filter by mutableStateOf<AppFilter>(AppFilter.All)

    val state: StateFlow<LibraryUiState> = combine(
        appRepository.apps,
        snapshotFlow { query.text.toString() },
        snapshotFlow { filter },
        settingsRepository.settings,
    ) { apps, q, f, settings ->
        val all = apps.orEmpty()
        val pinnedOrder = settings.priorityApps
        val pinned = pinnedOrder.toSet()
        val limits = settings.appLimits
        fun matches(e: AppEntry, filter: AppFilter) = when (filter) {
            AppFilter.All -> true
            AppFilter.Pinned -> e.key.flatten() in pinned
            AppFilter.Limited -> e.packageName in limits
            is AppFilter.Category -> e.category == filter.category
            AppFilter.Installed -> !e.isSystemApp
            AppFilter.System -> e.isSystemApp
            AppFilter.Work -> e.isWorkProfile
        }
        val categories = AppCategory.entries.map { AppFilter.Category(it) }
        val anyCategorised = all.any { it.category != AppCategory.OTHER }
        val candidates = listOf(AppFilter.All, AppFilter.Pinned, AppFilter.Limited) +
            (if (anyCategorised) categories else emptyList()) +
            listOf(AppFilter.Installed, AppFilter.System, AppFilter.Work)
        val filters = candidates.map { it to all.count { e -> matches(e, it) } }
            .filter { (lf, n) -> n > 0 || lf == AppFilter.All || lf == AppFilter.Pinned || lf == f }

        var results = AppSearch.filter(all.filter { matches(it, f) }, q)
        if (f == AppFilter.Pinned && q.isBlank()) {
            // Pinned apps in the user's order (the Home order).
            val order = pinnedOrder.withIndex().associate { (i, k) -> k to i }
            results = results.sortedBy { order[it.key.flatten()] ?: Int.MAX_VALUE }
        }
        LibraryUiState(
            loading = apps == null,
            apps = results,
            filters = filters,
            pinned = pinned,
            limits = limits,
            total = all.size,
            topResult = if (q.isNotBlank()) results.firstOrNull() else null,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUiState())

    fun togglePinned(entry: AppEntry, onFull: () -> Unit) {
        viewModelScope.launch {
            if (!settingsRepository.togglePriority(entry.key.flatten())) onFull()
        }
    }

    fun isPinned(key: AppKey) = key.flatten() in state.value.pinned

    fun reset() {
        query.clearText()
        filter = AppFilter.All
    }
}
