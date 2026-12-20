package com.kalx.sentinel.ui.screentime

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.ClockFormatter
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.usage.formatDuration
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.components.AppIcon
import com.kalx.sentinel.ui.components.Callout
import com.kalx.sentinel.ui.components.ChoiceDialog
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.components.DropChip
import com.kalx.sentinel.ui.components.EmptyState
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PageHeader
import com.kalx.sentinel.ui.components.Panel
import com.kalx.sentinel.ui.components.ProgressLine
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionHeader
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.NotificationReason
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

/**
 * Page 3: today's screen time from Android's usage history, the daily goal,
 * per-app limits, and an hourly chart. Every number is read from the device.
 */
@Composable
fun ScreenTimePage(navigator: LauncherViewModel, systemActions: SystemActions) {
    val vm = containerViewModel { UsageViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var limitFor by remember { mutableStateOf<AppUsage?>(null) }
    var choosingGoal by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            vm.refresh()
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader("Screen time", subtitle(ui)) {
            if (ui.hasAccess) GlassIconButton(Icons.Refresh, "Refresh", vm::refresh, size = 36.dp, tint = SentinelTheme.colors.textSecondary)
        }
        Spacer(Modifier.height(Space.md))
        when {
            !ui.loaded -> Unit
            !ui.hasAccess -> AccessExplainer(systemActions, Modifier.weight(1f).fillMaxWidth())
            else -> BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val summary: @Composable (Modifier) -> Unit = { m -> Summary(ui, { choosingGoal = true }, m) }
                val chart: @Composable (Modifier) -> Unit = { m -> HourlyChart(ui.day.hourly, m) }
                val list: @Composable (Modifier) -> Unit = { m -> AppList(ui, navigator, systemActions, { limitFor = it }, m) }
                if (maxWidth >= 560.dp) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                            summary(Modifier.fillMaxWidth())
                            chart(Modifier.fillMaxWidth().weight(1f))
                        }
                        list(Modifier.weight(1.15f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        summary(Modifier.fillMaxWidth())
                        chart(Modifier.fillMaxWidth().height(150.dp))
                        list(Modifier.fillMaxWidth().height(420.dp))
                    }
                }
            }
        }
    }

    limitFor?.let { app ->
        LimitDialog(
            appLabel = app.label,
            currentMinutes = app.limit?.limitMinutes ?: 0,
            usedMs = app.usedMs,
            hasAccess = ui.hasAccess,
            onSelect = { minutes ->
                vm.setLimit(app.packageName, minutes)
                limitFor = null
                if (minutes > 0) navigator.askNotifications(NotificationReason.LIMITS)
            },
            onDismiss = { limitFor = null },
            onGrantAccess = systemActions::openUsageAccess,
        )
    }
    if (choosingGoal) {
        ChoiceDialog(
            title = "Daily screen-time goal",
            options = listOf(0) + LauncherSettings.GoalChoices,
            selected = ui.goalMinutes,
            label = { if (it == 0) "No goal" else limitLabel(it) },
            onSelect = { minutes ->
                vm.setGoal(minutes)
                choosingGoal = false
                if (minutes > 0) navigator.askNotifications(NotificationReason.LIMITS)
            },
            onDismiss = { choosingGoal = false },
            message = "The most total screen time you want today. You'll get one notification when you reach it.",
        )
    }
}

@Composable
private fun subtitle(ui: UsageUi): String? {
    if (!ui.loaded || !ui.hasAccess || ui.updatedAt == 0L) return "Today"
    val context = LocalContext.current
    val at = Instant.ofEpochMilli(ui.updatedAt).atZone(ZoneId.systemDefault())
    return "Today · updated ${ClockFormatter.shortTime(at, DateFormat.is24HourFormat(context))}"
}

