package com.kalx.sentinel.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.data.device.DeviceInfo
import com.kalx.sentinel.data.device.SystemSnapshot
import com.kalx.sentinel.data.settings.SettingsRepository
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.domain.model.BackdropOption
import com.kalx.sentinel.domain.model.ClockFormat
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.model.TextScale
import com.kalx.sentinel.domain.model.ThemeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class)
class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo: SettingsRepository = container.settings
    val settings: StateFlow<LauncherSettings> = repo.settings

    /** Name field; saved automatically shortly after typing stops. */
    val nameField = TextFieldState()

    val device: DeviceInfo = container.systemInfo.deviceInfo
    private val _snapshot = MutableStateFlow<SystemSnapshot?>(null)
    val snapshot: StateFlow<SystemSnapshot?> = _snapshot.asStateFlow()

    init {
        viewModelScope.launch {
            nameField.setTextAndPlaceCursorAtEnd(repo.current().userName)
            snapshotFlow { nameField.text.toString() }.drop(1).debounce(400).collect { repo.setUserName(it) }
        }
    }

    /** Device snapshot taken when Settings opens (no polling). */
    fun refreshDevice() {
        viewModelScope.launch { _snapshot.value = withContext(Dispatchers.IO) { container.systemInfo.snapshot() } }
    }

    private fun update(block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { repo.block() }
    }

    fun setTheme(v: ThemeOption) = update { setTheme(v) }
    fun setBackdrop(v: BackdropOption) = update { setBackdrop(v) }
    fun setClockFormat(v: ClockFormat) = update { setClockFormat(v) }
    fun setShowSeconds(v: Boolean) = update { setShowSeconds(v) }
    fun setHideStatusBar(v: Boolean) = update { setHideStatusBar(v) }
    fun setVoiceReplies(v: Boolean) = update { setVoiceReplies(v) }
    fun setReduceMotion(v: Boolean) = update { setReduceMotion(v) }
    fun setHighContrast(v: Boolean) = update { setHighContrast(v) }
    fun setTextScale(v: TextScale) = update { setTextScale(v) }
}
