package com.kalx.sentinel.domain

import com.kalx.sentinel.domain.model.AppEntry
import java.text.Normalizer
import java.util.Locale

/**
 * Instant, ranked, in-memory application search. Pure Kotlin, no Android types.
 *
 * Ranking (lower is better), stable within a rank so alphabetical order is kept:
 *  0 label starts with query        "chr"  -> Chrome
 *  1 a word in the label starts with "maps" -> Google Maps
 *  2 word initials match            "gm"   -> Google Maps
 *  3 label contains query           "gram" -> Telegram
 *  4 package name contains query    "whatsapp" -> com.whatsapp
 *
 * Filtering a few hundred entries is well under a millisecond, so we don't need
 * an index or debounce; work still runs off the main thread in the ViewModel.
 */
object AppSearch {

    private val diacritics = Regex("\\p{Mn}+")
    private val wordSplit = Regex("[\\s\\-_.:()&+/]+")

    fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(diacritics, "")
            .lowercase(Locale.ROOT)
            .trim()

    fun filter(apps: List<AppEntry>, rawQuery: String): List<AppEntry> {
        val query = normalize(rawQuery)
        if (query.isEmpty()) return apps
        return apps
            .mapNotNull { app -> rank(app, query)?.let { app to it } }
            .sortedBy { it.second }
            .map { it.first }
    }

    internal fun rank(app: AppEntry, query: String): Int? {
        val label = app.searchLabel
        if (label.startsWith(query)) return 0
        val words = label.split(wordSplit).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(query) }) return 1
        if (query.length >= 2 && !query.contains(' ')) {
            val initials = words.joinToString("") { it.first().toString() }
            if (initials.startsWith(query)) return 2
        }
        if (label.contains(query)) return 3
        if (app.packageName.lowercase(Locale.ROOT).contains(query)) return 4
        return null
    }

    /** Section letter for the drawer index: A–Z, other letters as-is, digits/symbols as '#'. */
    fun sectionOf(label: String): Char {
        val first = normalize(label).firstOrNull() ?: return '#'
        return if (first.isLetter()) first.uppercaseChar() else '#'
    }
}
