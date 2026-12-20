package com.kalx.sentinel.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.domain.tools.EvalResult
import com.kalx.sentinel.domain.tools.NumberFormat
import com.kalx.sentinel.ui.components.CardShape
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.copyToClipboard
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.components.pressScale
import com.kalx.sentinel.ui.theme.SentinelTheme

private enum class KeyKind { DIGIT, HEX, OP, FN, EQUALS }

private data class CalcKey(val label: String, val insert: String, val kind: KeyKind, val spoken: String = label)

private val keypad: List<List<CalcKey>> = listOf(
    listOf(
        CalcKey("A", "A", KeyKind.HEX), CalcKey("B", "B", KeyKind.HEX), CalcKey("C", "C", KeyKind.HEX),
        CalcKey("(", "(", KeyKind.OP, "open bracket"), CalcKey(")", ")", KeyKind.OP, "close bracket"), CalcKey("⌫", "", KeyKind.FN, "backspace"),
    ),
    listOf(
        CalcKey("D", "D", KeyKind.HEX), CalcKey("E", "E", KeyKind.HEX), CalcKey("F", "F", KeyKind.HEX),
        CalcKey("<<", " << ", KeyKind.OP, "shift left"), CalcKey(">>", " >> ", KeyKind.OP, "shift right"), CalcKey("AC", "", KeyKind.FN, "clear"),
    ),
    listOf(
        CalcKey("7", "7", KeyKind.DIGIT), CalcKey("8", "8", KeyKind.DIGIT), CalcKey("9", "9", KeyKind.DIGIT),
        CalcKey("&", " & ", KeyKind.OP, "and"), CalcKey("|", " | ", KeyKind.OP, "or"), CalcKey("^", " ^ ", KeyKind.OP, "xor"),
    ),
    listOf(
        CalcKey("4", "4", KeyKind.DIGIT), CalcKey("5", "5", KeyKind.DIGIT), CalcKey("6", "6", KeyKind.DIGIT),
        CalcKey("×", " * ", KeyKind.OP, "times"), CalcKey("÷", " / ", KeyKind.OP, "divided by"), CalcKey("%", " % ", KeyKind.OP, "modulo"),
    ),
    listOf(
        CalcKey("1", "1", KeyKind.DIGIT), CalcKey("2", "2", KeyKind.DIGIT), CalcKey("3", "3", KeyKind.DIGIT),
        CalcKey("+", " + ", KeyKind.OP, "plus"), CalcKey("−", " - ", KeyKind.OP, "minus"), CalcKey("~", "~", KeyKind.OP, "bitwise not"),
    ),
    listOf(
        CalcKey("0x", "0x", KeyKind.FN, "hex prefix"), CalcKey("0", "0", KeyKind.DIGIT), CalcKey(".", ".", KeyKind.DIGIT, "point"),
        CalcKey("0b", "0b", KeyKind.FN, "binary prefix"), CalcKey("xʸ", " ** ", KeyKind.OP, "power"), CalcKey("=", "", KeyKind.EQUALS, "equals"),
    ),
)

@Composable
internal fun CalculatorTool(vm: ToolboxViewModel) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val context = LocalContext.current
    val preview = vm.calcPreview

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // display + base readouts
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Column(
                Modifier.fillMaxWidth().glass(c, CardShape, elevation = 0.dp, strong = true).padding(16.dp),
                horizontalAlignment = Alignment.End,
            ) {
                SText(
                    vm.calcInput.ifEmpty { "0" },
                    style = t.code.copy(fontSize = t.code.fontSize * 1.3f),
                    color = if (vm.calcInput.isEmpty()) c.textMuted else c.textSecondary,
                    maxLines = 2, textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Expression ${vm.calcInput.ifEmpty { "empty" }}" },
                )
                Spacer(Modifier.height(6.dp))
                val (text, color) = when (preview) {
                    null -> "" to c.textMuted
                    is EvalResult.Value -> ("= " + NumberFormat.decimal(preview.num)) to c.textPrimary
                    is EvalResult.Error -> preview.message to c.warning
                }
                SText(
                    text, style = t.number.copy(fontSize = t.number.fontSize * 1.35f), color = color, maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.height(10.dp))
            val int = (preview as? EvalResult.Value)?.integer
            ToolCard("Bases · tap to copy", Modifier.fillMaxWidth()) {
                KeyValue("DEC", int?.let { NumberFormat.grouped(it) } ?: "—", copyable = int != null)
                KeyValue("HEX", int?.let { NumberFormat.hex(it) } ?: "—", copyable = int != null)
                KeyValue("OCT", int?.let { NumberFormat.octal(it) } ?: "—", copyable = int != null)
                KeyValue("BIN", int?.let { NumberFormat.binary(it) } ?: "—", copyable = int != null)
            }
            if (vm.calcHistory.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                vm.calcHistory.take(2).forEach { (expr, out) ->
                    SText(
                        "$expr = $out", style = t.caption, color = c.textMuted, maxLines = 1,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = "Reuse expression") { vm.calcRecall(expr) }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
            }
        }
        // keypad
        Column(Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            keypad.forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { key ->
                        KeypadButton(key, Modifier.weight(1f).fillMaxHeight()) {
                            when {
                                key.kind == KeyKind.EQUALS -> vm.calcEquals()
                                key.label == "⌫" -> vm.calcBackspace()
                                key.label == "AC" -> vm.calcClear()
                                else -> vm.calcAppend(key.insert)
                            }
                        }
                    }
                }
            }
            // Always laid out (just hidden) so the keypad never shifts under the finger.
            val r = preview as? EvalResult.Value
            Row(
                Modifier.fillMaxWidth().alpha(if (r != null) 1f else 0f)
                    .then(if (r == null) Modifier.clearAndSetSemantics { } else Modifier).clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = r != null, onClickLabel = "Copy result") {
                        r?.let { context.copyToClipboard("result", NumberFormat.decimal(it.num)) }
                    }
                    .padding(4.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Copy, null, c.textMuted, size = 14.dp)
                SText("  copy result", style = t.caption, color = c.textMuted)
            }
        }
    }
}

@Composable
private fun KeypadButton(key: CalcKey, modifier: Modifier, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    val bg = when (key.kind) {
        KeyKind.EQUALS -> Modifier.clip(shape).background(c.accentBrush)
        KeyKind.OP -> Modifier.glass(c, shape, elevation = 0.dp, tint = c.primary.copy(alpha = 0.08f))
        else -> Modifier.glass(c, shape, elevation = 0.dp, strong = key.kind == KeyKind.DIGIT)
    }
    val fg = when (key.kind) {
        KeyKind.EQUALS -> c.onAccent
        KeyKind.OP -> c.primary
        KeyKind.HEX -> c.secondary
        KeyKind.FN -> c.textSecondary
        KeyKind.DIGIT -> c.textPrimary
    }
    Box(
        modifier
            .pressScale(source, 0.92f)
            .then(bg)
            .clickable(source, androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = key.spoken },
        contentAlignment = Alignment.Center,
    ) {
        SText(key.label, style = t.code.copy(fontSize = t.code.fontSize * 1.1f), color = fg, maxLines = 1)
    }
}
