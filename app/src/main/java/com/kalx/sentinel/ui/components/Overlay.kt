package com.kalx.sentinel.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.theme.SentinelTheme

private fun scrim(isLight: Boolean) = Color.Black.copy(alpha = if (isLight) 0.32f else 0.6f)

/** A full-screen layer (Tools, Settings) over a scrim. Solid surface, thin border. */
@Composable
fun OverlaySheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val c = SentinelTheme.colors
    val reduce = SentinelTheme.reduceMotion
    AnimatedVisibility(visible, enter = fadeIn(tween(if (reduce) 0 else 160)), exit = fadeOut(tween(if (reduce) 0 else 120))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(scrim(c.isLight))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(Space.md)
                    .animateEnterExit(
                        enter = if (reduce) EnterTransition.None else slideInVertically(tween(220, easing = EmphasizedEasing)) { it / 24 },
                        exit = if (reduce) ExitTransition.None else slideOutVertically(tween(120)) { it / 32 },
                    )
                    .clip(PanelShape)
                    .background(c.background)
                    .border(1.dp, c.border, PanelShape)
                    .pointerInput(Unit) { detectTapGestures { } }, // taps inside don't dismiss
                content = content,
            )
        }
    }
}

/** Small dialog card over a scrim. */
@Composable
fun DialogCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = SentinelTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(scrim(c.isLight))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Box(
            modifier
                .align(alignment)
                .padding(horizontal = Space.lg, vertical = Space.sm)
                .clip(PanelShape)
                .background(c.surface)
                .border(1.dp, c.borderStrong, PanelShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = Space.xl, vertical = Space.lg),
            content = content,
        )
    }
}
