package com.kalx.sentinel.ui.home

import android.content.Intent
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.ClockFormatter
import com.kalx.sentinel.domain.Format
import com.kalx.sentinel.domain.TimerStatus
import com.kalx.sentinel.domain.model.ChargeStatus
import com.kalx.sentinel.domain.model.ClockFormat
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.model.Transport
import com.kalx.sentinel.domain.planner.Planner
import com.kalx.sentinel.domain.planner.PlannerTask
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.applications.rememberAppActions
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.ChoiceDialog
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.components.Divider
import com.kalx.sentinel.ui.components.DropChip
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.Panel
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.ProgressLine
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.components.StatusDot
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.NotificationReason
import com.kalx.sentinel.ui.navigation.WorkspacePage
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/**
 * Page 1. Left: time, today's objective and next task, day progress.
 * Right: priority apps, focus timer, device essentials.
 */
@Composable
fun HomePage(navigator: LauncherViewModel, systemActions: SystemActions) {
    val vm = containerViewModel { HomeViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val timeState = vm.time.collectAsStateWithLifecycle()
    val apps by vm.priorityApps.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val actions = rememberAppActions()

    val priority: @Composable (Modifier) -> Unit = { m ->
        PriorityAppsPanel(
            apps = apps,
            loaded = vm.appsLoaded,
            editMode = navigator.editMode,
            onLaunch = actions::launch,
            onEditModeChange = navigator::changeEditMode,
            onRemove = vm::removePriority,
            onReorder = vm::reorderPriority,
            onAdd = { navigator.goTo(WorkspacePage.APPS) },
            modifier = m,
        )
    }
    val bottom: @Composable (Modifier) -> Unit = { m ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            TimerCard(vm, settings, navigator, systemActions, Modifier.weight(1.25f).fillMaxHeight())
            DeviceCard(vm, systemActions, Modifier.weight(1f).fillMaxHeight())
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 560.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Overview(vm, timeState, settings, tasks, navigator, systemActions)
                }
                Column(Modifier.weight(1.05f).fillMaxHeight()) {
                    priority(Modifier.weight(1f).fillMaxWidth())
                    Spacer(Modifier.height(Space.md))
                    bottom(Modifier.fillMaxWidth().height(156.dp))
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                Column { Overview(vm, timeState, settings, tasks, navigator, systemActions, fill = false) }
                priority(Modifier.fillMaxWidth().height(280.dp))
                bottom(Modifier.fillMaxWidth().height(160.dp))
            }
        }
    }
}

@Composable
private fun ColumnScope.Overview(
    vm: HomeViewModel,
    timeState: State<ZonedDateTime>,
    settings: LauncherSettings,
    tasks: List<PlannerTask>,
    navigator: LauncherViewModel,
    systemActions: SystemActions,
    fill: Boolean = true,
) {
    val c = SentinelTheme.colors
    // Most of the page changes once a minute; only the clock reads the per-second state.
    val minute by remember { derivedStateOf { timeState.value.withSecond(0).withNano(0) } }
    val today = minute.toLocalDate()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val name = settings.userName.takeIf { it.isNotBlank() }
            SText(
                ClockFormatter.greeting(minute.hour) + (name?.let { ", $it" } ?: ""),
                style = SentinelTheme.type.title, color = c.textPrimary, maxLines = 1,
                modifier = Modifier.semantics { heading() },
            )
            DateLine(vm, minute, systemActions)
        }
        if (!navigator.isDefaultHome) PillButton("Set as home", systemActions::requestDefaultHome, style = ButtonStyle.ACCENT)
    }
    Clock(timeState, settings)
    if (fill) Spacer(Modifier.weight(1f)) else Spacer(Modifier.height(Space.md))

    Panel(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = Space.md, vertical = Space.sm)) {
        Column {
            val objective = vm.todaysFocus(settings)
            TodayRow(
                label = "Objective",
                value = objective ?: "Set today's objective",
                muted = objective == null,
                icon = Icons.Edit,
                onClickLabel = "Edit today's objective",
                onClick = vm::beginFocusEdit,
            )
            Divider()
            val next = Planner.next(tasks, today)
            TodayRow(
                label = "Next task",
                value = next?.title ?: if (Planner.forDay(tasks, today).isEmpty()) "No tasks today" else "All done for today",
                detail = next?.let { t -> listOfNotNull(t.time?.toString(), if (t.date.isBefore(today)) "overdue" else null).joinToString(" · ").ifEmpty { null } },
                muted = next == null,
                icon = Icons.ArrowRight,
                onClickLabel = "Open planner",
                onClick = { navigator.goTo(WorkspacePage.PLANNER) },
                trailing = next?.let { t ->
                    {
                        GlassIconButton(Icons.Check, "Mark \"${t.title}\" done", { vm.completeTask(t.id) }, size = 32.dp, tint = c.textSecondary)
                    }
                },
            )
        }
    }
    Spacer(Modifier.height(Space.md))
    DayProgress(minute, tasks, today)
}

