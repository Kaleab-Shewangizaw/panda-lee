package com.kalx.sentinel.ui.home

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.domain.planner.PlannerTask
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.AppKey
import com.kalx.sentinel.domain.model.BatteryState
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.model.NetworkState
import com.kalx.sentinel.domain.model.RadioStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Home workspace state. Every live source is a cold, event-driven flow shared
 * WhileSubscribed: when the home screen isn't visible, collection stops and
 * after 5 s the receivers/callbacks underneath are unregistered.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val whileVisible = SharingStarted.WhileSubscribed(5_000)
    private val settingsRepo = container.settings

    val settings: StateFlow<LauncherSettings> = settingsRepo.settings

    val time: StateFlow<ZonedDateTime> = settings
        .map { it.showSeconds }
        .distinctUntilChanged()
        .flatMapLatest { container.clock.ticks(everySecond = it) }
        .stateIn(viewModelScope, whileVisible, ZonedDateTime.now())

    val battery: StateFlow<BatteryState?> = container.battery.observe()
        .stateIn(viewModelScope, whileVisible, container.battery.current())

    val network: StateFlow<NetworkState> = container.connectivity.observe()
        .stateIn(viewModelScope, whileVisible, container.connectivity.current())

    val wifi: StateFlow<RadioStatus> = container.radios.wifi()
        .stateIn(viewModelScope, whileVisible, container.radios.currentWifi())

    val bluetooth: StateFlow<RadioStatus> = container.radios.bluetooth()
        .stateIn(viewModelScope, whileVisible, container.radios.currentBluetooth())

    val dev: StateFlow<com.kalx.sentinel.data.device.DevStatus> = container.devStatus.observe()
        .stateIn(viewModelScope, whileVisible, container.devStatus.current())

    val nextAlarm: StateFlow<Long?> = container.nextAlarm.observe()
        .stateIn(viewModelScope, whileVisible, container.nextAlarm.current())

    /** Priority apps in the user's order; uninstalled ones are skipped. */
    val priorityApps: StateFlow<List<AppEntry>> = combine(
        container.apps.apps,
        settings.map { it.priorityApps }.distinctUntilChanged(),
    ) { apps, keys ->
        val byKey = apps.orEmpty().associateBy { it.key }
        keys.mapNotNull { AppKey.parse(it)?.let(byKey::get) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val appsLoaded: Boolean get() = container.apps.apps.value != null

    // ---- priority apps

    fun removePriority(entry: AppEntry) {
        viewModelScope.launch { settingsRepo.togglePriority(entry.key.flatten()) }
    }

    fun reorderPriority(order: List<AppEntry>) {
        viewModelScope.launch { settingsRepo.setPriorityOrder(order.map { it.key.flatten() }) }
    }

    // ---- daily focus

    val focusField = TextFieldState()
    var editingFocus by mutableStateOf(false)
        private set

    fun todaysFocus(s: LauncherSettings): String? =
        s.focusText.takeIf { it.isNotBlank() && s.focusDate == LocalDate.now().toString() }

    fun beginFocusEdit() {
        focusField.setTextAndPlaceCursorAtEnd(todaysFocus(settings.value).orEmpty())
        editingFocus = true
    }

    fun commitFocus() {
        val text = focusField.text.toString()
        editingFocus = false
        viewModelScope.launch { settingsRepo.setFocus(text, LocalDate.now().toString()) }
    }

    // ---- focus timer: persisted as timestamps, kept alive by FocusTimerService while running

    fun startTimer() = container.timer.start()
    fun pauseTimer() = container.timer.pause()
    fun resumeTimer() = container.timer.resume()
    fun resetTimer() = container.timer.reset()
    fun setTimerMinutes(minutes: Int) = container.timer.setMinutes(minutes)

    // ---- tasks (shared with the Planner page)

    val tasks: StateFlow<List<PlannerTask>> = settingsRepo.tasks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun completeTask(id: Long) {
        viewModelScope.launch { settingsRepo.updateTasks { list -> list.map { if (it.id == id) it.copy(done = true) else it } } }
    }
}
