package com.kalx.sentinel.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * One-shot entrance: a short fade with a small rise. Graphics layer only; skipped
 * entirely when reduce motion is on.
 */
@Composable
fun Modifier.entrance(order: Int): Modifier {
    val reduce = com.kalx.sentinel.ui.theme.LocalReduceMotion.current
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        progress.animateTo(1f, tween(durationMillis = 260, delayMillis = 40 * order, easing = EmphasizedEasing))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 8.dp.toPx()
    }
}
