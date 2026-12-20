package com.kalx.sentinel.ui.activity

import android.text.format.DateFormat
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.data.device.SystemSnapshot
import com.kalx.sentinel.data.timer.FocusTimerService
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.ClockFormatter
import com.kalx.sentinel.domain.Format
import com.kalx.sentinel.domain.TimerStatus
import com.kalx.sentinel.domain.model.BatteryState
import com.kalx.sentinel.domain.model.ChargeStatus
import com.kalx.sentinel.domain.model.NetworkState
import com.kalx.sentinel.domain.model.PowerSource
import com.kalx.sentinel.domain.model.Transport
import com.kalx.sentinel.domain.usage.AppSession
import com.kalx.sentinel.domain.usage.formatDuration
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.components.AppIcon
import com.kalx.sentinel.ui.components.Callout
import com.kalx.sentinel.ui.components.Divider
import com.kalx.sentinel.ui.components.EmptyState
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.InfoLine
import com.kalx.sentinel.ui.components.PageHeader
import com.kalx.sentinel.ui.components.Panel
import com.kalx.sentinel.ui.components.ProgressLine
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionHeader
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.components.StatusDot
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.screentime.AppUsage
import com.kalx.sentinel.ui.screentime.UsageUi
import com.kalx.sentinel.ui.screentime.UsageViewModel
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

class ActivityViewModel(private val container: AppContainer) : ViewModel() {
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)

    val battery: StateFlow<BatteryState?> = container.battery.observe()
        .stateIn(viewModelScope, whileVisible, container.battery.current())
    val network: StateFlow<NetworkState> = container.connectivity.observe()
        .stateIn(viewModelScope, whileVisible, container.connectivity.current())
    val settings = container.settings.settings
    val nextCheck = container.usageAlerts.nextCheckAt
    val timerService = FocusTimerService.running

    private val _snapshot = MutableStateFlow<SystemSnapshot?>(null)
    val snapshot: StateFlow<SystemSnapshot?> = _snapshot.asStateFlow()

    fun refresh() {
        viewModelScope.launch { _snapshot.value = withContext(Dispatchers.IO) { container.systemInfo.snapshot() } }
    }
}

/** How sure we are about what an app is doing right now. */
private enum class AppState(val label: String) {
    FOREGROUND("Foreground"),
    RECENT("Recently active"),
    SERVICE("Foreground service"),
    EARLIER("Used earlier"),
}

@Immutable
private data class SessionRow(val session: AppSession, val app: AppUsage?, val label: String, val state: AppState)

/**
 * Page 4: what's been happening on the device: the last apps used, apps that
 * Android reports as running a foreground service, and device and SENTINEL
 * status. Android doesn't let apps list other apps' processes, so there's no
 * process list here, only what the system's usage history really says.
 */
