package com.kalx.sentinel.ui.palette

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.tools.Command
import com.kalx.sentinel.domain.tools.CommandParser
import com.kalx.sentinel.domain.tools.NumberFormat
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.applications.rememberAppActions
import com.kalx.sentinel.ui.components.AppIcon
import com.kalx.sentinel.ui.components.DialogCard
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillShape
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.copyToClipboard
import com.kalx.sentinel.ui.components.toast
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.go
import com.kalx.sentinel.ui.navigation.NotificationReason
import com.kalx.sentinel.ui.theme.SentinelTheme

/**
 * The command palette: a terminal-style prompt over the workspace.
 * Type an app name to launch it, a command (`timer 25`, `uuid`, `dev`), or
 * arithmetic (`0xFF & 0b1010`). ↑/↓ select, Enter runs, Esc closes.
 */
@Composable
fun CommandPalette(navigator: LauncherViewModel, systemActions: SystemActions, prompt: String) {
    val reduce = SentinelTheme.reduceMotion
    AnimatedVisibility(
        navigator.paletteOpen,
        enter = fadeIn(tween(if (reduce) 0 else 160)),
        exit = fadeOut(tween(if (reduce) 0 else 120)),
    ) {
        PaletteContent(navigator, systemActions, prompt)
    }
}

@Composable
private fun PaletteContent(navigator: LauncherViewModel, systemActions: SystemActions, prompt: String) {
    val vm = containerViewModel { PaletteViewModel(it) }
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val context = LocalContext.current
    val actions = rememberAppActions()
    val results by vm.results.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        vm.reset(navigator.paletteSeed)
        focus.requestFocus()
    }
    LaunchedEffect(results) { if (vm.selected >= results.size) vm.selected = 0 }
    LaunchedEffect(vm.selected) { if (results.isNotEmpty()) listState.animateScrollToItem(vm.selected) }

    fun run(item: PaletteItem?) {
        when (item) {
            null -> Unit
            is PaletteItem.App -> {
                navigator.closePalette()
                actions.launch(item.entry, null)
            }
            is PaletteItem.Cmd -> when (val cmd = item.command) {
                is Command.Calculate -> {
                    context.copyToClipboard("result", resultText(cmd))
                    navigator.closePalette()
                }
                is Command.Invalid -> Unit
                is Command.StartTimer -> {
                    vm.startTimer(cmd.minutes)
                    context.toast("Focus timer · ${cmd.minutes} min")
                    navigator.closePalette()
                    navigator.askNotifications(NotificationReason.TIMER)
                }
                is Command.AddTask -> {
                    vm.addTask(cmd.title)
                    context.toast("Added to today's tasks")
                    navigator.closePalette()
                }
                is Command.AddNote -> {
                    vm.addNote(cmd.text)
                    context.toast("Added to scratchpad")
                    navigator.closePalette()
                }
                is Command.SetFocus -> {
                    vm.setFocus(cmd.text)
                    navigator.closePalette()
                }
                is Command.Copy -> {
                    context.copyToClipboard(cmd.title, cmd.value, sensitive = cmd.title.contains("token"))
                    navigator.closePalette()
                }
                is Command.Open -> {
                    navigator.closePalette()
                    navigator.go(cmd.destination, systemActions)
                }
                is Command.SetTheme -> vm.setTheme(cmd.theme)
                is Command.Suggest -> {
                    if (cmd.spec.takesArgument) {
                        vm.fill(if (cmd.spec.keyword == "=") "= " else cmd.spec.keyword + " ")
                    } else {
                        // Run argument-less commands directly.
                        val direct = CommandParser.parse(cmd.spec.keyword).firstOrNull()
                        if (direct is Command.Help) vm.fill("help") else if (direct != null) run(PaletteItem.Cmd(direct))
                    }
                }
                Command.Help -> vm.fill("help")
            }
        }
    }

    DialogCard(
        onDismiss = navigator::closePalette,
        alignment = Alignment.TopCenter,
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
    ) {
        Column {
            // prompt line
            Row(verticalAlignment = Alignment.CenterVertically) {
                SText(prompt, style = t.code, color = c.primary, maxLines = 1, modifier = Modifier.semantics { contentDescription = "Command prompt" })
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    state = vm.query,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = t.code.copy(color = c.textPrimary, fontSize = t.code.fontSize * 1.15f),
                    cursorBrush = SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    onKeyboardAction = { run(results.getOrNull(vm.selected)) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus)
                        .semantics { contentDescription = "Search apps or type a command" }
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (e.key) {
                                Key.DirectionDown -> { vm.move(1); true }
                                Key.DirectionUp -> { vm.move(-1); true }
                                Key.Enter, Key.NumPadEnter -> { run(results.getOrNull(vm.selected)); true }
                                Key.Escape -> { navigator.closePalette(); true }
                                Key.Tab -> {
                                    (results.getOrNull(vm.selected) as? PaletteItem.Cmd)?.command?.let { cmd ->
                                        if (cmd is Command.Suggest) vm.fill(cmd.spec.keyword + if (cmd.spec.takesArgument) " " else "")
                                    }
                                    true
                                }
                                else -> false
                            }
                        },
                    decorator = { inner ->
                        Box {
                            if (vm.query.text.isEmpty()) {
                                SText("app, command or 0x2A * 2…", style = t.code.copy(fontSize = t.code.fontSize * 1.15f), color = c.textMuted, maxLines = 1)
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(8.dp))
                GlassIconButton(Icons.Close, "Close command palette", navigator::closePalette, size = 36.dp, tint = c.textSecondary)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.edgeShade))
            Spacer(Modifier.height(6.dp))
            // Shrinks (and scrolls) when the keyboard leaves little room, so the prompt stays visible.
            LazyColumn(state = listState, modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp)) {
                itemsIndexed(results, key = { i, item -> keyOf(i, item) }) { index, item ->
                    ResultRow(item, index == vm.selected) { vm.selected = index; run(item) }
                }
            }
            if (results.isEmpty()) {
                SText("No matches. Type help to see commands.", style = t.caption, color = c.textMuted, modifier = Modifier.padding(8.dp))
            }
            if (!WindowInsets.isImeVisible) {
                Spacer(Modifier.height(6.dp))
                SText("↑↓ select · enter run · tab complete · help lists commands", style = t.caption, color = c.textMuted, maxLines = 1)
            }
        }
    }
}

