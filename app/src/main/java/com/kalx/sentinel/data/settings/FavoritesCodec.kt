package com.kalx.sentinel.data.settings

/**
 * Priority apps are an *ordered* list, stored as one newline-separated string
 * (DataStore string sets don't preserve order).
 */
object FavoritesCodec {
    fun encode(keys: List<String>): String = keys.joinToString("\n")

    fun decode(raw: String?): List<String> =
        raw?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct().orEmpty()

    fun toggle(current: List<String>, key: String, max: Int): List<String> = when {
        key in current -> current - key
        current.size >= max -> current // full: caller tells the user
        else -> current + key
    }
}
