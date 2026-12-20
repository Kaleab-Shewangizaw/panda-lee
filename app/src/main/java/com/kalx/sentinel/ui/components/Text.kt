package com.kalx.sentinel.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.kalx.sentinel.ui.theme.SentinelTheme

/** Text primitive (the app doesn't depend on Material). */
@Composable
fun SText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = SentinelTheme.type.body,
    color: Color = SentinelTheme.colors.textPrimary,
    brush: Brush? = null,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
) {
    var s = if (brush != null) style.copy(brush = brush) else style.copy(color = color)
    if (textAlign != null) s = s.copy(textAlign = textAlign)
    BasicText(text = text, modifier = modifier, style = s, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

/**
 * Copies [text] to the clipboard. Android 13+ shows its own confirmation, so
 * the toast is only for older versions. Hashes/tokens are flagged sensitive so
 * the system preview doesn't display them.
 */
fun Context.copyToClipboard(label: String, text: String, sensitive: Boolean = false) {
    val cm = getSystemService(android.content.ClipboardManager::class.java) ?: return
    val clip = android.content.ClipData.newPlainText(label, text)
    if (sensitive && android.os.Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
    if (android.os.Build.VERSION.SDK_INT < 33) toast("Copied $label")
}
