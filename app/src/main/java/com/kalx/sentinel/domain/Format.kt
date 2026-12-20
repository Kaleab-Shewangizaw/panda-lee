package com.kalx.sentinel.domain

import java.util.Locale

object Format {
    fun bytes(value: Long): String {
        if (value < 1024) return "$value B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var v = value / 1024.0
        var i = 0
        while (v >= 1024 && i < units.lastIndex) {
            v /= 1024
            i++
        }
        return String.format(Locale.US, if (v >= 100) "%.0f %s" else "%.1f %s", v, units[i])
    }

    /** "in 5h 42m", "in 12m", "in 2d 3h", "now". */
    fun relative(millis: Long): String {
        if (millis <= 30_000) return "now"
        val totalMin = (millis + 59_999) / 60_000
        val d = totalMin / (60 * 24)
        val h = (totalMin / 60) % 24
        val m = totalMin % 60
        return when {
            d > 0 -> "in ${d}d ${h}h"
            h > 0 -> "in ${h}h ${m}m"
            else -> "in ${m}m"
        }
    }

    /** "24:59" */
    fun timer(millis: Long): String {
        val totalSec = (millis.coerceAtLeast(0) + 999) / 1000
        return "${(totalSec / 60).toString().padStart(2, '0')}:${(totalSec % 60).toString().padStart(2, '0')}"
    }

    /** "3d 4h" */
    fun uptime(millis: Long): String {
        val totalMin = millis / 60_000
        val d = totalMin / (60 * 24)
        val h = (totalMin / 60) % 24
        val m = totalMin % 60
        return if (d > 0) "${d}d ${h}h" else "${h}h ${m}m"
    }
}
