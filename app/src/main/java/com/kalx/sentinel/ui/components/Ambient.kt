package com.kalx.sentinel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.theme.SentinelColors
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** Light colours for each part of the day: night, dawn, day, dusk. */
private fun dayPalette(hour: Int): List<Color> = when (hour) {
    in 5..7 -> listOf(Color(0xFFC0566F), Color(0xFFD08A3C), Color(0xFF6A4FB0))     // dawn
    in 8..16 -> listOf(Color(0xFF2F6FD6), Color(0xFF1FA3B5), Color(0xFF5B5BD6))    // day
    in 17..20 -> listOf(Color(0xFF8A3FB0), Color(0xFFD46A3A), Color(0xFFC0407A))   // dusk
    else -> listOf(Color(0xFF2D2F8F), Color(0xFF0E6A78), Color(0xFF5A2A8A))        // night
}

/**
 * The living background: soft light that drifts slowly behind the workspace and
 * changes colour with the time of day, over a faint dot grid. Redraws at about
 * 20 frames per second only while SENTINEL is visible (Compose stops its frame
 * clock in the background); with reduce motion it holds still.
 */
@Composable
fun AmbientBackground(colors: SentinelColors, hour: Int, animate: Boolean, modifier: Modifier = Modifier) {
    val t = remember { mutableFloatStateOf(37f) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it } - (t.floatValue * 1000).toLong()
            while (true) {
                withFrameMillis { now -> t.floatValue = (now - start) / 1000f }
                delay(45)
            }
        }
    }
    val palette = remember(hour, colors.accent) {
        dayPalette(hour).let { listOf(it[0], it[1], it[2], colors.accent) }
    }
    val strength = if (colors.isLight) 0.22f else 0.30f

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(colors.background)
            val w = size.width
            val h = size.height
            val r = maxOf(w, h)
            // Four lights on slow, different Lissajous paths (periods of one to three minutes).
            val lights = listOf(
                Triple(0.050f, 0.0f, 0.62f), Triple(0.037f, 1.7f, 0.55f), Triple(0.029f, 3.1f, 0.50f), Triple(0.043f, 4.4f, 0.40f),
            )
            lights.forEachIndexed { i, (speed, phase, size) ->
                val time = t.floatValue
                val cx = w * (0.5f + 0.42f * sin(time * speed + phase))
                val cy = h * (0.5f + 0.45f * cos(time * speed * 0.83f + phase * 1.3f))
                val color = palette[i]
                val radius = r * size
                drawCircle(
                    Brush.radialGradient(
                        listOf(color.copy(alpha = strength), color.copy(alpha = strength * 0.35f), Color.Transparent),
                        center = Offset(cx, cy), radius = radius,
                    ),
                    radius = radius, center = Offset(cx, cy),
                )
            }
            // Vignette keeps the edges calm and text readable.
            drawRect(
                Brush.radialGradient(
                    listOf(Color.Transparent, colors.background.copy(alpha = 0.55f)),
                    center = Offset(w / 2f, h / 2f), radius = r * 0.75f,
                ),
            )
        }
        // Static dot grid in its own layer: drawn once, not every frame.
        Canvas(Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            val pts = ArrayList<Offset>()
            var y = step / 2
            while (y < size.height) {
                var x = step / 2
                while (x < size.width) { pts += Offset(x, y); x += step }
                y += step
            }
            drawPoints(pts, PointMode.Points, lerp(colors.background, colors.textPrimary, 0.10f), strokeWidth = 1.5.dp.toPx())
        }
    }
}

/** The current hour, refreshed once a minute. */
@Composable
fun rememberHour(): androidx.compose.runtime.State<Int> {
    val hour = remember { androidx.compose.runtime.mutableIntStateOf(java.time.LocalTime.now().hour) }
    LaunchedEffect(Unit) {
        while (true) {
            hour.intValue = java.time.LocalTime.now().hour
            delay(60_000)
        }
    }
    return hour
}
