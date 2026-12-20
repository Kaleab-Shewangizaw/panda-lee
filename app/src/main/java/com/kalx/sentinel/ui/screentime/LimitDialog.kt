package com.kalx.sentinel.ui.screentime

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.usage.formatDuration
import com.kalx.sentinel.ui.components.Callout
import com.kalx.sentinel.ui.components.ChoiceDialog
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.theme.SentinelTheme

/** Minutes → "30 min" / "1h 30m"; 0 → "No limit". */
fun limitLabel(minutes: Int): String {
    if (minutes <= 0) return "No limit"
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
}

/** Choose a daily limit for one app. Explains what a limit does and what it can't do. */
@Composable
fun LimitDialog(
    appLabel: String,
    currentMinutes: Int,
    usedMs: Long?,
    hasAccess: Boolean,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    onGrantAccess: () -> Unit,
) {
    val c = SentinelTheme.colors
    ChoiceDialog(
        title = "Daily limit · $appLabel",
        options = listOf(0) + LauncherSettings.LimitChoices,
        selected = currentMinutes,
        label = ::limitLabel,
        onSelect = onSelect,
        onDismiss = onDismiss,
        message = (if (usedMs != null) "Used today: ${formatDuration(usedMs).replace("<1m", "under a minute")}. " else "") +
            "You'll get a notification when today's use reaches the limit. Limits reset at midnight.",
        footer = {
            Column {
                Spacer(Modifier.height(Space.md))
                if (!hasAccess) {
                    Callout(
                        Icons.Info, "Needs Usage access",
                        "To measure how long you use $appLabel, SENTINEL needs Usage access. The data stays on this phone.",
                        action = "Open Usage access", onAction = onGrantAccess, tone = c.warning,
                    )
                } else {
                    SText(
                        "SENTINEL can remind you but can't block apps. Blocking would need Accessibility or device-owner control, which a home screen shouldn't take.",
                        style = SentinelTheme.type.caption, color = c.textMuted,
                    )
                }
            }
        },
    )
}
