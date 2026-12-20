package com.kalx.sentinel.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.di.LocalAppContainer
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlin.math.roundToInt

/** Keeps the icon's layout position without causing recomposition. */
class BoundsHolder {
    var coordinates: LayoutCoordinates? = null

    fun bounds(): android.graphics.Rect? {
        val c = coordinates?.takeIf { it.isAttached } ?: return null
        val r = c.boundsInWindow()
        return android.graphics.Rect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
    }
}

/** Application tile: the real icon and its name. Presses dim and scale slightly. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    entry: AppEntry,
    iconSize: Dp,
    onClick: ((android.graphics.Rect?) -> Unit)?,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    @Suppress("UNUSED_PARAMETER") glow: Boolean = false,
    /** TalkBack actions (e.g. move / remove) so nothing depends on dragging. */
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    onClickLabel: String? = null,
    badge: @Composable (Modifier) -> Unit = {},
) {
    val holder = remember { BoundsHolder() }
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .semantics(mergeDescendants = true) {
                if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
            }
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = source,
                        indication = null,
                        onClickLabel = onClickLabel,
                        onLongClickLabel = if (onLongClick != null) "Arrange" else null,
                        onClick = { onClick?.invoke(holder.bounds()) },
                        onLongClick = onLongClick?.let { {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            it()
                        } },
                    )
                } else Modifier,
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.pressScale(source, 0.94f)) {
            Box(
                Modifier
                    .onPlaced { holder.coordinates = it }
            ) {
                AppIcon(entry, iconSize)
            }
            badge(Modifier.align(Alignment.TopEnd))
        }
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            SText(
                entry.label,
                style = SentinelTheme.type.appLabel,
                color = SentinelTheme.colors.textPrimary,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            )
        }
    }
}

/** Real icon from the shared LRU cache; cache hits draw in the first frame. */
@Composable
fun AppIcon(entry: AppEntry, size: Dp, modifier: Modifier = Modifier) {
    val cache = LocalAppContainer.current.icons
    val icon by produceState(initialValue = cache.peek(entry), entry.key, entry.iconVersion) {
        value = cache.peek(entry) ?: cache.load(entry)
    }
    val current = icon
    if (current != null) {
        Image(current, null, modifier.size(size), filterQuality = FilterQuality.Medium)
    } else {
        Box(modifier.size(size).padding(size * 0.08f).glass(SentinelTheme.colors, CircleShape))
    }
}
