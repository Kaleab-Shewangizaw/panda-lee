package com.kalx.sentinel.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.planner.Planner
import com.kalx.sentinel.domain.planner.PlannerTask
import com.kalx.sentinel.domain.planner.TaskCodec
import com.kalx.sentinel.domain.planner.TaskPriority
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.ChoiceDialog
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.components.DropChip
import com.kalx.sentinel.ui.components.EmptyState
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PageHeader
import com.kalx.sentinel.ui.components.Panel
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.ProgressLine
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionHeader
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class PlannerViewModel(private val container: AppContainer) : ViewModel() {
    val tasks: StateFlow<List<PlannerTask>> = container.settings.tasks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val title = TextFieldState()
    var day by mutableStateOf(LocalDate.now())
    var time by mutableStateOf<LocalTime?>(null)
    var priority by mutableStateOf(TaskPriority.MEDIUM)

    fun add() {
        val text = TaskCodec.clean(title.text.toString())
        if (text.isEmpty()) return
        val task = PlannerTask(id = System.currentTimeMillis(), title = text, date = day, time = time, priority = priority)
        title.clearText()
        time = null
        viewModelScope.launch { container.settings.updateTasks { it + task } }
    }

    fun toggle(id: Long) = update { list -> list.map { if (it.id == id) it.copy(done = !it.done) else it } }
    fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }
    fun moveToToday(id: Long) = update { list -> list.map { if (it.id == id) it.copy(date = LocalDate.now()) else it } }

    private fun update(transform: (List<PlannerTask>) -> List<PlannerTask>) {
        viewModelScope.launch { container.settings.updateTasks(transform) }
    }
}

/** Page 5: today's tasks, a simple schedule of timed tasks, and what's coming up. Stored on the device. */
@Composable
fun PlannerPage() {
    val vm = containerViewModel { PlannerViewModel(it) }
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val todays = Planner.forDay(tasks, today)
    val overdue = Planner.overdue(tasks, today)
    val upcoming = Planner.upcoming(tasks, today)
    val locale = LocalConfiguration.current.locales[0]
    val dateFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM", locale) }
    val done = todays.count { it.done }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            "Planner",
            today.format(dateFmt) + if (todays.isEmpty()) "" else " · $done of ${todays.size} done",
        )
        Spacer(Modifier.height(Space.md))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val list: @Composable (Modifier) -> Unit = { m -> TodayPanel(vm, todays, overdue, done, m) }
            val side: @Composable (Modifier) -> Unit = { m -> SidePanel(vm, todays, upcoming, dateFmt, m) }
            if (maxWidth >= 560.dp) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                    list(Modifier.weight(1.3f).fillMaxHeight())
                    side(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    list(Modifier.fillMaxWidth().height(460.dp))
                    side(Modifier.fillMaxWidth().height(360.dp))
                }
            }
        }
    }
}

@Composable
private fun TodayPanel(vm: PlannerViewModel, todays: List<PlannerTask>, overdue: List<PlannerTask>, done: Int, modifier: Modifier) {
    val c = SentinelTheme.colors
    Panel(modifier, padding = PaddingValues(start = Space.md, end = Space.md, top = Space.md)) {
        Column(Modifier.fillMaxSize()) {
            AddTaskBar(vm)
            Spacer(Modifier.height(Space.md))
            if (todays.isNotEmpty()) {
                ProgressLine(done.toFloat() / todays.size, height = 3.dp, color = if (done == todays.size) c.positive else c.accent)
                Spacer(Modifier.height(Space.sm))
            }
            if (todays.isEmpty() && overdue.isEmpty()) {
                EmptyState("Nothing planned for today", "Add a task above. Tasks with a time appear in the schedule.", Modifier.fillMaxSize())
            } else {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = Space.md)) {
                    if (overdue.isNotEmpty()) {
                        item(key = "overdue-h") { SectionHeader("Overdue", Modifier.padding(top = Space.xs)) {} }
                        items(overdue, key = { "o${it.id}" }) { t -> TaskRow(t, vm, overdue = true) }
                        item(key = "today-h") { SectionHeader("Today", Modifier.padding(top = Space.sm)) {} }
                    }
                    items(todays, key = { "t${it.id}" }) { t -> TaskRow(t, vm) }
                }
            }
        }
    }
}

@Composable
private fun AddTaskBar(vm: PlannerViewModel) {
    val c = SentinelTheme.colors
    var choosing by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now()
    val locale = LocalConfiguration.current.locales[0]
    fun dayLabel(d: LocalDate) = when (d) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> d.format(DateTimeFormatter.ofPattern("EEE d", locale))
    }
    val timeFmt = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                state = vm.title,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = SentinelTheme.type.body.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                onKeyboardAction = { vm.add() },
                modifier = Modifier.weight(1f),
                decorator = { inner ->
                    Box(
                        Modifier.fillMaxWidth().height(40.dp).clip(ControlShape).background(c.background).border(1.dp, c.border, ControlShape)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (vm.title.text.isEmpty()) SText("Add a task", style = SentinelTheme.type.body, color = c.textMuted, maxLines = 1)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(Space.sm))
            PillButton("Add", vm::add, icon = Icons.Plus, style = ButtonStyle.ACCENT, enabled = vm.title.text.isNotBlank())
        }
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            DropChip(dayLabel(vm.day), { choosing = "day" }, icon = Icons.Calendar, contentDescription = "Choose day")
            DropChip(vm.time?.format(timeFmt) ?: "Any time", { choosing = "time" }, icon = Icons.Clock, contentDescription = "Choose time")
            DropChip(vm.priority.label, { choosing = "priority" }, contentDescription = "Choose priority")
        }
    }

    when (choosing) {
        "day" -> ChoiceDialog(
            "Day", (0L..6L).map { today.plusDays(it) }, vm.day, ::dayLabel,
            onSelect = { vm.day = it; choosing = null }, onDismiss = { choosing = null },
        )
        "time" -> ChoiceDialog(
            "Time", listOf<LocalTime?>(null) + (12 until 48).map { LocalTime.of(it / 2, (it % 2) * 30) }, vm.time,
            { it?.format(timeFmt) ?: "Any time" },
            onSelect = { vm.time = it; choosing = null }, onDismiss = { choosing = null },
        )
        "priority" -> ChoiceDialog(
            "Priority", TaskPriority.entries, vm.priority, { it.label },
            onSelect = { vm.priority = it; choosing = null }, onDismiss = { choosing = null },
        )
    }
}

