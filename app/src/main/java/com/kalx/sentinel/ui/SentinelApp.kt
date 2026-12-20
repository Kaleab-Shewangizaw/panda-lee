package com.kalx.sentinel.ui

import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.di.LocalAppContainer
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.model.BackdropOption
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.ui.components.OverlaySheet
import com.kalx.sentinel.ui.home.FocusEditor
import com.kalx.sentinel.ui.workspace.WorkspaceScreen
import com.kalx.sentinel.ui.home.HomeViewModel
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.Overlay
import com.kalx.sentinel.ui.navigation.NotificationReason
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.DialogCard
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.palette.CommandPalette
import com.kalx.sentinel.ui.settings.SettingsScreen
import com.kalx.sentinel.ui.toolbox.ToolboxScreen
import com.kalx.sentinel.ui.theme.SentinelTheme

/** Root: background → workspace pages → layers (tools, settings, editors, palette). */
@Composable
fun SentinelApp(navigator: LauncherViewModel, systemActions: SystemActions) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()

    SentinelTheme(settings) {
        WindowChrome(settings)
        // Always enabled: closes the top layer; on the bare workspace it does nothing.
        BackHandler { navigator.back() }

        val c = SentinelTheme.colors
        Box(
            Modifier
                .fillMaxSize()
                // Solid background; over the wallpaper, a strong scrim keeps text legible.
                .background(if (settings.backdrop == BackdropOption.WALLPAPER) c.background.copy(alpha = 0.84f) else c.background),
        ) {
            if (settings.backdrop == BackdropOption.AMBIENT) {
                val hour by com.kalx.sentinel.ui.components.rememberHour()
                com.kalx.sentinel.ui.components.AmbientBackground(c, hour, animate = !settings.reduceMotion, modifier = Modifier.fillMaxSize())
            }
            WorkspaceScreen(
                navigator = navigator,
                systemActions = systemActions,
                modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
            )
            OverlaySheet(navigator.overlay == Overlay.TOOLBOX, navigator::closeOverlay) { ToolboxScreen(navigator, systemActions) }
            OverlaySheet(navigator.overlay == Overlay.SETTINGS, navigator::closeOverlay) { SettingsScreen(navigator, systemActions) }
            FocusEditor(containerViewModel { HomeViewModel(it) })
            navigator.notificationPrompt?.let { reason -> NotificationExplainer(reason, navigator, systemActions) }
            CommandPalette(navigator, systemActions, promptOf(settings.userName))
            com.kalx.sentinel.ui.voice.VoiceOverlay(navigator, systemActions)
        }
    }
}

/** Shell-style prompt, e.g. "kaleab@sm-a155f:~$". */
fun promptOf(userName: String): String {
    val user = userName.trim().lowercase().replace(Regex("[^a-z0-9._-]+"), "").ifEmpty { "you" }
    val host = android.os.Build.MODEL.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "android" }
    return "$user@$host:~$"
}

/**
 * Window-level presentation: show the system wallpaper behind us when chosen,
 * and optionally hide the status bar. Both are supported public APIs; the
 * status bar still appears transiently with a swipe from the top edge, and the
 * notification shade cannot (and should not) be disabled by a launcher.
 */
@Composable
private fun WindowChrome(settings: LauncherSettings) {
    val window = LocalActivity.current?.window ?: return
    val colors = SentinelTheme.colors
    val bg = colors.background
    LaunchedEffect(colors.isLight) {
        // Dark status/navigation icons on the light theme.
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = colors.isLight
        controller.isAppearanceLightNavigationBars = colors.isLight
    }
    LaunchedEffect(settings.backdrop, bg) {
        if (settings.backdrop == BackdropOption.WALLPAPER) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(bg.toArgb()))
        }
    }
    LaunchedEffect(settings.hideStatusBar) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (settings.hideStatusBar) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

/** Explains why SENTINEL wants to post notifications, before Android's own prompt. */
@Composable
private fun NotificationExplainer(reason: NotificationReason, navigator: LauncherViewModel, systemActions: SystemActions) {
    val c = SentinelTheme.colors
    DialogCard(navigator::dismissNotificationPrompt, Modifier.width(420.dp)) {
        Column {
            SText(reason.title, style = SentinelTheme.type.title, color = c.textPrimary)
            Spacer(Modifier.height(4.dp))
            SText(reason.message, style = SentinelTheme.type.body, color = c.textSecondary)
            Spacer(Modifier.height(4.dp))
            SText("You can change this any time in Android settings.", style = SentinelTheme.type.caption, color = c.textMuted)
            Spacer(Modifier.height(16.dp))
            Row {
                Spacer(Modifier.weight(1f))
                PillButton("Not now", navigator::dismissNotificationPrompt, style = ButtonStyle.QUIET)
                Spacer(Modifier.width(8.dp))
                PillButton("Allow notifications", {
                    navigator.dismissNotificationPrompt()
                    systemActions.requestNotifications()
                }, style = ButtonStyle.ACCENT)
            }
        }
    }
}
