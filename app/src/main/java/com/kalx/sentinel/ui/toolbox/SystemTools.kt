package com.kalx.sentinel.ui.toolbox

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.domain.Format
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.ProgressLine
import com.kalx.sentinel.ui.components.RingGauge
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.theme.SentinelTheme
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------- developer

@Composable
internal fun DeveloperTool(vm: ToolboxViewModel, systemActions: SystemActions) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val dev by vm.dev.collectAsStateWithLifecycle()
    val b = vm.build

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard("Debugging") {
                StatusLine("Developer options", dev.developerOptions)
                StatusLine("USB debugging", dev.usbDebugging)
                StatusLine("Wireless debugging", dev.wirelessDebugging)
                StatusLine("Stay awake while charging", dev.stayAwake)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (dev.developerOptions) {
                        PillButton("Developer options", { systemActions.open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }, icon = Icons.Open, style = ButtonStyle.ACCENT)
                    } else {
                        PillButton("About phone", { systemActions.open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }, icon = Icons.Open, style = ButtonStyle.ACCENT)
                    }
                }
                if (!dev.developerOptions) {
                    Spacer(Modifier.height(6.dp))
                    SText("Tap Build number 7 times in About phone to enable developer options.", style = t.caption, color = c.textMuted)
                }
            }
            ToolCard("Network") {
                if (dev.ipv4.isEmpty() && dev.ipv6.isEmpty()) {
                    SText("No active network.", style = t.caption, color = c.textMuted)
                }
                dev.ipv4.forEach { KeyValue("IPv4", it, copyable = true, valueColor = c.primary) }
                dev.ipv6.take(2).forEach { KeyValue("IPv6", it, copyable = true) }
                dev.interfaceName?.let { KeyValue("Interface", it) }
                dev.ipv4.firstOrNull()?.let { ip ->
                    Spacer(Modifier.height(6.dp))
                    KeyValue("adb", "adb connect $ip:<port>", copyable = true, valueColor = c.secondary)
                    SText("Use the port shown under Wireless debugging.", style = t.caption, color = c.textMuted)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            ToolCard("Build") {
                KeyValue("Android", "${b.release} · API ${b.sdk}")
                KeyValue("Security patch", b.securityPatch)
                KeyValue("Build ID", b.buildId, copyable = true)
                KeyValue("Kernel", b.kernel, copyable = true)
                KeyValue("ABIs", b.abis)
                KeyValue("Runtime", b.vm)
                KeyValue("Fingerprint", b.fingerprint, copyable = true)
            }
        }
    }
}

// ---------------------------------------------------------------- monitor

@Composable
internal fun MonitorTool(vm: ToolboxViewModel) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val history by vm.memoryHistory.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle(vm.batteryNow)
    LaunchedEffect(Unit) { vm.refreshSnapshot() }
    val mem = history.lastOrNull()

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard("Memory · live", Modifier.weight(1f).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val used = mem?.usedFraction ?: 0f
                    RingGauge(
                        used, Modifier.size(104.dp).semantics { contentDescription = "Memory ${(used * 100).roundToInt()} percent used" },
                        stroke = 8.dp,
                        brush = if (mem?.lowMemory == true) Brush.linearGradient(listOf(c.critical, c.warning)) else c.accentBrush,
                    ) {
                        SText("${(used * 100).roundToInt()}%", style = t.number, color = c.textPrimary)
                    }
                    Spacer(Modifier.size(16.dp))
                    Column(Modifier.weight(1f)) {
                        if (mem != null) {
                            KeyValue("Used", labelWidth = 76.dp, value = Format.bytes(mem.totalBytes - mem.availBytes))
                            KeyValue("Available", labelWidth = 76.dp, value = Format.bytes(mem.availBytes))
                            KeyValue("Total", labelWidth = 76.dp, value = Format.bytes(mem.totalBytes))
                            KeyValue("Low mem", labelWidth = 76.dp, value = if (mem.lowMemory) "yes" else "no", valueColor = if (mem.lowMemory) c.critical else c.positive)
                        } else {
                            SText("Sampling…", style = t.caption, color = c.textMuted)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Sparkline(history.map { it.usedFraction }, Modifier.fillMaxWidth().weight(1f))
                SText("used · last ${history.size * 2}s · every 2s while open", style = t.caption, color = c.textMuted, maxLines = 1)
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard("Storage & system") {
                snapshot?.let { s ->
                    val used = s.storageTotalBytes - s.storageFreeBytes
                    KeyValue("Storage", "${Format.bytes(used)} / ${Format.bytes(s.storageTotalBytes)}")
                    ProgressLine(used.toFloat() / s.storageTotalBytes.coerceAtLeast(1))
                    Spacer(Modifier.height(6.dp))
                    KeyValue("Uptime", Format.uptime(s.uptimeMillis))
                    KeyValue("Launcher RAM", Format.bytes(s.selfPssKb * 1024L))
                }
                KeyValue("CPU cores", vm.cores.toString())
                vm.soc?.let { KeyValue("Chipset", it) }
            }
            ToolCard("Battery") {
                val b = battery
                if (b == null || b.levelPercent < 0) {
                    SText("Unavailable", style = t.caption, color = c.textMuted)
                } else {
                    KeyValue("Level", "${b.levelPercent}%")
                    b.temperatureC?.let { KeyValue("Temperature", String.format(Locale.US, "%.1f °C", it)) }
                    b.voltageMv?.let { KeyValue("Voltage", String.format(Locale.US, "%.2f V", it / 1000f)) }
                    KeyValue("Health", b.health.name.lowercase())
                    b.technology?.let { KeyValue("Chemistry", it) }
                }
            }
            SText(
                "Android doesn't let apps read overall CPU load or other apps' usage, so this shows only what the platform exposes.",
                style = t.caption, color = c.textMuted,
            )
        }
    }
}

/** Minimal line chart of values in 0..1 with a soft fill. */
@Composable
private fun Sparkline(values: List<Float>, modifier: Modifier) {
    val c = SentinelTheme.colors
    Canvas(modifier.semantics { contentDescription = "Memory usage history" }) {
        val w = size.width
        val h = size.height
        // grid
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(w, y), 1f)
        }
        if (values.size < 2) return@Canvas
        val step = w / 59f
        val startX = w - step * (values.size - 1)
        val line = Path()
        values.forEachIndexed { i, v ->
            val x = startX + i * step
            val y = h - v.coerceIn(0f, 1f) * h
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(w, h)
            lineTo(startX, h)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(c.primary.copy(alpha = 0.25f), Color.Transparent)))
        drawPath(line, Brush.horizontalGradient(listOf(c.primary, c.secondary)), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
