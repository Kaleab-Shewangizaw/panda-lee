package com.kalx.sentinel.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.model.ThemeOption
import com.kalx.sentinel.ui.components.HighlightIndication

val LocalSentinelColors = staticCompositionLocalOf { sentinelColors(ThemeOption.GRAPHITE) }
val LocalSentinelType = staticCompositionLocalOf { DefaultType }

/** When true, decorative motion (fades, slides) is skipped. */
val LocalReduceMotion = compositionLocalOf { false }

object SentinelTheme {
    val colors: SentinelColors
        @Composable @ReadOnlyComposable get() = LocalSentinelColors.current
    val type: SentinelType
        @Composable @ReadOnlyComposable get() = LocalSentinelType.current
    val reduceMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReduceMotion.current
}

@Composable
fun SentinelTheme(settings: LauncherSettings, content: @Composable () -> Unit) {
    val ambient = settings.backdrop == com.kalx.sentinel.domain.model.BackdropOption.AMBIENT && !settings.highContrast
    val colors = remember(settings.theme, settings.highContrast, ambient) {
        sentinelColors(settings.theme)
            .let { if (settings.highContrast) it.highContrast() else it }
            // Over the moving ambient light, panels let a little of it through.
            .let { if (ambient) it.copy(surface = it.surface.copy(alpha = if (it.isLight) 0.80f else 0.78f), surfaceRaised = it.surfaceRaised.copy(alpha = 0.90f)) else it }
    }
    val selection = remember(colors) {
        TextSelectionColors(handleColor = colors.accent, backgroundColor = colors.accent.copy(alpha = 0.3f))
    }
    // Extra text scaling multiplies the system font scale, so both settings are respected.
    val density = LocalDensity.current
    val scaled = remember(density, settings.textScale) {
        Density(density.density, density.fontScale * settings.textScale.factor)
    }
    CompositionLocalProvider(
        LocalSentinelColors provides colors,
        LocalSentinelType provides DefaultType,
        LocalReduceMotion provides settings.reduceMotion,
        LocalDensity provides scaled,
        LocalIndication provides remember(colors) { HighlightIndication(colors.textPrimary.copy(alpha = if (colors.isLight) 0.06f else 0.07f)) },
        LocalTextSelectionColors provides selection,
        content = content,
    )
}
