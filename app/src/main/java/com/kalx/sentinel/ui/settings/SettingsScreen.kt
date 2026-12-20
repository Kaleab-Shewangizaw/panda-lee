package com.kalx.sentinel.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.BuildConfig
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.Format
import com.kalx.sentinel.domain.model.BackdropOption
import com.kalx.sentinel.domain.model.ClockFormat
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.model.TextScale
import com.kalx.sentinel.domain.model.ThemeOption
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.CardShape
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.ProgressLine
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.SegmentedTabs
import com.kalx.sentinel.ui.components.SettingToggle
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.WorkspacePage
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.theme.SentinelTheme
import com.kalx.sentinel.ui.theme.sentinelColors

@Composable
fun SettingsScreen(navigator: LauncherViewModel, systemActions: SystemActions) {
    val vm = containerViewModel { SettingsViewModel(it) }
    val s by vm.settings.collectAsStateWithLifecycle()
    val c = SentinelTheme.colors
    LaunchedEffect(Unit) { vm.refreshDevice() }

    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp).imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SText("Settings", style = SentinelTheme.type.display)
                SText("Changes apply instantly and are saved on this device.", style = SentinelTheme.type.caption, color = c.textMuted)
            }
            GlassIconButton(Icons.Close, "Close settings", navigator::closeOverlay)
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(300.dp),
            verticalItemSpacing = 14.dp,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { ThemeCard(s.theme, vm::setTheme) }
            item { BackdropCard(s.backdrop, vm::setBackdrop) }
            item { PermissionsCard(navigator, systemActions) }
            item { ProfileCard(vm) }
            item {
                SettingsCard("Priority apps") {
                    SText("${s.priorityApps.size} of ${LauncherSettings.MAX_PRIORITY} pinned to your workspace.", style = SentinelTheme.type.body, color = c.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Choose apps", { navigator.goTo(WorkspacePage.APPS) }, icon = Icons.Apps, style = ButtonStyle.ACCENT)
                        PillButton("Arrange", { navigator.closeOverlay(); navigator.changeEditMode(true) }, icon = Icons.Edit)
                    }
                }
            }
            item {
                SettingsCard("Clock") {
                    SegmentedTabs(ClockFormat.entries, s.clockFormat, vm::setClockFormat) { f, sel ->
                        SText(
                            when (f) { ClockFormat.SYSTEM -> "Auto"; ClockFormat.H24 -> "24-hour"; ClockFormat.H12 -> "12-hour" },
                            style = SentinelTheme.type.caption, color = if (sel) c.textPrimary else c.textMuted,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    SettingToggle("Show seconds", s.showSeconds, vm::setShowSeconds, "Updates every second while visible")
                }
            }
            item {
                SettingsCard("Voice") {
                    SettingToggle("Spoken replies", s.voiceReplies, vm::setVoiceReplies, "SENTINEL answers out loud with your phone's text-to-speech")
                    Spacer(Modifier.height(8.dp))
                    PillButton("Open voice", { navigator.closeOverlay(); navigator.openVoice() }, icon = com.kalx.sentinel.ui.components.Icons.Mic)
                }
            }
            item {
                SettingsCard("Display") {
                    SettingToggle("Hide status bar", s.hideStatusBar, vm::setHideStatusBar, "Swipe down from the top edge to reveal it")
                }
            }
            item {
                SettingsCard("Launcher") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (navigator.isDefaultHome) c.positive else c.warning))
                        Spacer(Modifier.width(8.dp))
                        SText(
                            if (navigator.isDefaultHome) "SENTINEL is your home app" else "SENTINEL is not your home app yet",
                            style = SentinelTheme.type.body, color = c.textPrimary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!navigator.isDefaultHome) PillButton("Set as home", systemActions::requestDefaultHome, style = ButtonStyle.ACCENT)
                        PillButton("Home app settings", systemActions::openHomeSettings)
                    }
                }
            }
            item {
                SettingsCard("Accessibility") {
                    SText("Text size", style = SentinelTheme.type.body, color = c.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    SegmentedTabs(TextScale.entries, s.textScale, vm::setTextScale) { o, sel ->
                        SText(o.displayName, style = SentinelTheme.type.caption, color = if (sel) c.textPrimary else c.textMuted)
                    }
                    SText("Applied on top of Android's font size.", style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                    SettingToggle("High contrast", s.highContrast, vm::setHighContrast, "Brighter text and more solid surfaces")
                    SettingToggle("Reduce motion", s.reduceMotion, vm::setReduceMotion, "No entrance, slide or blink animations")
                    Spacer(Modifier.height(4.dp))
                    SText(
                        "TalkBack: priority apps offer Move earlier / Move later / Remove actions, so arranging never needs dragging. " +
                            "Pages have Previous / Next buttons beside the page dots. " +
                            "Hardware keyboard: Ctrl+K opens the command palette, Page Up / Page Down change pages, typing starts a search.",
                        style = SentinelTheme.type.caption, color = c.textMuted,
                    )
                }
            }
            item { DeviceCard(vm) }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().glass(SentinelTheme.colors, CardShape).padding(16.dp)) {
        SectionLabel(title)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun ThemeCard(selected: ThemeOption, onSelect: (ThemeOption) -> Unit) {
    val c = SentinelTheme.colors
    SettingsCard("Theme") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeOption.entries.forEach { option ->
                val tc = sentinelColors(option)
                val isSel = option == selected
                Column(
                    Modifier.weight(1f).clip(CardShape).selectable(isSel, role = Role.RadioButton) { onSelect(option) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // A miniature of the theme: background, a surface, a line of text and the accent.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(ControlShape)
                            .background(tc.background)
                            .border(if (isSel) 2.dp else 1.dp, if (isSel) c.accent else c.border, ControlShape)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(0.7f).height(5.dp).clip(RoundedCornerShape(2.dp)).background(tc.textPrimary))
                        Box(Modifier.fillMaxWidth(0.45f).height(5.dp).clip(RoundedCornerShape(2.dp)).background(tc.textMuted))
                        Box(Modifier.fillMaxWidth(0.3f).height(5.dp).clip(RoundedCornerShape(2.dp)).background(tc.accent))
                    }
                    Spacer(Modifier.height(6.dp))
                    SText(option.displayName, style = SentinelTheme.type.caption, color = if (isSel) c.textPrimary else c.textMuted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun BackdropCard(selected: BackdropOption, onSelect: (BackdropOption) -> Unit) {
    val c = SentinelTheme.colors
    SettingsCard("Background") {
        SegmentedTabs(BackdropOption.entries, selected, onSelect) { o, sel ->
            SText(o.displayName, style = SentinelTheme.type.caption, color = if (sel) c.textPrimary else c.textMuted)
        }
        Spacer(Modifier.height(8.dp))
        SText(
            when (selected) {
                BackdropOption.AMBIENT -> "Soft light that drifts slowly and changes colour through the day: blue by day, warm at dusk, deep at night. Holds still with Reduce motion."
                BackdropOption.WALLPAPER -> "Your Android wallpaper, under a strong tint so text stays readable."
                BackdropOption.SOLID -> "A solid colour from the theme."
            },
            style = SentinelTheme.type.caption, color = c.textMuted,
        )
    }
}

@Composable
private fun PermissionsCard(navigator: LauncherViewModel, systemActions: SystemActions) {
    val c = SentinelTheme.colors
    val p = navigator.permissions
    SettingsCard("Permissions") {
        SText(
            "Each is optional and only used for the feature named. Nothing is sent off this phone.",
            style = SentinelTheme.type.caption, color = c.textMuted,
        )
        Spacer(Modifier.height(8.dp))
        PermissionRow("Notifications", "Focus timer and limit alerts", p.notifications, systemActions::requestNotifications)
        PermissionRow("Usage access", "Screen time, limits, Activity page", p.usageAccess, systemActions::openUsageAccess)
        PermissionRow("Precise alerts", "On-time limit notifications", p.exactAlarms, systemActions::requestExactAlarms)
        PermissionRow("Microphone", "Voice commands, only while the orb listens", p.microphone) { systemActions.requestMicrophone {} }
    }
}

@Composable
private fun PermissionRow(title: String, use: String, granted: Boolean, onChange: () -> Unit) {
    val c = SentinelTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            SText(title, style = SentinelTheme.type.body, color = c.textPrimary, maxLines = 1)
            SText(use, style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
        }
        if (granted) {
            SText("Allowed", style = SentinelTheme.type.caption, color = c.positive)
        } else {
            PillButton("Allow", onChange)
        }
    }
}

@Composable
private fun ProfileCard(vm: SettingsViewModel) {
    val c = SentinelTheme.colors
    SettingsCard("Profile") {
        SText("Your name, used in the greeting", style = SentinelTheme.type.caption, color = c.textMuted)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            state = vm.nameField,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = SentinelTheme.type.body.copy(color = c.textPrimary),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            decorator = { inner ->
                Box(Modifier.fillMaxWidth().glass(c, ControlShape, strong = true).padding(horizontal = 14.dp, vertical = 12.dp)) {
                    if (vm.nameField.text.isEmpty()) SText("Add your name", style = SentinelTheme.type.body, color = c.textMuted)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun DeviceCard(vm: SettingsViewModel) {
    val c = SentinelTheme.colors
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val d = vm.device
    SettingsCard("This device") {
        Row2("Model", "${d.manufacturer.lowercase().replaceFirstChar { it.uppercase() }} ${d.model}")
        Row2("Android", "${d.androidRelease} · API ${d.sdkInt}")
        d.socModel?.let { Row2("Chipset", it) }
        Row2("Processor cores", d.cpuCores.toString())
        snap?.let { sn ->
            val memUsed = sn.memTotalBytes - sn.memAvailBytes
            Spacer(Modifier.height(8.dp))
            Row2("Memory", "${Format.bytes(memUsed)} of ${Format.bytes(sn.memTotalBytes)}")
            ProgressLine(memUsed.toFloat() / sn.memTotalBytes.coerceAtLeast(1))
            Spacer(Modifier.height(8.dp))
            val used = sn.storageTotalBytes - sn.storageFreeBytes
            Row2("Storage", "${Format.bytes(used)} of ${Format.bytes(sn.storageTotalBytes)}")
            ProgressLine(used.toFloat() / sn.storageTotalBytes.coerceAtLeast(1))
            Spacer(Modifier.height(8.dp))
            Row2("SENTINEL memory", Format.bytes(sn.selfPssKb * 1024L))
            Row2("Uptime", Format.uptime(sn.uptimeMillis))
        }
        Spacer(Modifier.height(8.dp))
        SText("SENTINEL ${BuildConfig.VERSION_NAME} · Inter & JetBrains Mono (SIL OFL)", style = SentinelTheme.type.caption, color = c.textMuted)
    }
}

@Composable
private fun Row2(label: String, value: String) {
    val c = SentinelTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        SText(label, style = SentinelTheme.type.caption, color = c.textMuted, modifier = Modifier.weight(1f))
        SText(value, style = SentinelTheme.type.caption, color = c.textPrimary, maxLines = 1)
    }
}
