package com.kalx.sentinel.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.AppKey
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.ui.components.AppTile
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.CardShape
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.GlassPanel
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlin.math.ceil
import kotlin.math.min

@Composable
fun PriorityAppsPanel(
    apps: List<AppEntry>,
    loaded: Boolean,
    editMode: Boolean,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onEditModeChange: (Boolean) -> Unit,
    onRemove: (AppEntry) -> Unit,
    onReorder: (List<AppEntry>) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SentinelTheme.colors
    GlassPanel(modifier, padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Priority apps")
                Spacer(Modifier.width(8.dp))
                SText(
                    when {
                        editMode -> "Drag to arrange · × to remove"
                        apps.isEmpty() -> ""
                        else -> "${apps.size}/${LauncherSettings.MAX_PRIORITY}"
                    },
                    style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1, modifier = Modifier.weight(1f),
                )
                if (editMode) {
                    PillButton("Done", { onEditModeChange(false) }, style = ButtonStyle.ACCENT, icon = Icons.Check)
                } else if (apps.isNotEmpty()) {
                    GlassIconButton(Icons.Edit, "Arrange priority apps", { onEditModeChange(true) }, size = 32.dp, tint = c.textSecondary)
                }
            }
            Spacer(Modifier.height(6.dp))
            if (apps.isEmpty()) {
                if (loaded) EmptyPriority(onAdd)
            } else {
                ReorderableAppGrid(
                    apps = apps,
                    editMode = editMode,
                    onLaunch = onLaunch,
                    onLongPress = { onEditModeChange(true) },
                    onRemove = onRemove,
                    onReorder = onReorder,
                    onAdd = onAdd,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun EmptyPriority(onAdd: () -> Unit) {
    val c = SentinelTheme.colors
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SText("Pin the apps you use most", style = SentinelTheme.type.title, color = c.textPrimary)
        Spacer(Modifier.height(4.dp))
        SText("Pin them from Applications; they'll be one tap away here.", style = SentinelTheme.type.caption, color = c.textMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        PillButton("Choose apps", onAdd, style = ButtonStyle.GLASS, icon = Icons.Apps)
    }
}

private data class GridSpec(val columns: Int, val cellW: Dp, val cellH: Dp, val icon: Dp)

/** Picks the column count that gives the largest tiles that still fit the panel. */
private fun gridSpec(count: Int, width: Dp, height: Dp): GridSpec {
    var best: GridSpec? = null
    var bestScore = -1f
    for (cols in 3..6) {
        val rows = ceil(count / cols.toFloat()).toInt().coerceAtLeast(1)
        val cellW = width / cols
        val cellH = min(cellW.value * 1.18f, height.value / rows).dp
        val unit = min(cellW.value, cellH.value / 1.18f)
        if (unit > bestScore) {
            bestScore = unit
            best = GridSpec(cols, cellW, cellH, (unit * 0.54f).coerceIn(32f, 52f).dp)
        }
    }
    return best!!
}

/**
 * Fixed grid with drag-to-reorder. Tiles are absolutely positioned and glide to
 * their slot with a spring; the dragged tile follows the finger and the others
 * make room live. The new order is saved once, on drop.
 */
@Composable
private fun ReorderableAppGrid(
    apps: List<AppEntry>,
    editMode: Boolean,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onLongPress: () -> Unit,
    onRemove: (AppEntry) -> Unit,
    onReorder: (List<AppEntry>) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SentinelTheme.colors
    var order by remember { mutableStateOf(apps) }
    var draggingKey by remember { mutableStateOf<AppKey?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(apps) { if (draggingKey == null) order = apps }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val showAdd = order.size < LauncherSettings.MAX_PRIORITY
        val spec = gridSpec(order.size + if (showAdd) 1 else 0, maxWidth, maxHeight)
        val density = LocalDensity.current
        val cellWpx = with(density) { spec.cellW.toPx() }
        val cellHpx = with(density) { spec.cellH.toPx() }
        val cols = spec.columns
        fun slot(i: Int) = IntOffset(((i % cols) * cellWpx).toInt(), ((i / cols) * cellHpx).toInt())

        order.forEachIndexed { index, entry ->
            key(entry.key) {
                val target = slot(index)
                val dragging = draggingKey == entry.key
                val animated by animateIntOffsetAsState(target, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow), label = "slot")
                Box(
                    Modifier
                        .offset { if (dragging) target + dragOffset.round() else animated }
                        .size(spec.cellW, spec.cellH)
                        .zIndex(if (dragging) 2f else 0f)
                        .graphicsLayer {
                            val s = if (dragging) 1.06f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .then(
                            if (editMode) {
                                Modifier.pointerInput(entry.key, cols, cellWpx, cellHpx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingKey = entry.key
                                            dragOffset = Offset.Zero
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                            val from = order.indexOfFirst { it.key == entry.key }
                                            if (from < 0) return@detectDragGestures
                                            val origin = slot(from)
                                            val cx = origin.x + dragOffset.x + cellWpx / 2f
                                            val cy = origin.y + dragOffset.y + cellHpx / 2f
                                            val col = (cx / cellWpx).toInt().coerceIn(0, cols - 1)
                                            val row = (cy / cellHpx).toInt().coerceIn(0, order.lastIndex / cols)
                                            val to = (row * cols + col).coerceIn(0, order.lastIndex)
                                            if (to != from) {
                                                order = order.toMutableList().apply { add(to, removeAt(from)) }
                                                val moved = slot(to)
                                                // keep the tile under the finger after its slot changed
                                                dragOffset += Offset((origin.x - moved.x).toFloat(), (origin.y - moved.y).toFloat())
                                            }
                                        },
                                        onDragEnd = {
                                            draggingKey = null
                                            dragOffset = Offset.Zero
                                            onReorder(order)
                                        },
                                        onDragCancel = {
                                            draggingKey = null
                                            dragOffset = Offset.Zero
                                        },
                                    )
                                }
                            } else Modifier,
                        )
                        .padding(3.dp)
                        .then(if (editMode) Modifier.glass(c, CardShape, strong = dragging) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    val a11y = remember(index, order.size, entry.key) {
                        buildList {
                            if (index > 0) add(CustomAccessibilityAction("Move earlier") {
                                order = order.toMutableList().apply { add(index - 1, removeAt(index)) }
                                onReorder(order); true
                            })
                            if (index < order.lastIndex) add(CustomAccessibilityAction("Move later") {
                                order = order.toMutableList().apply { add(index + 1, removeAt(index)) }
                                onReorder(order); true
                            })
                            add(CustomAccessibilityAction("Remove from priority") { onRemove(entry); true })
                        }
                    }
                    AppTile(
                        entry = entry,
                        iconSize = spec.icon,
                        onClick = if (editMode) null else { bounds -> onLaunch(entry, bounds) },
                        onLongClick = if (editMode) null else onLongPress,
                        onClickLabel = "Open",
                        accessibilityActions = a11y,
                        badge = { m ->
                            if (editMode) {
                                // 40 dp touch target around a 22 dp visual badge.
                                Box(
                                    m.offset(x = 17.dp, y = (-15).dp)
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button, onClickLabel = "Remove ${entry.label}") { onRemove(entry) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(22.dp).clip(CircleShape).background(c.surface)
                                            .border(1.dp, c.critical, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Close, "Remove ${entry.label}", c.critical, size = 12.dp) }
                                }
                            }
                        },
                    )
                }
            }
        }

        if (showAdd) {
            val target = slot(order.size)
            val animated by animateIntOffsetAsState(target, spring(stiffness = Spring.StiffnessMediumLow), label = "add")
            Box(
                Modifier.offset { animated }.size(spec.cellW, spec.cellH).padding(3.dp)
                    .clip(CardShape)
                    .clickable(onClickLabel = "Add priority apps", onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(spec.icon).clip(CardShape).border(1.dp, c.borderStrong, CardShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Plus, null, c.textSecondary, size = spec.icon * 0.45f) }
                    Spacer(Modifier.height(6.dp))
                    SText("Add", style = SentinelTheme.type.appLabel, color = c.textMuted)
                }
            }
        }
    }
}