@Composable
fun ActivityPage(navigator: LauncherViewModel, systemActions: SystemActions) {
    val usageVm = containerViewModel { UsageViewModel(it) }
    val vm = containerViewModel { ActivityViewModel(it) }
    val ui by usageVm.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        usageVm.refresh()
        vm.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            usageVm.refresh()
            vm.refresh()
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader("Activity", "Recent app activity and device status") {
            GlassIconButton(Icons.Refresh, "Refresh", { usageVm.refresh(); vm.refresh() }, size = 36.dp, tint = SentinelTheme.colors.textSecondary)
        }
        Spacer(Modifier.height(Space.md))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val activity: @Composable (Modifier) -> Unit = { m -> ActivityColumn(ui, systemActions, m) }
            val status: @Composable (Modifier) -> Unit = { m -> StatusColumn(vm, navigator, systemActions, m) }
            if (maxWidth >= 560.dp) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                    activity(Modifier.weight(1.2f).fillMaxHeight())
                    status(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    activity(Modifier.fillMaxWidth().height(460.dp))
                    status(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ActivityColumn(ui: UsageUi, systemActions: SystemActions, modifier: Modifier) {
    val c = SentinelTheme.colors
    if (ui.loaded && !ui.hasAccess) {
        Column(modifier) {
            Callout(
                Icons.Activity, "Allow Usage access to see recent activity",
                "Recent apps and background services come from Android's usage history, which needs Usage access. Nothing leaves this phone.",
                action = "Open Usage access", onAction = systemActions::openUsageAccess,
            )
        }
        return
    }
    val now = ui.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis()
    val day = ui.day
    val rows = day.sessions.asReversed().take(60).map { s ->
        val app = ui.usage(s.packageName)
        SessionRow(
            session = s,
            app = app,
            label = app?.label ?: "System component",
            state = when {
                s.packageName in day.runningServices -> AppState.SERVICE
                now - s.end < 15 * 60_000 -> AppState.RECENT
                else -> AppState.EARLIER
            },
        )
    }
    val appRepo = com.kalx.sentinel.di.LocalAppContainer.current.apps
    val services = day.runningServices.mapNotNull { pkg -> ui.usage(pkg)?.label ?: appRepo.labelFor(pkg) }.sorted()

    Panel(modifier, padding = PaddingValues(start = Space.md, end = Space.md, top = Space.md)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.md)) {
            item(key = "now") {
                Column {
                    SectionLabel("Now")
                    Spacer(Modifier.height(Space.xs))
                    InfoLine("Foreground", "SENTINEL (this screen)", dot = c.positive)
                    val last = rows.firstOrNull()
                    InfoLine(
                        "Last app",
                        last?.let { "${it.label} · ${agoText(now - it.session.end)}" } ?: "None today",
                    )
                    InfoLine(
                        "Foreground services",
                        if (services.isEmpty()) "None reported" else services.joinToString(", "),
                        dot = if (services.isEmpty()) null else c.warning,
                    )
                    SText(
                        "Android reports apps that run a foreground service (music, navigation, downloads). It doesn't let a home screen see other background work, so none is shown.",
                        style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(vertical = Space.xs),
                    )
                    Spacer(Modifier.height(Space.sm))
                    Divider()
                    Spacer(Modifier.height(Space.sm))
                    SectionHeader("Recent activity") {
                        SText("${day.sessions.size} sessions today", style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
                    }
                }
            }
            if (rows.isEmpty()) {
                item(key = "empty") { EmptyState("No app use yet today", modifier = Modifier.fillMaxWidth()) }
            }
            items(rows, key = { "${it.session.packageName}@${it.session.start}" }) { row -> SessionLine(row) }
        }
    }
}

private fun agoText(ms: Long): String = when {
    ms < 60_000 -> "just now"
    else -> "${formatDuration(ms)} ago"
}

@Composable
private fun SessionLine(row: SessionRow) {
    val c = SentinelTheme.colors
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    fun t(ms: Long) = ClockFormatter.shortTime(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()), is24)
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val entry = row.app?.entry
        if (entry != null) AppIcon(entry, 24.dp) else Box(Modifier.width(24.dp))
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            SText(row.label, style = SentinelTheme.type.body, color = c.textPrimary, maxLines = 1)
            SText("${t(row.session.start)} – ${t(row.session.end)}", style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            SText(formatDuration(row.session.durationMs), style = SentinelTheme.type.caption, color = c.textPrimary, maxLines = 1)
            if (row.state != AppState.EARLIER) {
                SText(row.state.label, style = SentinelTheme.type.caption, color = if (row.state == AppState.SERVICE) c.warning else c.accent, maxLines = 1)
            }
        }
    }
}

