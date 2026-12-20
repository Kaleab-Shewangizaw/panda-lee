package com.kalx.sentinel.domain

import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {

    private fun app(label: String, pkg: String = "pkg.${label.lowercase().replace(" ", "")}") =
        AppEntry(AppKey(pkg, "$pkg.Main", 0), label, AppSearch.normalize(label), isSystemApp = false, isWorkProfile = false)

    private val apps = listOf(
        app("Calculator"), app("Camera"), app("Chrome"), app("Google Maps"),
        app("Gmail"), app("Telegram"), app("WhatsApp", "com.whatsapp"), app("Café Finder"),
    )

    @Test fun emptyQueryReturnsEverythingInOrder() {
        assertEquals(apps, AppSearch.filter(apps, "   "))
    }

    @Test fun prefixMatchesRankFirst() {
        val result = AppSearch.filter(apps, "ca").map { it.label }
        assertEquals(listOf("Calculator", "Camera", "Café Finder"), result.take(3))
    }

    @Test fun wordPrefixMatches() {
        assertEquals(listOf("Google Maps"), AppSearch.filter(apps, "maps").map { it.label })
    }

    @Test fun initialsMatch() {
        val result = AppSearch.filter(apps, "gm").map { it.label }
        // "Gmail" is a label prefix (rank 0) and comes before the initials match "Google Maps" (rank 2).
        assertEquals(listOf("Gmail", "Google Maps"), result)
    }

    @Test fun substringMatch() {
        assertEquals(listOf("Telegram"), AppSearch.filter(apps, "gram").map { it.label })
    }

    @Test fun diacriticsAndCaseAreIgnored() {
        assertEquals(listOf("Café Finder"), AppSearch.filter(apps, "CAFE").map { it.label })
    }

    @Test fun packageNameFallback() {
        assertTrue(AppSearch.filter(apps, "com.whats").any { it.label == "WhatsApp" })
    }

    @Test fun noMatchIsEmpty() {
        assertTrue(AppSearch.filter(apps, "zzz").isEmpty())
    }

    @Test fun sectionLetters() {
        assertEquals('C', AppSearch.sectionOf("camera"))
        assertEquals('E', AppSearch.sectionOf("Éclair"))
        assertEquals('#', AppSearch.sectionOf("1Password"))
        assertEquals('#', AppSearch.sectionOf(""))
    }
}
