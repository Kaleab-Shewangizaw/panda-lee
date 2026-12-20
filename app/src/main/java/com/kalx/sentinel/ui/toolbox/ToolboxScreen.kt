package com.kalx.sentinel.ui.toolbox

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.components.CardShape
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.PillShape
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.copyToClipboard
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.ToolboxTool
import com.kalx.sentinel.ui.theme.SentinelTheme

private data class ToolMeta(val title: String, val subtitle: String, val icon: ImageVector)

private val ToolboxTool.meta: ToolMeta
    get() = when (this) {
        ToolboxTool.CALCULATOR -> ToolMeta("Calculator", "Programmer math · hex · bin · bitwise", Icons.Calculator)
        ToolboxTool.SCRATCHPAD -> ToolMeta("Scratchpad", "Notes and snippets, saved on device", Icons.Note)
        ToolboxTool.DEVELOPER -> ToolMeta("Developer", "ADB, IP address, build", Icons.Code)
        ToolboxTool.TIME -> ToolMeta("Time", "Epoch, UTC, world clocks", Icons.Clock)
        ToolboxTool.CODEC -> ToolMeta("Encode", "Base64, URL, hashes, UUID", Icons.Hash)
        ToolboxTool.MONITOR -> ToolMeta("Monitor", "Memory, storage, battery", Icons.Chip)
    }

/** The Toolbox layer: a sidebar of developer tools beside the selected tool. */
@Composable
fun ToolboxScreen(navigator: LauncherViewModel, systemActions: SystemActions) {
    val vm = containerViewModel { ToolboxViewModel(it) }
    val c = SentinelTheme.colors
    val reduce = SentinelTheme.reduceMotion

    BoxWithConstraints(Modifier.fillMaxSize().padding(18.dp)) {
        val wide = maxWidth >= 640.dp
        val content: @Composable (Modifier) -> Unit = { m ->
            AnimatedContent(
                targetState = navigator.toolboxTool,
                transitionSpec = { fadeIn(tween(if (reduce) 0 else 200)) togetherWith fadeOut(tween(if (reduce) 0 else 100)) },
                modifier = m,
                label = "tool",
            ) { tool ->
                when (tool) {
                    ToolboxTool.CALCULATOR -> CalculatorTool(vm)
                    ToolboxTool.SCRATCHPAD -> ScratchpadTool(vm)
                    ToolboxTool.DEVELOPER -> DeveloperTool(vm, systemActions)
                    ToolboxTool.TIME -> TimeTool(vm)
                    ToolboxTool.CODEC -> CodecTool(vm)
                    ToolboxTool.MONITOR -> MonitorTool(vm)
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.width(220.dp).fillMaxHeight()) {
                    SText("Toolbox", style = SentinelTheme.type.display, modifier = Modifier.semantics { heading() })
                    SText("Offline · on this device", style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ToolboxTool.entries.forEach { tool ->
                            ToolNavItem(tool, tool == navigator.toolboxTool) { navigator.selectTool(tool) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("Close", navigator::closeOverlay, icon = Icons.Close, modifier = Modifier.fillMaxWidth())
                }
                content(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SText("Toolbox", style = SentinelTheme.type.display, modifier = Modifier.weight(1f).semantics { heading() })
                    GlassIconButton(Icons.Close, "Close toolbox", navigator::closeOverlay)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolboxTool.entries.forEach { tool ->
                        val sel = tool == navigator.toolboxTool
                        Row(
                            Modifier.clip(PillShape)
                                .then(if (sel) Modifier.background(c.dimPrimary) else Modifier)
                                .selectable(sel, role = Role.Tab) { navigator.selectTool(tool) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(tool.meta.icon, null, if (sel) c.primary else c.textSecondary, size = 16.dp)
                            Spacer(Modifier.width(6.dp))
                            SText(tool.meta.title, style = SentinelTheme.type.caption, color = if (sel) c.textPrimary else c.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                content(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ToolNavItem(tool: ToolboxTool, selected: Boolean, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    val meta = tool.meta
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.glass(c, shape, elevation = 0.dp, strong = true) else Modifier)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                .background(if (selected) c.accentBrush else androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = 0.05f))),
            contentAlignment = Alignment.Center,
        ) { Icon(meta.icon, null, if (selected) c.onAccent else c.textSecondary, size = 17.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            SText(meta.title, style = SentinelTheme.type.title.copy(fontSize = SentinelTheme.type.body.fontSize), color = if (selected) c.textPrimary else c.textSecondary, maxLines = 1)
            SText(meta.subtitle, style = SentinelTheme.type.caption.copy(fontSize = SentinelTheme.type.caption.fontSize * 0.92f), color = c.textMuted, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- shared tool parts

/** A titled glass card used by every tool. */
@Composable
internal fun ToolCard(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.glass(SentinelTheme.colors, CardShape, elevation = 0.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(title, Modifier.weight(1f))
            trailing()
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** Label/value row; tapping copies the value when [copyable]. */
@Composable
internal fun KeyValue(
    label: String,
    value: String,
    copyable: Boolean = false,
    valueColor: Color = SentinelTheme.colors.textPrimary,
    labelWidth: androidx.compose.ui.unit.Dp = 112.dp,
) {
    val c = SentinelTheme.colors
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(if (copyable) Modifier.clickable(onClickLabel = "Copy $label") { context.copyToClipboard(label, value) } else Modifier)
            .padding(vertical = 5.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SText(label, style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.width(labelWidth), maxLines = 1)
        SText(value, style = SentinelTheme.type.code, color = valueColor, modifier = Modifier.weight(1f), maxLines = 1)
        if (copyable) Icon(Icons.Copy, null, c.textMuted, size = 14.dp)
    }
}

/** On/off status with a coloured dot. */
@Composable
internal fun StatusLine(label: String, state: Boolean?, onText: String = "On", offText: String = "Off") {
    val c = SentinelTheme.colors
    val color = when (state) { true -> c.positive; false -> c.textMuted; null -> c.warning }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        SText(label, style = SentinelTheme.type.body, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1)
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        SText(
            when (state) { true -> onText; false -> offText; null -> "Unknown" },
            style = SentinelTheme.type.code, color = color,
            modifier = Modifier.border(1.dp, color.copy(alpha = 0.3f), PillShape).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
