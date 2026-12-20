package com.kalx.sentinel.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.DialogCard
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.SectionLabel
import com.kalx.sentinel.ui.components.glass
import com.kalx.sentinel.ui.theme.SentinelTheme

/**
 * Editing today's focus happens in a card pinned to the top of the screen, so
 * the landscape keyboard never squeezes the workspace layout underneath.
 */
@Composable
fun FocusEditor(vm: HomeViewModel) {
    if (!vm.editingFocus) return
    val c = SentinelTheme.colors
    val focus = remember { FocusRequester() }
    BackHandler(onBack = vm::commitFocus)
    LaunchedEffect(Unit) { focus.requestFocus() }

    DialogCard(onDismiss = vm::commitFocus, modifier = Modifier.width(520.dp), alignment = Alignment.TopCenter) {
        Column {
            SectionLabel("Today's objective")
            Spacer(Modifier.height(4.dp))
            SText("The one thing that would make today a success.", style = SentinelTheme.type.caption, color = c.textMuted)
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                state = vm.focusField,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = SentinelTheme.type.title.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                onKeyboardAction = { vm.commitFocus() },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorator = { inner ->
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth().glass(c, com.kalx.sentinel.ui.components.ControlShape, strong = true).padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        if (vm.focusField.text.isEmpty()) SText("e.g. Finish the project proposal", style = SentinelTheme.type.title, color = c.textMuted)
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton("Clear", { vm.focusField.clearText(); vm.commitFocus() }, style = ButtonStyle.QUIET)
                Spacer(Modifier.weight(1f))
                PillButton("Save", vm::commitFocus, icon = Icons.Check, style = ButtonStyle.ACCENT)
            }
        }
    }
}
