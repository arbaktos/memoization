package com.example.android.memoization.ui

import com.example.android.memoization.ui.features.language.KeyboardChoice
import com.example.android.memoization.ui.features.language.KeyboardLayout
import com.example.android.memoization.ui.features.language.LanguageChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class LanguageChoiceTest {

    private val api = listOf(
        "en_GB" to "English (UK)", "en_US" to "English (US)",
        "sr-Cyrl_RS" to "Serbian", "sr-Latn_RS" to "Serbian (Latin)",
        "ru_RU" to "Russian", "es_ES" to "Spanish",
    )
    private val groups = LanguageChoice.groups(api, Locale.ENGLISH)

    @Test
    fun `codes of one language make one group, by name`() {
        assertEquals(listOf("English", "Russian", "Serbian", "Spanish"), groups.map { it.name })
        assertEquals(listOf("en_GB", "en_US"), groups[0].variants.map { it.code })
        assertEquals("Српски", groups[2].selfName)
    }

    @Test
    fun `a language with two scripts offers both, each with its regions`() {
        val serbian = groups.first { it.key == "sr" }
        assertEquals(listOf("Cyrillic", "Latin"), serbian.scripts.map { it.scriptName })
        assertEquals(listOf("sr-Latn_RS"), serbian.regions("Latn").map { it.code })
    }

    @Test
    fun `search matches the name, the name in the language itself and the api's`() {
        assertEquals(listOf("sr"), LanguageChoice.search(groups, "срп").map { it.key })
        assertEquals(listOf("en"), LanguageChoice.search(groups, "(UK)").map { it.key })
    }

    @Test
    fun `recent keeps the latest picked code of each language, three at most`() {
        val recent = LanguageChoice.recent(groups, listOf("sr-Latn_RS", "sr-Cyrl_RS", "ru_RU", "en_US", "es_ES"))
        assertEquals(listOf("sr-Latn_RS", "ru_RU", "en_US"), recent.map { it.second.code })
    }

    private val gboard = listOf(
        KeyboardLayout("1", "en-US", "English (US)", "Gboard"),
        KeyboardLayout("2", "sr", "Serbian", "Gboard"),
        KeyboardLayout("3", "sr-Latn", "Serbian (Latin)", "Gboard"),
        KeyboardLayout("4", "ru-RU", "Russian", "Gboard"),
    )

    @Test
    fun `the layout in the code's script comes first, the other script does not match`() {
        assertEquals(listOf("3"), KeyboardChoice.matching(gboard, "sr-Latn_RS").map { it.id })
        assertEquals(listOf("2"), KeyboardChoice.matching(gboard, "sr-Cyrl_RS").map { it.id })
        assertEquals("3", KeyboardChoice.ranked(gboard, "sr-Latn_RS").first().id)
        assertEquals(4, KeyboardChoice.ranked(gboard, "sr-Latn_RS").size)
    }

    @Test
    fun `the layout a language brings up anyway is stored as none`() {
        assertNull(KeyboardChoice.stored(gboard, "sr-Latn_RS", gboard[2]))
        assertEquals("en-US", KeyboardChoice.stored(gboard, "sr-Latn_RS", gboard[0]))
        assertEquals("1", KeyboardChoice.selected(gboard, "sr-Latn_RS", "en-US")?.id)
        assertEquals("3", KeyboardChoice.selected(gboard, "sr-Latn_RS", null)?.id)
    }
}
