package com.kalx.sentinel.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.theme.SentinelTheme

/**
 * Swallows scroll a list didn't use. Placed at the root of each workspace page
 * so reaching the end of a list (or flinging past it) never flips the page:
 * only drags that start on non-scrolling parts of a page move between pages.
 */
val ConsumeLeftoverScroll: NestedScrollConnection = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/** Page title row: title and subtitle on the left, actions on the right. */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = SentinelTheme.colors
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            SText(title, style = SentinelTheme.type.display, color = c.textPrimary, maxLines = 1, modifier = Modifier.semantics { heading() })
            if (subtitle != null) SText(subtitle, style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

/** A label/value line, value right-aligned. */
@Composable
fun InfoLine(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = SentinelTheme.colors.textPrimary, dot: Color? = null) {
    val c = SentinelTheme.colors
    Row(modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        SText(label, style = SentinelTheme.type.caption, color = c.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
        if (dot != null) {
            StatusDot(dot)
            Spacer(Modifier.width(6.dp))
        }
        SText(value, style = SentinelTheme.type.caption, color = valueColor, maxLines = 1, modifier = Modifier.widthIn(max = 220.dp))
    }
}

@Composable
fun StatusDot(color: Color, size: Dp = 6.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Explains a feature that needs something from the user, with the action that provides it. */
@Composable
fun Callout(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    tone: Color = SentinelTheme.colors.accent,
) {
    val c = SentinelTheme.colors
    Row(
        modifier.fillMaxWidth().clip(CardShape).background(c.surface).border(1.dp, c.border, CardShape).padding(Space.md),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, null, tone, size = 18.dp, modifier = Modifier.padding(top = 1.dp))
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            SText(title, style = SentinelTheme.type.title, color = c.textPrimary)
            Spacer(Modifier.height(2.dp))
            SText(body, style = SentinelTheme.type.caption, color = c.textSecondary)
            if (action != null) {
                Spacer(Modifier.height(Space.sm))
                PillButton(action, onAction, style = ButtonStyle.GLASS)
            }
        }
    }
}

/** Small selectable chip. */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, role: Role = Role.RadioButton) {
    val c = SentinelTheme.colors
    Box(
        modifier
            .heightIn(min = 36.dp)
            .clip(ControlShape)
            .background(if (selected) c.accentSoft else c.surfaceRaised)
            .border(1.dp, if (selected) c.accentBorder else c.border, ControlShape)
            .selectable(selected, role = role, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        SText(text, style = SentinelTheme.type.caption, color = if (selected) c.accent else c.textPrimary, maxLines = 1)
    }
}

/** A clickable value chip with a caret, for opening a choice dialog. */
@Composable
fun DropChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, contentDescription: String? = null) {
    val c = SentinelTheme.colors
    Row(
        modifier
            .heightIn(min = 36.dp)
            .clip(ControlShape)
            .background(c.surfaceRaised)
            .border(1.dp, c.border, ControlShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, c.textSecondary, size = 14.dp)
            Spacer(Modifier.width(6.dp))
        }
        SText(text, style = SentinelTheme.type.caption, color = c.textPrimary, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.ChevronDown, null, c.textMuted, size = 12.dp)
    }
}

/** Single-choice dialog of chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    footer: @Composable () -> Unit = {},
) {
    val c = SentinelTheme.colors
    BackHandler(onBack = onDismiss)
    DialogCard(onDismiss, Modifier.widthIn(max = 460.dp)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SText(title, style = SentinelTheme.type.title, color = c.textPrimary, modifier = Modifier.semantics { heading() })
            if (message != null) {
                Spacer(Modifier.height(4.dp))
                SText(message, style = SentinelTheme.type.caption, color = c.textSecondary)
            }
            Spacer(Modifier.height(Space.md))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                options.forEach { o -> ChoiceChip(label(o), o == selected, { onSelect(o) }) }
            }
            footer()
            Spacer(Modifier.height(Space.md))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PillButton("Cancel", onDismiss, style = ButtonStyle.QUIET)
            }
        }
    }
}

/** Centered empty or waiting state. */
@Composable
fun EmptyState(title: String, body: String? = null, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    val c = SentinelTheme.colors
    Column(modifier.padding(Space.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SText(title, style = SentinelTheme.type.title, color = c.textSecondary)
        if (body != null) {
            Spacer(Modifier.height(4.dp))
            SText(body, style = SentinelTheme.type.caption, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Spacer(Modifier.height(Space.md))
        action()
    }
}
