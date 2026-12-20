package com.kalx.sentinel.domain.model

import androidx.compose.runtime.Immutable

/**
 * Stable identity of a launchable activity for a specific user profile.
 *
 * The user is stored as the profile *serial number* (not a UserHandle) because
 * serials survive reboots and can be persisted, and this keeps the model free of
 * Android framework types so it is unit-testable on the JVM.
 */
@Immutable
data class AppKey(
    val packageName: String,
    val className: String,
    val userSerial: Long,
) {
    fun flatten(): String = "$packageName/$className@$userSerial"

    companion object {
        fun parse(value: String): AppKey? {
            val slash = value.indexOf('/')
            val at = value.lastIndexOf('@')
            if (slash <= 0 || at <= slash + 1 || at == value.lastIndex) return null
            val serial = value.substring(at + 1).toLongOrNull() ?: return null
            return AppKey(value.substring(0, slash), value.substring(slash + 1, at), serial)
        }
    }
}

/** One entry in the application index. */
@Immutable
data class AppEntry(
    val key: AppKey,
    val label: String,
    /** Lower-cased, accent-stripped label, precomputed once for fast search. */
    val searchLabel: String,
    val isSystemApp: Boolean,
    val isWorkProfile: Boolean,
    /** Bumped when the package changes so cached icons are reloaded. */
    val iconVersion: Int = 0,
    /** Category the developer declared in the manifest (often unset: OTHER). */
    val category: AppCategory = AppCategory.OTHER,
) {
    val packageName: String get() = key.packageName
}

/** Categories from ApplicationInfo.category, grouped for display. */
enum class AppCategory(val label: String) {
    PRODUCTIVITY("Productivity"),
    SOCIAL("Social"),
    MEDIA("Media"),
    GAMES("Games"),
    NEWS("News"),
    MAPS("Maps"),
    OTHER("Other");

    companion object {
        /** Maps the platform constant (ApplicationInfo.CATEGORY_*) without Android types. */
        fun fromPlatform(value: Int): AppCategory = when (value) {
            0 -> GAMES          // CATEGORY_GAME
            1, 2, 3 -> MEDIA    // AUDIO, VIDEO, IMAGE
            4 -> SOCIAL         // SOCIAL
            5 -> NEWS           // NEWS
            6 -> MAPS           // MAPS
            7 -> PRODUCTIVITY   // PRODUCTIVITY
            else -> OTHER       // UNDEFINED, ACCESSIBILITY
        }
    }
}
