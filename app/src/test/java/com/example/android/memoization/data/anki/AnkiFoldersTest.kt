package com.example.android.memoization.data.anki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnkiFoldersTest {

    private val decks = listOf("Испанский", "Испанский::Глаголы", "Испанский::Глаголы::Неправильные", "Сербский", "Default")

    @Test
    fun `a nested deck goes into the folder of its top, named by the rest of its path`() {
        assertEquals("Испанский", AnkiFolders.folderOf("Испанский::Глаголы", decks))
        assertEquals("Глаголы", AnkiFolders.nameInFolder("Испанский::Глаголы"))
        assertEquals("Испанский", AnkiFolders.folderOf("Испанский::Глаголы::Неправильные", decks))
        assertEquals("Глаголы · Неправильные", AnkiFolders.nameInFolder("Испанский::Глаголы::Неправильные"))
    }

    @Test
    fun `a top deck with decks under it is the folder itself, its cards the folder's own words`() {
        assertEquals("Испанский", AnkiFolders.folderOf("Испанский", decks))
        assertTrue(AnkiFolders.isFolderOwn("Испанский", decks))
        assertFalse(AnkiFolders.isFolderOwn("Испанский::Глаголы", decks))
        assertFalse(AnkiFolders.isFolderOwn("Сербский", decks))
    }

    @Test
    fun `a deck with nothing under it stays in the root`() {
        assertNull(AnkiFolders.folderOf("Сербский", decks))
        assertNull(AnkiFolders.folderOf("Default", decks))
    }

    @Test
    fun `spaces around the separator do not count`() {
        assertEquals("A", AnkiFolders.folderOf(" A :: B ", listOf(" A :: B ")))
        assertEquals("B", AnkiFolders.nameInFolder(" A :: B "))
    }
}
