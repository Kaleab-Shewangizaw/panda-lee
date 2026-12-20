package com.kalx.sentinel.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.theme.SentinelTheme

enum class ButtonStyle { ACCENT, GLASS, QUIET, DANGER }

/** Button. ACCENT is a solid accent fill; GLASS is a bordered neutral button; QUIET is text only. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: ButtonStyle = ButtonStyle.GLASS,
    enabled: Boolean = true,
) {
    val c = SentinelTheme.colors
    val source = remember { MutableInteractionSource() }
    val fg = when {
        !enabled -> c.textMuted
        style == ButtonStyle.ACCENT -> c.onAccent
        style == ButtonStyle.DANGER -> c.critical
        style == ButtonStyle.QUIET -> c.textSecondary
        else -> c.textPrimary
    }
    val base = when (style) {
        ButtonStyle.ACCENT -> Modifier
            .clip(ControlShape)
            .background(if (enabled) c.accent else c.surfaceRaised)
        ButtonStyle.QUIET -> Modifier.clip(ControlShape)
        ButtonStyle.DANGER -> Modifier.clip(ControlShape).border(1.dp, c.critical.copy(alpha = 0.5f), ControlShape)
        ButtonStyle.GLASS -> Modifier.clip(ControlShape).background(c.surfaceRaised).border(1.dp, c.border, ControlShape)
    }
    Row(
        modifier
            .pressScale(source)
            .then(base)
            .clickable(source, indication = androidx.compose.foundation.LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, fg, size = 16.dp)
            Spacer(Modifier.width(8.dp))
        }
        SText(text, style = SentinelTheme.type.title.copy(fontSize = SentinelTheme.type.caption.fontSize), color = fg, maxLines = 1)
    }
}

/** Square icon button with a thin border. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = SentinelTheme.colors.textPrimary,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressScale(source)
            .size(size)
            .clip(ControlShape)
            .background(SentinelTheme.colors.surfaceRaised)
            .border(1.dp, SentinelTheme.colors.border, ControlShape)
            .clickable(source, androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint, size = size * 0.45f)
    }
}

/** Circular gauge with a solid arc. */
@Composable
fun RingGauge(
    fraction: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 6.dp,
    brush: Brush = SentinelTheme.colors.accentBrush,
    track: Color = SentinelTheme.colors.track,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val sw = stroke.toPx()
            val inset = sw / 2f
            val arcSize = Size(size.width - sw, size.height - sw)
            drawArc(track, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            val sweep = 270f * fraction.coerceIn(0f, 1f)
            if (sweep > 0.5f) {
                drawArc(brush, 135f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Thin progress bar. */
@Composable
fun ProgressLine(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    color: Color = SentinelTheme.colors.accent,
) {
    val c = SentinelTheme.colors
    BoxWithConstraints(modifier.fillMaxWidth().height(height).clip(PillShape).background(c.track)) {
        Box(Modifier.fillMaxHeight().width(maxWidth * fraction.coerceIn(0f, 1f)).clip(PillShape).background(color))
    }
}

/** Segmented control with a sliding indicator. */
@Composable
fun <T> SegmentedTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (option: T, selected: Boolean) -> Unit,
) {
    val c = SentinelTheme.colors
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(c.background)
            .border(1.dp, c.border, ControlShape)
            .padding(3.dp),
    ) {
        val itemWidth = maxWidth / options.size
        val index = options.indexOf(selected).coerceAtLeast(0)
        val reduce = SentinelTheme.reduceMotion
        val indicatorX by animateDpAsState(
            itemWidth * index,
            if (reduce) snap() else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            label = "tab",
        )
        Box(
            Modifier
                .offset(x = indicatorX)
                .width(itemWidth)
                .height(38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(c.surfaceRaised)
                .border(1.dp, c.borderStrong, RoundedCornerShape(6.dp)),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEach { option ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .selectable(option == selected, role = Role.Tab, onClick = { onSelect(option) }),
                    contentAlignment = Alignment.Center,
                ) { content(option, option == selected) }
            }
        }
    }
}

/** Animated switch. */
@Composable
fun SentinelSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = SentinelTheme.colors
    val x by animateDpAsState(if (checked) 18.dp else 0.dp, spring(dampingRatio = 0.7f), label = "thumb")
    val track by animateColorAsState(if (checked) c.accent else c.borderStrong, tween(160), label = "track")
    Box(modifier.size(width = 42.dp, height = 24.dp).clip(PillShape).background(track).padding(3.dp)) {
        Box(Modifier.offset(x = x).size(18.dp).clip(CircleShape).background(if (checked) c.onAccent else c.textSecondary))
    }
}

@Composable
fun SettingToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null) {
    val c = SentinelTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SText(title, style = SentinelTheme.type.body, color = c.textPrimary)
            if (subtitle != null) SText(subtitle, style = SentinelTheme.type.caption, color = c.textMuted)
        }
        Spacer(Modifier.width(12.dp))
        SentinelSwitch(checked)
    }
}

/** Small bordered information chip. */
@Composable
fun InfoChip(text: String, icon: ImageVector, modifier: Modifier = Modifier, tint: Color = SentinelTheme.colors.primary) {
    val c = SentinelTheme.colors
    Row(
        modifier
            .clip(ControlShape)
            .border(1.dp, c.border, ControlShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint, size = 14.dp)
        Spacer(Modifier.width(6.dp))
        SText(text, style = SentinelTheme.type.caption, color = c.textSecondary, maxLines = 1)
    }
}

/** Section label: small, tracked, muted. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val t = SentinelTheme.type
    val c = SentinelTheme.colors
    SText(text.uppercase(), modifier = modifier.semantics { heading() }, style = t.label, color = c.textMuted, maxLines = 1)
}

/** Section header row: label on the left, optional trailing content (a link or count). */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(text, Modifier.weight(1f))
        trailing()
    }
}

/** 1 dp divider. */
@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(SentinelTheme.colors.border))
}