private fun keyOf(i: Int, item: PaletteItem): String = when (item) {
    is PaletteItem.App -> "app:" + item.entry.key.flatten()
    is PaletteItem.Cmd -> "cmd:$i:" + item.command::class.simpleName
}

private fun resultText(cmd: Command.Calculate): String {
    val int = cmd.result.integer
    return when {
        int == null -> NumberFormat.decimal(cmd.result.num)
        cmd.preferBase == 16 -> NumberFormat.hex(int)
        cmd.preferBase == 2 -> "0b" + java.lang.Long.toBinaryString(int)
        cmd.preferBase == 8 -> NumberFormat.octal(int)
        else -> NumberFormat.decimal(cmd.result.num)
    }
}

private data class RowContent(val icon: ImageVector, val title: String, val subtitle: String, val action: String, val mono: Boolean)

private fun describe(cmd: Command): RowContent = when (cmd) {
    is Command.Calculate -> {
        val int = cmd.result.integer
        val sub = if (int != null) "dec ${NumberFormat.grouped(int)} · ${NumberFormat.hex(int)} · ${NumberFormat.octal(int)}" else "= ${cmd.expression}"
        RowContent(Icons.Calculator, resultText(cmd), sub, "copy", true)
    }
    is Command.Invalid -> RowContent(Icons.Info, cmd.message, "Check the input", "", false)
    is Command.StartTimer -> RowContent(Icons.Timer, "Start a ${cmd.minutes}-minute focus timer", "Notifies you when it ends", "run", false)
    is Command.AddTask -> RowContent(Icons.Check, cmd.title, "Add to today's tasks", "add", false)
    is Command.AddNote -> RowContent(Icons.Note, cmd.text, "Append to scratchpad", "add", false)
    is Command.SetFocus -> RowContent(Icons.Sparkle, cmd.text, "Set as today's objective", "set", false)
    is Command.Copy -> RowContent(Icons.Copy, cmd.value, "Copy ${cmd.title}", "copy", true)
    is Command.Open -> RowContent(Icons.Open, cmd.destination.label, "Open", "open", false)
    is Command.SetTheme -> RowContent(Icons.Palette, "Theme: ${cmd.theme.displayName}", "Applies instantly", "apply", false)
    is Command.Suggest -> RowContent(Icons.Prompt, cmd.spec.usage, cmd.spec.description, "", true)
    Command.Help -> RowContent(Icons.Info, "help", "List every command", "", true)
}

@Composable
private fun ResultRow(item: PaletteItem, selected: Boolean, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.background(c.dimPrimary).border(1.dp, c.primary.copy(alpha = 0.35f), shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (item) {
            is PaletteItem.App -> {
                AppIcon(item.entry, 30.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SText(item.entry.label, style = t.body, color = c.textPrimary, maxLines = 1)
                    SText("App" + if (item.entry.isWorkProfile) " · work" else "", style = t.caption, color = c.textMuted, maxLines = 1)
                }
                Trailing("open", selected)
            }
            is PaletteItem.Cmd -> {
                val r = describe(item.command)
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(c.glassStrong), contentAlignment = Alignment.Center) {
                    Icon(r.icon, null, if (item.command is Command.Invalid) c.warning else c.primary, size = 17.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SText(r.title, style = if (r.mono) t.code else t.body, color = c.textPrimary, maxLines = 1)
                    SText(r.subtitle, style = t.caption, color = c.textMuted, maxLines = 1)
                }
                if (r.action.isNotEmpty()) Trailing(r.action, selected)
            }
        }
    }
}

@Composable
private fun Trailing(text: String, selected: Boolean) {
    val c = SentinelTheme.colors
    SText(
        if (selected) "$text ↵" else text,
        style = SentinelTheme.type.code.copy(fontSize = SentinelTheme.type.caption.fontSize),
        color = if (selected) c.primary else c.textMuted,
        modifier = Modifier.padding(start = 8.dp).clip(PillShape).padding(horizontal = 6.dp, vertical = 2.dp),
        maxLines = 1,
    )
}
