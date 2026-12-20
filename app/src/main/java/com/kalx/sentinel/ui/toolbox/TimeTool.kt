package com.kalx.sentinel.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.PillShape
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.copyToClipboard
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.abs

private val HM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val LOCAL_ISO: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

@Composable
internal fun TimeTool(vm: ToolboxViewModel) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var editZones by remember { mutableStateOf(false) }

    // 1 Hz tick, paused with the frame clock when the launcher isn't visible.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000 - System.currentTimeMillis() % 1_000)
            withFrameMillis { }
            now = System.currentTimeMillis()
        }
    }
    val instant = Instant.ofEpochMilli(now)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]

    Row(Modifier.fillMaxSize().imePadding(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard("Unix time") {
                SText(
                    (now / 1000).toString(),
                    style = t.code.copy(fontSize = t.code.fontSize * 2.4f, lineHeight = t.code.fontSize * 2.8f),
                    brush = c.accentBrush, maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                KeyValue("ms", now.toString(), copyable = true, labelWidth = 56.dp)
                KeyValue("UTC", DateTimeFormatter.ISO_INSTANT.format(instant.truncatedTo(java.time.temporal.ChronoUnit.SECONDS)), copyable = true, labelWidth = 56.dp)
                KeyValue("Local", LOCAL_ISO.format(instant.atZone(ZoneId.systemDefault()).withNano(0)), copyable = true, labelWidth = 56.dp)
                Spacer(Modifier.height(8.dp))
                PillButton("Copy seconds", { context.copyToClipboard("Unix time", (System.currentTimeMillis() / 1000).toString()) }, icon = Icons.Copy)
            }
            ToolCard("Convert a timestamp") {
                BasicTextField(
                    state = vm.epochInput,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = t.code.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Timestamp in seconds or milliseconds" },
                    decorator = { inner ->
                        Box(Modifier.fillMaxWidth().glass(c, RoundedCornerShape(12.dp), elevation = 0.dp, strong = true).padding(12.dp)) {
                            if (vm.epochInput.text.isEmpty()) SText("1700000000 or 1700000000000", style = t.code, color = c.textMuted)
                            inner()
                        }
                    },
                )
                val n = vm.epochInput.text.toString().trim().toLongOrNull()
                if (n != null) {
                    val ms = if (abs(n) >= 100_000_000_000L) n else n * 1000
                    val at = Instant.ofEpochMilli(ms)
                    Spacer(Modifier.height(8.dp))
                    KeyValue("UTC", DateTimeFormatter.ISO_INSTANT.format(at), copyable = true, labelWidth = 56.dp)
                    KeyValue("Local", LOCAL_ISO.format(at.atZone(ZoneId.systemDefault())), copyable = true, labelWidth = 56.dp)
                    val delta = (ms - now) / 1000
                    KeyValue("Relative", relative(delta), labelWidth = 56.dp)
                } else if (vm.epochInput.text.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    SText("Digits only.", style = t.caption, color = c.warning)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            ToolCard(
                "World clocks",
                trailing = { PillButton(if (editZones) "Done" else "Edit", { editZones = !editZones }, icon = if (editZones) Icons.Check else Icons.Edit) },
            ) {
                if (editZones) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LauncherSettings.ZoneChoices.forEach { zone ->
                            val on = zone in settings.worldZones
                            SText(
                                cityOf(zone), style = t.caption, color = if (on) c.onAccent else c.textSecondary,
                                modifier = Modifier.clip(PillShape)
                                    .then(if (on) Modifier.background(c.accentBrush) else Modifier.glass(c, PillShape, elevation = 0.dp))
                                    .toggleable(on, role = Role.Checkbox) { vm.toggleZone(zone) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                } else {
                    if (settings.worldZones.isEmpty()) SText("Tap Edit to add cities.", style = t.caption, color = c.textMuted)
                    settings.worldZones.forEach { id ->
                        val zone = runCatching { ZoneId.of(id) }.getOrNull() ?: return@forEach
                        val zt = instant.atZone(zone)
                        val offset = zt.offset
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                SText(cityOf(id), style = t.body, color = c.textPrimary, maxLines = 1)
                                SText(
                                    (if (offset == ZoneOffset.UTC) "UTC" else "UTC" + offset.id) + " · " +
                                        zt.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                                    style = t.caption, color = c.textMuted, maxLines = 1,
                                )
                            }
                            SText(HM.format(zt), style = t.number, color = c.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

private fun cityOf(zoneId: String): String =
    if (zoneId == "UTC") "UTC" else zoneId.substringAfterLast('/').replace('_', ' ')

private fun relative(deltaSec: Long): String {
    val a = abs(deltaSec)
    val text = when {
        a < 60 -> "${a}s"
        a < 3600 -> "${a / 60}m"
        a < 86_400 -> "${a / 3600}h ${(a % 3600) / 60}m"
        else -> "${a / 86_400}d"
    }
    return if (deltaSec >= 0) "in $text" else "$text ago"
}

