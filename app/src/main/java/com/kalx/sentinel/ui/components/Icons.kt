package com.kalx.sentinel.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * SENTINEL's own line-icon set: 24-unit grid, 1.8 stroke, round caps.
 * Built once, lazily. Avoids pulling in the (large) material-icons artifact.
 */
object Icons {
    private fun line(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Home by lazy { line("home", "M3.5 10.5L12 3.5l8.5 7", "M5.5 9v11h13V9", "M10 20v-5.5h4V20") }
    val Apps by lazy { line("apps", "M4 4h6.5v6.5H4z", "M13.5 4H20v6.5h-6.5z", "M4 13.5h6.5V20H4z", "M13.5 13.5H20V20h-6.5z") }
    val Settings by lazy { line("settings", "M4 7h9", "M19 7h1", "M4 17h3", "M13 17h7", "M16 4.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 1 1 0-5z", "M10 14.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 1 1 0-5z") }
    val Edit by lazy { line("edit", "M4 20h4L19 9l-4-4L4 16z", "M13 7l4 4") }
    val Plus by lazy { line("plus", "M12 5v14", "M5 12h14") }
    val Close by lazy { line("close", "M6.5 6.5l11 11", "M17.5 6.5l-11 11") }
    val Check by lazy { line("check", "M5 12.5l4.5 4.5L19 7.5") }
    val Search by lazy { line("search", "M11 4.5a6.5 6.5 0 1 1 0 13a6.5 6.5 0 1 1 0-13z", "M20 20l-4.3-4.3") }
    val Bolt by lazy { line("bolt", "M13 3L5.5 13.5h6L10.5 21 18.5 10.5h-6z") }
    val Wifi by lazy { line("wifi", "M2.5 9a14 14 0 0 1 19 0", "M5.5 12.5a9.5 9.5 0 0 1 13 0", "M8.5 16a5 5 0 0 1 7 0", "M12 19.5v0.01") }
    val Bluetooth by lazy { line("bluetooth", "M7 7.5l10 9-5 4.5V3l5 4.5-10 9") }
    val Signal by lazy { line("signal", "M5 20v-3", "M10 20v-7", "M15 20V9", "M20 20V4") }
    val Globe by lazy { line("globe", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z", "M3 12h18", "M12 3c2.5 2.5 3.5 5.5 3.5 9s-1 6.5-3.5 9c-2.5-2.5-3.5-5.5-3.5-9s1-6.5 3.5-9z") }
    val Mic by lazy { line("mic", "M12 3a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5.5 11a6.5 6.5 0 0 0 13 0", "M12 17.5V21", "M9 21h6") }
    val Timer by lazy { line("timer", "M12 5.5a7.5 7.5 0 1 1 0 15a7.5 7.5 0 1 1 0-15z", "M12 9.5V13l2.5 1.5", "M9.5 2.5h5") }
    val Calendar by lazy { line("calendar", "M4.5 6h15v14h-15z", "M4.5 10.5h15", "M8.5 3.5v4", "M15.5 3.5v4") }
    val Play by lazy { line("play", "M8 5.5v13l10.5-6.5z") }
    val Pause by lazy { line("pause", "M9 5.5v13", "M15 5.5v13") }
    val Reset by lazy { line("reset", "M4.5 12a7.5 7.5 0 1 0 2.2-5.3", "M4.5 4v4h4") }
    val Info by lazy { line("info", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z", "M12 11v5.5", "M12 7.8v0.01") }
    val Trash by lazy { line("trash", "M4 7h16", "M9.5 7V4.5h5V7", "M6.5 7l1 13h9l1-13") }
    val Sparkle by lazy { line("sparkle", "M12 3.5l1.9 5.2 5.3 1.8-5.3 1.8L12 17.5l-1.9-5.2-5.3-1.8 5.3-1.8z", "M18.5 16.5l0.8 2 2 0.8-2 0.8-0.8 2-0.8-2-2-0.8 2-0.8z") }
    val Alarm by lazy { line("alarm", "M12 6a7 7 0 1 1 0 14a7 7 0 1 1 0-14z", "M12 9.5v3.5l2 1.5", "M4 5l3-2.5", "M20 5l-3-2.5") }
    val ArrowRight by lazy { line("arrow", "M5 12h14", "M13.5 6.5L19 12l-5.5 5.5") }
    val Terminal by lazy { line("terminal", "M3.5 5h17v14h-17z", "M7 9.5l3 2.5-3 2.5", "M12.5 15h4.5") }
    val Prompt by lazy { line("prompt", "M5 7l5 5-5 5", "M12 18h7") }
    val Code by lazy { line("code", "M8.5 7.5L4 12l4.5 4.5", "M15.5 7.5L20 12l-4.5 4.5", "M13.5 5l-3 14") }
    val Copy by lazy { line("copy", "M8.5 8.5h11v11h-11z", "M15.5 8.5V4.5h-11v11h4") }
    val Note by lazy { line("note", "M5 3.5h10l4 4v13H5z", "M14.5 3.5V8h4.5", "M8.5 12.5h7", "M8.5 16h5") }
    val Calculator by lazy { line("calculator", "M5.5 3h13v18h-13z", "M8.5 6.5h7v3h-7z", "M8.5 13h0.01", "M12 13h0.01", "M15.5 13h0.01", "M8.5 17h0.01", "M12 17h0.01", "M15.5 17h0.01") }
    val Chip by lazy { line("chip", "M7 7h10v10H7z", "M10 10h4v4h-4z", "M9.5 3.5V7", "M14.5 3.5V7", "M9.5 17v3.5", "M14.5 17v3.5", "M3.5 9.5H7", "M3.5 14.5H7", "M17 9.5h3.5", "M17 14.5h3.5") }
    val Hash by lazy { line("hash", "M9.5 3.5l-2 17", "M16.5 3.5l-2 17", "M4.5 9h16", "M3.5 15h16") }
    val Clock by lazy { line("clock", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z", "M12 7.5V12l3 2") }
    val Palette by lazy { line("palette", "M12 3a9 9 0 1 0 0 18c1.2 0 1.8-.9 1.4-2-.5-1.2.3-2.5 1.6-2.5H17a4 4 0 0 0 4-4c0-5-4-9.5-9-9.5z", "M7.5 11.5h0.01", "M10 7.5h0.01", "M14.5 7.5h0.01") }
    val Tool by lazy { line("tool", "M13 11L4.5 19.5", "M15.5 3.5a5 5 0 1 0 5 5l-3 .5-2.5-2.5.5-3z") }
    val Backspace by lazy { line("backspace", "M8.5 5.5H20v13H8.5L3 12z", "M11.5 9.5l5 5", "M16.5 9.5l-5 5") }
    val Refresh by lazy { line("refresh", "M19.5 12a7.5 7.5 0 1 1-2.2-5.3", "M19.5 4v4h-4") }
    val Usb by lazy { line("usb", "M12 3v14", "M12 17a2 2 0 1 1 0 4a2 2 0 1 1 0-4z", "M12 13l-4-2.5V8", "M12 10.5l4-2V6.5", "M7 6.5h2v2H7z", "M15 4.5h2v2h-2z", "M10.5 4.5L12 3l1.5 1.5") }
    val ChevronDown by lazy { line("chevron-down", "M6.5 9.5L12 15l5.5-5.5") }
    val ChevronUp by lazy { line("chevron-up", "M6.5 14.5L12 9l5.5 5.5") }
    val Hourglass by lazy { line("hourglass", "M6.5 3h11", "M6.5 21h11", "M7.5 3c0 5 9 6 9 9s-9 4-9 9", "M16.5 3c0 5-9 6-9 9s9 4 9 9") }
    val Activity by lazy { line("activity", "M3 12h4l2.5-6 5 12 2.5-6h4") }
    val ListCheck by lazy { line("list-check", "M10 6.5h10", "M10 12h10", "M10 17.5h10", "M3.5 6.5l1.5 1.5 2.5-3", "M3.5 12l1.5 1.5 2.5-3", "M4 17.5h2.5") }
    val Bell by lazy { line("bell", "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 2h-15z", "M10 20.5a2 2 0 0 0 4 0") }
    val Storage by lazy { line("storage", "M4 5.5h16v5H4z", "M4 13.5h16v5H4z", "M7.5 8h0.01", "M7.5 16h0.01") }
    val Battery by lazy { line("battery", "M3.5 7.5h15v9h-15z", "M21 10.5v3", "M6 10v4") }
    val Pin by lazy { line("pin", "M9 3.5h6", "M10 3.5v6l-3 3.5h10l-3-3.5v-6", "M12 13v7.5") }
    val Open by lazy { line("open", "M14 4h6v6", "M20 4l-9 9", "M18 14v6H4V6h6") }
}

@Composable
fun Icon(
    vector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Image(
        imageVector = vector,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}
