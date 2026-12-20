package com.kalx.sentinel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.theme.SentinelColors
import com.kalx.sentinel.ui.theme.SentinelTheme

/** Spacing scale. Layouts use only these steps. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
}

val PanelShape = RoundedCornerShape(12.dp)
val CardShape = RoundedCornerShape(10.dp)
val ControlShape = RoundedCornerShape(8.dp)
val PillShape = RoundedCornerShape(50)

/**
 * A surface: solid fill and a 1 dp border. (The name is kept from the earlier
 * glass design so call sites stay stable; there is no translucency, blur,
 * gradient or shadow any more. [elevation] is accepted and ignored.)
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glass(
    colors: SentinelColors,
    shape: Shape = PanelShape,
    elevation: Dp = 0.dp,
    strong: Boolean = false,
    tint: Color? = null,
): Modifier = this
    .clip(shape)
    .background(if (strong) colors.surfaceRaised else colors.surface)
    .then(if (tint != null) Modifier.background(tint) else Modifier)
    .border(1.dp, colors.border, shape)

/** Shorthand for [glass]. */
fun Modifier.surface(colors: SentinelColors, shape: Shape = PanelShape, raised: Boolean = false): Modifier =
    glass(colors, shape, strong = raised)

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = PanelShape,
    padding: PaddingValues = PaddingValues(Space.lg),
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.glass(SentinelTheme.colors, shape).padding(padding), content = content)
}

/** Preferred name for [GlassPanel]. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(Space.lg),
    content: @Composable BoxScope.() -> Unit,
) = GlassPanel(modifier, PanelShape, padding, content = content)
