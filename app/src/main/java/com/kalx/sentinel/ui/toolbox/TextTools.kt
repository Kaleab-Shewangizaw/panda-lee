package com.kalx.sentinel.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.tools.Codec
import com.kalx.sentinel.domain.tools.CodecOp
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.CardShape
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.PillShape
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.copyToClipboard
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.theme.SentinelTheme

// ---------------------------------------------------------------- scratchpad

@Composable
internal fun ScratchpadTool(vm: ToolboxViewModel) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.reloadScratch() }
    val stats by remember {
        derivedStateOf {
            val s = vm.scratch.text
            val lines = if (s.isEmpty()) 0 else s.count { it == '\n' } + 1
            "$lines ${if (lines == 1) "line" else "lines"} · ${s.length} / ${LauncherSettings.MAX_SCRATCH} chars"
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        BasicTextField(
            state = vm.scratch,
            lineLimits = TextFieldLineLimits.MultiLine(),
            textStyle = t.code.copy(color = c.textPrimary),
            cursorBrush = SolidColor(c.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = "Scratchpad" },
            decorator = { inner ->
                Box(Modifier.fillMaxSize().glass(c, CardShape, elevation = 0.dp, strong = true).padding(16.dp)) {
                    if (vm.scratch.text.isEmpty()) {
                        SText(
                            "// snippets, commands, TODOs…\n// saved automatically on this device\n// tip: type  note <text>  in the command palette",
                            style = t.code, color = c.textMuted,
                        )
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SText(stats, style = t.caption, color = c.textMuted, modifier = Modifier.weight(1f), maxLines = 1)
            PillButton("Copy all", { context.copyToClipboard("Scratchpad", vm.scratch.text.toString()) }, icon = Icons.Copy, enabled = vm.scratch.text.isNotEmpty())
            Spacer(Modifier.width(8.dp))
            PillButton("Clear", vm::clearScratch, icon = Icons.Trash, style = ButtonStyle.DANGER, enabled = vm.scratch.text.isNotEmpty())
        }
    }
}

// ---------------------------------------------------------------- codec

@Composable
internal fun CodecTool(vm: ToolboxViewModel) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val context = LocalContext.current
    val output by remember { derivedStateOf { Codec.apply(vm.codecOp, vm.codecInput.text.toString()) } }

    Row(Modifier.fillMaxSize().imePadding(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CodecOp.entries.forEach { op ->
                    val sel = op == vm.codecOp
                    SText(
                        op.label, style = t.caption, color = if (sel) c.onAccent else c.textSecondary,
                        modifier = Modifier.clip(PillShape)
                            .then(if (sel) Modifier.background(c.accentBrush) else Modifier.glass(c, PillShape, elevation = 0.dp))
                            .selectable(sel, role = Role.RadioButton) { vm.codecOp = op }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            BasicTextField(
                state = vm.codecInput,
                lineLimits = TextFieldLineLimits.MultiLine(),
                textStyle = t.code.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                modifier = Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = "Input text" },
                decorator = { inner ->
                    Box(Modifier.fillMaxSize().glass(c, CardShape, elevation = 0.dp, strong = true).padding(14.dp)) {
                        if (vm.codecInput.text.isEmpty()) SText("input…", style = t.code, color = c.textMuted)
                        inner()
                    }
                },
            )
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard(
                "Output · ${vm.codecOp.label.lowercase()}", Modifier.weight(1f).fillMaxWidth(),
                trailing = {
                    val out = output
                    if (!out.isNullOrEmpty()) {
                        PillButton("Copy", { context.copyToClipboard(vm.codecOp.label, out) }, icon = Icons.Copy)
                    }
                },
            ) {
                val out = output
                Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    when {
                        vm.codecInput.text.isEmpty() -> SText("Type or paste on the left.", style = t.caption, color = c.textMuted)
                        out == null -> SText("Input isn't valid for ${vm.codecOp.label}.", style = t.caption, color = c.warning)
                        else -> SelectionContainer { SText(out, style = t.code, color = c.textPrimary) }
                    }
                }
            }
            ToolCard("Generate") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("UUID v4", {
                        val v = Codec.uuid()
                        vm.generated = "UUID" to v
                        context.copyToClipboard("UUID", v)
                    }, style = ButtonStyle.ACCENT)
                    PillButton("Token 128", {
                        val v = Codec.token(16)
                        vm.generated = "token" to v
                        context.copyToClipboard("token", v, sensitive = true)
                    })
                    PillButton("Token 256", {
                        val v = Codec.token(32)
                        vm.generated = "token" to v
                        context.copyToClipboard("token", v, sensitive = true)
                    })
                }
                vm.generated?.let { (label, value) ->
                    Spacer(Modifier.height(10.dp))
                    SText("copied $label", style = t.caption, color = c.positive)
                    SelectionContainer {
                        SText(value, style = t.code, color = c.textPrimary, modifier = Modifier.clip(RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
    }
}
