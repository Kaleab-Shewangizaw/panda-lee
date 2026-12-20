package com.kalx.sentinel.ui.palette

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.domain.AppSearch
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.ThemeOption
import com.kalx.sentinel.domain.tools.Command
import com.kalx.sentinel.domain.tools.CommandParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface PaletteItem {
    data class App(val entry: AppEntry) : PaletteItem
    data class Cmd(val command: Command) : PaletteItem
}

/** Command palette: one prompt that launches apps, runs commands and does math. */
class PaletteViewModel(private val container: AppContainer) : ViewModel() {

    val query = TextFieldState()
    var selected by mutableIntStateOf(0)

    private val starters = listOf("task", "timer", "screentime", "calc", "notes", "help")
        .mapNotNull { k -> CommandParser.specs.firstOrNull { it.keyword == k } }
        .map { PaletteItem.Cmd(Command.Suggest(it)) }

    val results: StateFlow<List<PaletteItem>> = combine(
        snapshotFlow { query.text.toString() },
        container.apps.apps,
    ) { q, apps -> build(q, apps.orEmpty()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), starters)

    private fun build(raw: String, apps: List<AppEntry>): List<PaletteItem> {
        val q = raw.trim()
        if (q.isEmpty()) return starters
        val commands = CommandParser.parse(q)
        if (commands.any { it is Command.Help }) {
            return CommandParser.specs.map { PaletteItem.Cmd(Command.Suggest(it)) }
        }
        val cmdItems = commands.map { PaletteItem.Cmd(it) }
        val appItems = if (q.startsWith("=")) emptyList() else AppSearch.filter(apps, q).take(6).map { PaletteItem.App(it) }
        val keyword = q.substringBefore(' ').lowercase()
        // A recognised keyword or a math expression wins; otherwise apps come first.
        val commandFirst = commands.firstOrNull()?.let { it !is Command.Suggest } == true ||
            CommandParser.specs.any { it.keyword == keyword }
        return if (commandFirst) cmdItems + appItems else appItems + cmdItems
    }

    fun reset(seed: String) {
        query.setTextAndPlaceCursorAtEnd(seed)
        selected = 0
    }

    fun fill(text: String) {
        query.setTextAndPlaceCursorAtEnd(text)
        selected = 0
    }

    fun move(delta: Int) {
        val size = results.value.size
        if (size == 0) return
        selected = (selected + delta).mod(size)
    }

    // ---- actions that only touch persisted state

    fun startTimer(minutes: Int) = container.timer.startWith(minutes)

    fun addTask(title: String) = viewModelScope.launch {
        container.settings.updateTasks { it + com.kalx.sentinel.domain.planner.PlannerTask(
            id = System.currentTimeMillis(), title = com.kalx.sentinel.domain.planner.TaskCodec.clean(title), date = LocalDate.now(),
        ) }
    }

    fun setFocus(text: String) = viewModelScope.launch {
        container.settings.setFocus(text, LocalDate.now().toString())
    }

    fun addNote(text: String) = viewModelScope.launch { container.settings.appendNote(text) }

    fun setTheme(theme: ThemeOption) = viewModelScope.launch { container.settings.setTheme(theme) }
}