@Composable
private fun StatusColumn(vm: ActivityViewModel, navigator: LauncherViewModel, systemActions: SystemActions, modifier: Modifier) {
    val c = SentinelTheme.colors
    val battery by vm.battery.collectAsStateWithLifecycle()
    val network by vm.network.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val nextCheck by vm.nextCheck.collectAsStateWithLifecycle()
    val serviceRunning by vm.timerService.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Panel(Modifier.fillMaxWidth(), padding = PaddingValues(Space.md)) {
            Column {
                SectionLabel("Device")
                Spacer(Modifier.height(Space.xs))
                val b = battery
                if (b != null && b.levelPercent >= 0) {
                    InfoLine(
                        "Battery",
                        "${b.levelPercent}% · " + when (b.status) {
                            ChargeStatus.CHARGING -> "charging" + when (b.source) {
                                PowerSource.AC -> " (charger)"; PowerSource.USB -> " (USB)"; PowerSource.WIRELESS -> " (wireless)"; else -> ""
                            }
                            ChargeStatus.FULL -> "full"
                            ChargeStatus.NOT_CHARGING -> "plugged in, not charging"
                            else -> "on battery"
                        } + (b.temperatureC?.let { String.format(java.util.Locale.ROOT, " · %.0f°C", it) } ?: ""),
                        dot = when {
                            b.isCharging -> c.positive
                            b.levelPercent <= 15 -> c.critical
                            b.levelPercent <= 30 -> c.warning
                            else -> null
                        },
                    )
                } else {
                    InfoLine("Battery", "Unavailable", valueColor = c.textMuted)
                }
                InfoLine(
                    "Network",
                    when {
                        network.validated -> when (network.transport) {
                            Transport.WIFI -> "Wi-Fi"; Transport.CELLULAR -> "Mobile data"; Transport.ETHERNET -> "Ethernet"; else -> "Connected"
                        } + (if (network.vpn) " · VPN" else "") + (if (network.metered) " · metered" else "")
                        network.connected -> "Connected, no internet"
                        else -> "Offline"
                    },
                    dot = if (network.validated) c.positive else if (network.connected) c.warning else c.critical,
                )
                snap?.let { s ->
                    val used = s.storageTotalBytes - s.storageFreeBytes
                    InfoLine("Storage", "${Format.bytes(used)} of ${Format.bytes(s.storageTotalBytes)} used")
                    ProgressLine(used.toFloat() / s.storageTotalBytes.coerceAtLeast(1), height = 3.dp)
                    Spacer(Modifier.height(Space.xs))
                    val memUsed = s.memTotalBytes - s.memAvailBytes
                    InfoLine("Memory", "${Format.bytes(s.memAvailBytes)} available of ${Format.bytes(s.memTotalBytes)}")
                    ProgressLine(memUsed.toFloat() / s.memTotalBytes.coerceAtLeast(1), height = 3.dp, color = if (s.lowMemory) c.warning else c.accent)
                    Spacer(Modifier.height(Space.xs))
                    InfoLine("Since restart", Format.uptime(s.uptimeMillis))
                }
            }
        }
        Panel(Modifier.fillMaxWidth(), padding = PaddingValues(Space.md)) {
            Column {
                SectionLabel("SENTINEL")
                Spacer(Modifier.height(Space.xs))
                val timer = settings.timer
                val now = System.currentTimeMillis()
                InfoLine(
                    "Focus timer",
                    when (timer.status(now)) {
                        TimerStatus.RUNNING -> "Running · ends " + ClockFormatter.shortTime(Instant.ofEpochMilli(timer.endAtMs).atZone(ZoneId.systemDefault()), is24)
                        TimerStatus.PAUSED -> "Paused · ${Format.timer(timer.pausedRemainingMs)} left"
                        TimerStatus.FINISHED -> "Finished"
                        TimerStatus.IDLE -> "Idle"
                    },
                    dot = if (timer.status(now) == TimerStatus.RUNNING) c.positive else null,
                )
                InfoLine("Timer service", if (serviceRunning) "Running (foreground)" else "Stopped", dot = if (serviceRunning) c.positive else null)
                val p = navigator.permissions
                PermissionLine("Notifications", p.notifications, systemActions::requestNotifications)
                PermissionLine("Usage access", p.usageAccess, systemActions::openUsageAccess)
                PermissionLine("Precise alerts", p.exactAlarms, systemActions::requestExactAlarms, offText = "Not allowed (optional)")
                InfoLine(
                    "Next limit check",
                    nextCheck?.let { ClockFormatter.shortTime(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()), is24) }
                        ?: if (settings.appLimits.isEmpty() && settings.dailyGoalMinutes <= 0) "None (no limits set)" else "Not scheduled",
                )
                InfoLine("Default home app", if (navigator.isDefaultHome) "Yes" else "No", dot = if (navigator.isDefaultHome) c.positive else c.warning)
            }
        }
    }
}

@Composable
private fun PermissionLine(label: String, granted: Boolean, onFix: () -> Unit, offText: String = "Off") {
    val c = SentinelTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        InfoLine(label, if (granted) "Allowed" else offText, Modifier.weight(1f), dot = if (granted) c.positive else c.textMuted)
        if (!granted) {
            Spacer(Modifier.width(Space.sm))
            GlassIconButton(Icons.ArrowRight, "Change $label", onFix, size = 28.dp, tint = c.textSecondary)
        }
    }
}
