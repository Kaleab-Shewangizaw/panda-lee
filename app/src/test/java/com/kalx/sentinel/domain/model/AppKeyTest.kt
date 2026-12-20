package com.kalx.sentinel.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppKeyTest {
    @Test fun roundTrip() {
        val key = AppKey("org.telegram.messenger", "org.telegram.ui.LaunchActivity", 10)
        assertEquals(key, AppKey.parse(key.flatten()))
    }

    @Test fun rejectsMalformed() {
        assertNull(AppKey.parse(""))
        assertNull(AppKey.parse("noslash@0"))
        assertNull(AppKey.parse("pkg/cls"))
        assertNull(AppKey.parse("pkg/cls@notanumber"))
        assertNull(AppKey.parse("pkg/@0"))
    }
}