@Composable
private fun TaskRow(task: PlannerTask, vm: PlannerViewModel, overdue: Boolean = false) {
    val c = SentinelTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val timeFmt = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .clip(ControlShape)
                .toggleable(task.done, role = Role.Checkbox, onValueChange = { vm.toggle(task.id) })
                .semantics { stateDescription = if (task.done) "Done" else "Not done" }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(20.dp).clip(CircleShape)
                    .background(if (task.done) c.positive else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.5.dp, if (task.done) c.positive else c.borderStrong, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (task.done) Icon(Icons.Check, null, c.background, size = 13.dp) }
            Spacer(Modifier.width(Space.md))
            Column(Modifier.weight(1f)) {
                SText(
                    task.title,
                    style = SentinelTheme.type.body.copy(textDecoration = if (task.done) TextDecoration.LineThrough else null),
                    color = if (task.done) c.textMuted else c.textPrimary, maxLines = 2,
                )
                val meta = listOfNotNull(
                    if (overdue) task.date.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)) else null,
                    task.time?.format(timeFmt),
                ).joinToString(" · ")
                if (meta.isNotEmpty()) SText(meta, style = SentinelTheme.type.caption, color = if (overdue) c.critical else c.textSecondary, maxLines = 1)
            }
            Spacer(Modifier.width(Space.sm))
            PriorityTag(task.priority)
        }
        if (overdue) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Move to today") { vm.moveToToday(task.id) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Calendar, "Move to today", c.textSecondary, size = 16.dp) }
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Delete task") { vm.delete(task.id) }
                .semantics { contentDescription = "Delete ${task.title}" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Trash, null, c.textMuted, size = 16.dp) }
    }
}

@Composable
private fun PriorityTag(priority: TaskPriority) {
    val c = SentinelTheme.colors
    val color = when (priority) {
        TaskPriority.HIGH -> c.critical
        TaskPriority.MEDIUM -> c.warning
        TaskPriority.LOW -> c.textMuted
    }
    SText(
        priority.label, style = SentinelTheme.type.caption, color = color, maxLines = 1,
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), ControlShape).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun SidePanel(vm: PlannerViewModel, todays: List<PlannerTask>, upcoming: List<PlannerTask>, dateFmt: DateTimeFormatter, modifier: Modifier) {
    val c = SentinelTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val timeFmt = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    val timed = todays.filter { it.time != null }
    val now = LocalTime.now()
    Panel(modifier, padding = PaddingValues(start = Space.md, end = Space.md, top = Space.md)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.md)) {
            item(key = "sched-h") { SectionLabel("Schedule") }
            if (timed.isEmpty()) {
                item(key = "sched-empty") {
                    SText("No timed tasks today.", style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(vertical = Space.sm))
                }
            } else {
                val nowIndex = timed.indexOfFirst { it.time!! > now }.let { if (it < 0) timed.size else it }
                timed.forEachIndexed { i, t ->
                    if (i == nowIndex) item(key = "now") { NowMarker(now.format(timeFmt)) }
                    item(key = "s${t.id}") {
                        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                            SText(t.time!!.format(timeFmt), style = SentinelTheme.type.caption.copy(fontFamily = SentinelTheme.type.number.fontFamily),
                                color = if (t.done) c.textMuted else c.textSecondary, modifier = Modifier.width(64.dp), maxLines = 1)
                            Box(Modifier.width(2.dp).height(20.dp).background(if (t.done) c.border else c.accent))
                            Spacer(Modifier.width(Space.sm))
                            SText(t.title, style = SentinelTheme.type.body, color = if (t.done) c.textMuted else c.textPrimary, maxLines = 1)
                        }
                    }
                }
                if (nowIndex == timed.size) item(key = "now") { NowMarker(now.format(timeFmt)) }
            }
            item(key = "up-h") { SectionLabel("Upcoming", Modifier.padding(top = Space.lg)) }
            if (upcoming.isEmpty()) {
                item(key = "up-empty") {
                    SText("Nothing planned for the coming days.", style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(vertical = Space.sm))
                }
            } else {
                upcoming.groupBy { it.date }.forEach { (date, list) ->
                    item(key = "d$date") {
                        SText(
                            if (date == LocalDate.now().plusDays(1)) "Tomorrow" else date.format(dateFmt),
                            style = SentinelTheme.type.caption, color = c.textSecondary, modifier = Modifier.padding(top = Space.sm, bottom = 2.dp),
                        )
                    }
                    items(list, key = { "u${it.id}" }) { t ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                            SText(t.title, style = SentinelTheme.type.body, color = c.textPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                            t.time?.let { SText(it.format(timeFmt), style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowMarker(text: String) {
    val c = SentinelTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SText("Now", style = SentinelTheme.type.caption, color = c.accent, maxLines = 1,
            modifier = Modifier.width(64.dp).semantics { contentDescription = "Now, $text" })
        Box(Modifier.weight(1f).height(1.dp).background(c.accent))
    }
}