@Composable
private fun AccessExplainer(systemActions: SystemActions, modifier: Modifier) {
    val c = SentinelTheme.colors
    Box(modifier, contentAlignment = Alignment.TopStart) {
        Column(Modifier.widthIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Callout(
                Icons.Hourglass,
                "Allow Usage access to see your screen time",
                "Screen time, app limits and the Activity page read Android's own usage history. " +
                    "Android only shares it with apps you allow in Settings › Usage access. " +
                    "SENTINEL reads it on this phone and never sends it anywhere.",
                action = "Open Usage access",
                onAction = systemActions::openUsageAccess,
            )
            SText(
                "On the page that opens, turn on access for SENTINEL (choose it from the list first if one appears), then come back. " +
                    "You can turn it off again at any time.",
                style = SentinelTheme.type.caption, color = c.textMuted,
            )
        }
    }
}

@Composable
private fun Summary(ui: UsageUi, onGoal: () -> Unit, modifier: Modifier) {
    val c = SentinelTheme.colors
    val total = ui.day.totalMs
    val goal = ui.goalMs
    val fraction = if (goal > 0) total.toFloat() / goal else 0f
    val tone = when {
        goal <= 0 -> c.accent
        fraction >= 1f -> c.critical
        fraction >= 0.8f -> c.warning
        else -> c.accent
    }
    Panel(modifier, padding = PaddingValues(Space.md)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Total today", Modifier.weight(1f))
                DropChip(if (goal > 0) "Goal ${limitLabel(ui.goalMinutes)}" else "Set a goal", onGoal, icon = Icons.Hourglass, contentDescription = "Change daily goal")
            }
            Spacer(Modifier.height(Space.xs))
            Row(verticalAlignment = Alignment.Bottom) {
                SText(formatDuration(total), style = SentinelTheme.type.number.copy(fontSize = 30.sp, lineHeight = 34.sp), color = c.textPrimary)
                if (goal > 0) {
                    Spacer(Modifier.width(Space.sm))
                    SText("of ${limitLabel(ui.goalMinutes)}", style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            if (goal > 0) {
                Spacer(Modifier.height(Space.sm))
                ProgressLine(fraction, height = 4.dp, color = tone)
                Spacer(Modifier.height(6.dp))
                SText(
                    if (total >= goal) "Goal reached" + if (total - goal >= 60_000) " · ${formatDuration(total - goal)} over" else ""
                    else "${formatDuration(goal - total)} left before your goal",
                    style = SentinelTheme.type.caption, color = if (total >= goal) c.critical else c.textSecondary,
                )
            } else {
                Spacer(Modifier.height(4.dp))
                SText("Time in apps since midnight, not counting SENTINEL.", style = SentinelTheme.type.caption, color = c.textMuted)
            }
        }
    }
}

/** 24 bars: minutes of use in each hour today. The current hour is highlighted. */
@Composable
private fun HourlyChart(hourly: List<Long>, modifier: Modifier) {
    val c = SentinelTheme.colors
    val currentHour = remember { java.time.LocalTime.now().hour }
    val peak = hourly.withIndex().maxByOrNull { it.value }
    Panel(modifier, padding = PaddingValues(Space.md)) {
        Column(Modifier.fillMaxSize()) {
            SectionHeader("By hour") {
                if (peak != null && peak.value > 0) {
                    SText("Busiest ${String.format(java.util.Locale.ROOT, "%02d:00", peak.index)} · ${formatDuration(peak.value)}", style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
                }
            }
            Spacer(Modifier.height(Space.sm))
            val describe = hourly.withIndex().filter { it.value > 0 }.joinToString { "${it.index}:00 ${formatDuration(it.value)}" }
            Canvas(
                Modifier.weight(1f).fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = if (describe.isEmpty()) "No use recorded today" else "Use by hour: $describe" },
            ) {
                val slot = size.width / 24f
                val bar = slot * 0.62f
                val maxMs = 60 * 60_000f
                hourly.forEachIndexed { h, ms ->
                    val x = h * slot + (slot - bar) / 2f
                    // Track for every hour, filled bar for use.
                    drawRoundRect(c.border, Offset(x, 0f), Size(bar, size.height), CornerRadius(2.dp.toPx()))
                    if (ms > 0) {
                        val hgt = (ms / maxMs).coerceIn(0.03f, 1f) * size.height
                        drawRoundRect(
                            if (h == currentHour) c.accent else c.accent.copy(alpha = 0.55f),
                            Offset(x, size.height - hgt), Size(bar, hgt), CornerRadius(2.dp.toPx()),
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("00", "06", "12", "18").forEach {
                    SText(it, style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AppList(
    ui: UsageUi,
    navigator: LauncherViewModel,
    systemActions: SystemActions,
    onLimit: (AppUsage) -> Unit,
    modifier: Modifier,
) {
    val c = SentinelTheme.colors
    val exceeded = ui.exceeded.size
    Panel(modifier, padding = PaddingValues(start = Space.md, end = Space.md, top = Space.md)) {
        Column(Modifier.fillMaxSize()) {
            SectionHeader("Apps today") {
                if (exceeded > 0) SText("$exceeded over limit", style = SentinelTheme.type.caption, color = c.critical, maxLines = 1)
                else SText("Tap an app to set a limit", style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
            }
            Spacer(Modifier.height(Space.xs))
            if (ui.apps.isEmpty()) {
                EmptyState("No app use yet today", "Apps you open will appear here with their time.", Modifier.fillMaxSize())
            } else {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = Space.md)) {
                    items(ui.apps, key = { it.packageName }) { app -> AppRow(app, ui.apps.first().usedMs) { onLimit(app) } }
                    if (ui.unlistedMs >= 60_000) {
                        item(key = "unlisted") {
                            SText(
                                "Other system components: ${formatDuration(ui.unlistedMs)}",
                                style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(vertical = Space.sm),
                            )
                        }
                    }
                    item(key = "notes") { Notes(ui, navigator, systemActions) }
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppUsage, maxUsed: Long, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    val limit = app.limit
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(ControlShape)
            .clickable(role = Role.Button, onClickLabel = "Set daily limit for ${app.label}", onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app.entry != null) AppIcon(app.entry, 28.dp) else Box(Modifier.width(28.dp))
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SText(app.label, style = SentinelTheme.type.body, color = c.textPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                SText(formatDuration(app.usedMs), style = SentinelTheme.type.body.copy(fontFamily = SentinelTheme.type.number.fontFamily), color = c.textPrimary, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            if (limit != null) {
                ProgressLine(limit.fraction, height = 3.dp, color = if (limit.exceeded) c.critical else if (limit.fraction >= 0.8f) c.warning else c.accent)
                Spacer(Modifier.height(3.dp))
                SText(
                    if (limit.exceeded) "Limit of ${limitLabel(limit.limitMinutes)} reached"
                    else "${formatDuration(limit.remainingMs)} left of ${limitLabel(limit.limitMinutes)}",
                    style = SentinelTheme.type.caption, color = if (limit.exceeded) c.critical else c.textSecondary, maxLines = 1,
                )
            } else {
                ProgressLine(if (maxUsed > 0) app.usedMs.toFloat() / maxUsed else 0f, height = 3.dp, color = c.textMuted)
            }
        }
    }
}

@Composable
private fun Notes(ui: UsageUi, navigator: LauncherViewModel, systemActions: SystemActions) {
    val c = SentinelTheme.colors
    val anyRule = ui.limits.isNotEmpty() || ui.goalMinutes > 0
    Column(Modifier.padding(top = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        if (anyRule && !navigator.permissions.notifications) {
            Callout(
                Icons.Bell, "Notifications are off",
                "Limit and goal alerts can't appear until notifications are allowed for SENTINEL.",
                action = "Turn on", onAction = systemActions::requestNotifications, tone = c.warning,
            )
        }
        if (anyRule && !navigator.permissions.exactAlarms) {
            Callout(
                Icons.Alarm, "Limit alerts may be late",
                "Without “Alarms & reminders” access, Android can delay SENTINEL's checks, sometimes by 10 minutes or more.",
                action = "Allow precise alerts", onAction = systemActions::requestExactAlarms,
            )
        }
        SText(
            "Limits notify you; they don't block apps. A home screen can't stop other apps. That would need Accessibility or device-owner control, which SENTINEL doesn't use.",
            style = SentinelTheme.type.caption, color = c.textMuted,
        )
    }
}