@Composable
private fun TodayRow(
    label: String,
    value: String,
    muted: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClickLabel: String,
    onClick: () -> Unit,
    detail: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = SentinelTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(ControlShape)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SText(label, style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1, modifier = Modifier.width(76.dp))
        Column(Modifier.weight(1f)) {
            SText(value, style = SentinelTheme.type.body, color = if (muted) c.textMuted else c.textPrimary, maxLines = 1)
            if (detail != null) SText(detail, style = SentinelTheme.type.caption, color = c.textSecondary, maxLines = 1)
        }
        if (trailing != null) trailing() else Icon(icon, null, c.textMuted, size = 14.dp)
    }
}

@Composable
private fun DayProgress(minute: ZonedDateTime, tasks: List<PlannerTask>, today: LocalDate) {
    val c = SentinelTheme.colors
    val progress = ClockFormatter.dayProgress(minute)
    val todays = Planner.forDay(tasks, today)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SText("Day", style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.width(32.dp))
        ProgressLine(progress, Modifier.weight(1f), height = 3.dp)
        Spacer(Modifier.width(Space.sm))
        SText("${(progress * 100).roundToInt()}%", style = SentinelTheme.type.caption, color = c.textSecondary, modifier = Modifier.width(36.dp))
        if (todays.isNotEmpty()) {
            Spacer(Modifier.width(Space.md))
            SText("Tasks ${todays.count { it.done }}/${todays.size}", style = SentinelTheme.type.caption, color = c.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun Clock(timeState: State<ZonedDateTime>, settings: LauncherSettings) {
    val c = SentinelTheme.colors
    val context = LocalContext.current
    val time = timeState.value
    val use24 = when (settings.clockFormat) {
        ClockFormat.H24 -> true
        ClockFormat.H12 -> false
        ClockFormat.SYSTEM -> remember(time.hour) { DateFormat.is24HourFormat(context) }
    }
    val text = ClockFormatter.clock(time, use24, settings.showSeconds)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Sized to the column; divided by fontScale so large system text can't push it out.
        val fontScale = LocalDensity.current.fontScale
        val size = ((maxWidth.value / 3.6f).coerceIn(48f, 92f) / fontScale).sp
        Row(verticalAlignment = Alignment.Bottom) {
            SText(
                text.hoursMinutes,
                style = SentinelTheme.type.clock.copy(fontSize = size, lineHeight = size * 1.05f),
                color = c.textPrimary,
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Time ${text.hoursMinutes} ${text.meridiem.orEmpty()}" },
            )
            Column(Modifier.padding(start = Space.sm, bottom = Space.md)) {
                text.meridiem?.let { SText(it, style = SentinelTheme.type.title, color = c.textSecondary, maxLines = 1) }
                text.seconds?.let { SText(it, style = SentinelTheme.type.number, color = c.textMuted) }
            }
        }
    }
}

/** Date plus the next alarm, in one quiet line. */
@Composable
private fun DateLine(vm: HomeViewModel, minute: ZonedDateTime, systemActions: SystemActions) {
    val c = SentinelTheme.colors
    val context = LocalContext.current
    val alarm by vm.nextAlarm.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically) {
        SText(ClockFormatter.fullDate(minute), style = SentinelTheme.type.caption, color = c.textSecondary, maxLines = 1)
        alarm?.let { millis ->
            val at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            val text = ClockFormatter.shortTime(at, DateFormat.is24HourFormat(context))
            Spacer(Modifier.width(Space.sm))
            Row(
                Modifier
                    .clip(ControlShape)
                    .clickable(role = Role.Button, onClickLabel = "Open alarms") { systemActions.open(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "Next alarm $text" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Alarm, null, c.textMuted, size = 12.dp)
                Spacer(Modifier.width(4.dp))
                SText(text, style = SentinelTheme.type.caption, color = c.textSecondary, maxLines = 1)
            }
        }
    }
}

// ------------------------------------------------------------------ focus timer

@Composable
private fun TimerCard(
    vm: HomeViewModel,
    settings: LauncherSettings,
    navigator: LauncherViewModel,
    systemActions: SystemActions,
    modifier: Modifier = Modifier,
) {
    val c = SentinelTheme.colors
    val timer = settings.timer
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var choosing by remember { mutableStateOf(false) }
    val status = timer.status(now)

    // Ticks once a second only while running and visible (the frame clock pauses in the background).
    LaunchedEffect(timer) {
        now = System.currentTimeMillis()
        while (timer.status(now) == TimerStatus.RUNNING) {
            delay(1_000 - now % 1_000)
            withFrameMillis { }
            now = System.currentTimeMillis()
        }
    }

    Panel(modifier, padding = PaddingValues(Space.md)) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Focus", Modifier.weight(1f))
                if (status == TimerStatus.IDLE) {
                    DropChip("${timer.minutes} min", { choosing = true }, contentDescription = "Change session length")
                } else if (!navigator.permissions.notifications) {
                    SText(
                        "Alerts off", style = SentinelTheme.type.caption, color = c.warning, maxLines = 1,
                        modifier = Modifier.clip(ControlShape)
                            .clickable(role = Role.Button, onClickLabel = "Turn on notifications", onClick = systemActions::requestNotifications)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                val remaining = Format.timer(timer.remaining(now))
                SText(
                    remaining, style = SentinelTheme.type.number.copy(fontSize = 26.sp, lineHeight = 30.sp), color = c.textPrimary, maxLines = 1,
                    modifier = Modifier.semantics { contentDescription = "$remaining remaining" },
                )
                Spacer(Modifier.width(Space.sm))
                SText(
                    when (status) {
                        TimerStatus.IDLE -> "ready"
                        TimerStatus.RUNNING -> "ends " + ClockFormatter.shortTime(
                            Instant.ofEpochMilli(timer.endAtMs).atZone(ZoneId.systemDefault()), DateFormat.is24HourFormat(LocalContext.current),
                        )
                        TimerStatus.PAUSED -> "paused"
                        TimerStatus.FINISHED -> "complete"
                    },
                    style = SentinelTheme.type.caption, color = if (status == TimerStatus.FINISHED) c.positive else c.textMuted, maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            ProgressLine(timer.progress(now), height = 3.dp, color = if (status == TimerStatus.FINISHED) c.positive else c.accent)
            Spacer(Modifier.height(Space.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                val start = {
                    vm.startTimer()
                    navigator.askNotifications(NotificationReason.TIMER)
                }
                when (status) {
                    TimerStatus.IDLE -> PillButton("Start", start, Modifier.weight(1f), icon = Icons.Play, style = ButtonStyle.ACCENT)
                    TimerStatus.RUNNING -> {
                        PillButton("Pause", vm::pauseTimer, Modifier.weight(1f), icon = Icons.Pause)
                        PillButton("Reset", vm::resetTimer, Modifier.weight(1f), style = ButtonStyle.QUIET)
                    }
                    TimerStatus.PAUSED -> {
                        PillButton("Resume", vm::resumeTimer, Modifier.weight(1f), icon = Icons.Play, style = ButtonStyle.ACCENT)
                        PillButton("Reset", vm::resetTimer, Modifier.weight(1f), style = ButtonStyle.QUIET)
                    }
                    TimerStatus.FINISHED -> {
                        PillButton("Again", start, Modifier.weight(1f), icon = Icons.Reset, style = ButtonStyle.ACCENT)
                        PillButton("Done", vm::resetTimer, Modifier.weight(1f), style = ButtonStyle.QUIET)
                    }
                }
            }
        }
    }

    if (choosing) {
        ChoiceDialog(
            title = "Session length",
            options = LauncherSettings.FocusDurations,
            selected = timer.minutes,
            label = { "$it min" },
            onSelect = { vm.setTimerMinutes(it); choosing = false },
            onDismiss = { choosing = false },
            message = "SENTINEL shows the countdown in a notification and tells you when the session ends.",
        )
    }
}

// ------------------------------------------------------------------ device

@Composable
private fun DeviceCard(vm: HomeViewModel, systemActions: SystemActions, modifier: Modifier = Modifier) {
    val c = SentinelTheme.colors
    val battery by vm.battery.collectAsStateWithLifecycle()
    val network by vm.network.collectAsStateWithLifecycle()
    Panel(modifier, padding = PaddingValues(Space.md)) {
        Column(Modifier.fillMaxSize()) {
            SectionLabel("Device")
            Spacer(Modifier.weight(1f))
            val b = battery
            DeviceLine(
                Icons.Battery,
                if (b == null || b.levelPercent < 0) "Battery unknown" else "${b.levelPercent}%" + when (b.status) {
                    ChargeStatus.CHARGING -> " · charging"
                    ChargeStatus.FULL -> " · full"
                    else -> ""
                },
                when {
                    b == null || b.levelPercent < 0 -> c.textMuted
                    b.status == ChargeStatus.CHARGING -> c.positive
                    b.levelPercent <= 15 -> c.critical
                    b.levelPercent <= 30 -> c.warning
                    else -> c.textMuted
                },
                "Open battery usage",
            ) { systemActions.open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }
            DeviceLine(
                when (network.transport) {
                    Transport.WIFI -> Icons.Wifi
                    Transport.CELLULAR -> Icons.Signal
                    else -> Icons.Globe
                },
                when {
                    network.validated -> when (network.transport) {
                        Transport.WIFI -> "Wi-Fi"
                        Transport.CELLULAR -> "Mobile data"
                        Transport.ETHERNET -> "Ethernet"
                        else -> "Online"
                    } + if (network.vpn) " · VPN" else ""
                    network.connected -> "No internet"
                    else -> "Offline"
                },
                if (network.validated) c.positive else if (network.connected) c.warning else c.critical,
                "Open internet settings",
            ) { systemActions.open(Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) }
        }
    }
}

@Composable
private fun DeviceLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    dot: androidx.compose.ui.graphics.Color,
    clickLabel: String,
    onClick: () -> Unit,
) {
    val c = SentinelTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).clip(ControlShape)
            .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, c.textSecondary, size = 16.dp)
        Spacer(Modifier.width(Space.sm))
        SText(text, style = SentinelTheme.type.caption, color = c.textPrimary, maxLines = 1, modifier = Modifier.weight(1f))
        StatusDot(dot)
    }
}
