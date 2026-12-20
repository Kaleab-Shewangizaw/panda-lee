package com.kalx.sentinel.domain

import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/** Pure formatting for the home screen. Framework-free for unit tests. */
data class ClockText(
    val hoursMinutes: String,
    val seconds: String?,
    val meridiem: String?,
)

object ClockFormatter {

    fun clock(time: ZonedDateTime, use24Hour: Boolean, showSeconds: Boolean): ClockText {
        val hh = if (use24Hour) {
            time.hour.toString().padStart(2, '0')
        } else {
            ((time.hour % 12).let { if (it == 0) 12 else it }).toString()
        }
        return ClockText(
            hoursMinutes = "$hh:${time.minute.toString().padStart(2, '0')}",
            seconds = if (showSeconds) time.second.toString().padStart(2, '0') else null,
            meridiem = if (use24Hour) null else if (time.hour < 12) "AM" else "PM",
        )
    }

    /** "16:40" or "4:40 PM". */
    fun shortTime(time: ZonedDateTime, use24Hour: Boolean): String {
        val c = clock(time, use24Hour, showSeconds = false)
        return if (c.meridiem != null) "${c.hoursMinutes} ${c.meridiem}" else c.hoursMinutes
    }

    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }

    /** "Sunday, 20 December" */
    fun fullDate(time: ZonedDateTime, locale: Locale = Locale.getDefault()): String {
        val day = time.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        val month = time.month.getDisplayName(TextStyle.FULL, locale)
        return "$day, ${time.dayOfMonth} $month"
    }

    /** "December 2026" */
    fun monthTitle(time: ZonedDateTime, locale: Locale = Locale.getDefault()): String =
        time.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) } + " ${time.year}"

    /** Fraction of the local day that has elapsed, 0..1. */
    fun dayProgress(time: ZonedDateTime): Float = time.toLocalTime().toSecondOfDay() / 86_400f
}
