package com.kalx.sentinel.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesCodecTest {
    @Test fun preservesOrder() {
        val list = listOf("b/x@0", "a/y@0", "c/z@10")
        assertEquals(list, FavoritesCodec.decode(FavoritesCodec.encode(list)))
    }

    @Test fun decodeHandlesNullBlankAndDuplicates() {
        assertEquals(emptyList<String>(), FavoritesCodec.decode(null))
        assertEquals(listOf("a", "b"), FavoritesCodec.decode("a\n\n b \na"))
    }

    @Test fun toggleAddsRemovesAndRespectsMax() {
        assertEquals(listOf("a", "b"), FavoritesCodec.toggle(listOf("a"), "b", 8))
        assertEquals(listOf("b"), FavoritesCodec.toggle(listOf("a", "b"), "a", 8))
        assertEquals(listOf("a", "b"), FavoritesCodec.toggle(listOf("a", "b"), "c", 2))
    }
}
