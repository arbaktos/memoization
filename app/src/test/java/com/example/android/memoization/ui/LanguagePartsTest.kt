package com.example.android.memoization.ui

import com.example.android.memoization.ui.features.stackscreen.languageParts
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LanguagePartsTest {
    @Test
    fun `a code with a script and a region names both under the language`() {
        assertEquals("Serbian" to "Latin, Serbia", languageParts("sr-Latn_RS", "Serbian", Locale.ENGLISH))
    }

    @Test
    fun `a code with a region only names the region`() {
        assertEquals("Russian" to "Russia", languageParts("ru_RU", "Russian", Locale.ENGLISH))
    }

    @Test
    fun `a bare language has nothing under it`() {
        assertEquals("Spanish" to null, languageParts("es", "Spanish", Locale.ENGLISH))
    }

    @Test
    fun `a code the system cannot name keeps the api's name`() {
        assertEquals("Zed" to null, languageParts("zz", "Zed", Locale.ENGLISH))
    }
}
