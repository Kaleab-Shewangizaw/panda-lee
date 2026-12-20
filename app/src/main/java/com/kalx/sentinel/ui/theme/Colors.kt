package com.kalx.sentinel.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import com.kalx.sentinel.domain.model.ThemeOption

/**
 * SENTINEL's colour tokens. Everything is a solid colour: a neutral base,
 * three surface levels separated by thin borders, three text levels, one
 * accent, and three status colours. No gradients, no translucency stacks.
 */
@Immutable
data class SentinelColors(
    val isLight: Boolean,
    /** Window background. */
    val background: Color,
    /** Panels and cards. */
    val surface: Color,
    /** Controls, inputs and selected rows on a surface. */
    val surfaceRaised: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val positive: Color,
    val warning: Color,
    val critical: Color,
) {
    /** A quiet tint of the accent for selected backgrounds (pre-composited, still solid). */
    val accentSoft: Color get() = accent.copy(alpha = if (isLight) 0.10f else 0.14f).compositeOver(surface)
    val accentBorder: Color get() = accent.copy(alpha = 0.45f).compositeOver(surface)
    /** Track behind progress bars and gauges. */
    val track: Color get() = borderStrong

    // ---- names kept from the previous design so older call sites still compile
    val primary: Color get() = accent
    val secondary: Color get() = textSecondary
    val accentBrush: Brush get() = SolidColor(accent)
    val dimPrimary: Color get() = accentSoft
    val backgroundTop: Color get() = background
    val backgroundBottom: Color get() = background
    val glassTop: Color get() = surface
    val glassBottom: Color get() = surface
    val glassStrong: Color get() = surfaceRaised
    val edgeHighlight: Color get() = border
    val edgeShade: Color get() = border

    /** Accessibility variant: stronger borders and higher-contrast secondary text. */
    fun highContrast(): SentinelColors = if (isLight) copy(
        textPrimary = Color(0xFF000000), textSecondary = Color(0xFF2A2F36), textMuted = Color(0xFF3D434B),
        border = Color(0xFF9AA1AA), borderStrong = Color(0xFF6B727B),
    ) else copy(
        textPrimary = Color(0xFFFFFFFF), textSecondary = Color(0xFFD5D9DE), textMuted = Color(0xFFB3B9C1),
        border = Color(0xFF4A5059), borderStrong = Color(0xFF6A717B),
    )
}

private fun dark(accent: Color, onAccent: Color = Color(0xFF0B0C0E)) = SentinelColors(
    isLight = false,
    background = Color(0xFF0D0E10),
    surface = Color(0xFF15171A),
    surfaceRaised = Color(0xFF1D2024),
    border = Color(0xFF262A2F),
    borderStrong = Color(0xFF353A41),
    textPrimary = Color(0xFFECEEF0),
    textSecondary = Color(0xFFA9AFB7),
    textMuted = Color(0xFF8A919A), // ≥ 4.5:1 on surface
    accent = accent,
    onAccent = onAccent,
    positive = Color(0xFF4CC38A),
    warning = Color(0xFFE5B454),
    critical = Color(0xFFF2685F),
)

fun sentinelColors(option: ThemeOption): SentinelColors = when (option) {
    ThemeOption.GRAPHITE -> dark(Color(0xFF6EA8FE))
    ThemeOption.TERMINAL -> dark(Color(0xFF4CC38A))
    ThemeOption.AMBER -> dark(Color(0xFFF0A647))
    ThemeOption.PAPER -> SentinelColors(
        isLight = true,
        background = Color(0xFFF3F4F6),
        surface = Color(0xFFFFFFFF),
        surfaceRaised = Color(0xFFF1F3F5),
        border = Color(0xFFE1E4E8),
        borderStrong = Color(0xFFCBD0D6),
        textPrimary = Color(0xFF15171A),
        textSecondary = Color(0xFF4A5058),
        textMuted = Color(0xFF656C75),
        accent = Color(0xFF2563EB),
        onAccent = Color(0xFFFFFFFF),
        positive = Color(0xFF15803D),
        warning = Color(0xFFB45309),
        critical = Color(0xFFDC2626),
    )
}
