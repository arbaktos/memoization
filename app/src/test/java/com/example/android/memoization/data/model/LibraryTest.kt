package com.example.android.memoization.data.model

import com.example.android.memoization.data.database.folderdb.FolderEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {

    private val spanish = FolderEntity(folderId = 1, name = "Испанский")
    private val gone = FolderEntity(folderId = 2, name = "Старое", deletedAt = 100)

    private fun stack(
        id: Long, folderId: Long? = null, pinned: Long? = null, deletedAt: Long? = null, own: Boolean = false,
    ) = MemoStack(
        name = "s$id", stackId = id, folderId = folderId, pinnedTime = pinned,
        deletedAt = deletedAt, isVisible = deletedAt == null, folderOwn = own,
    )

    @Test
    fun `the folder's own words are not one of its stacks, but count with them`() {
        val own = stack(3, folderId = 1, own = true).apply {
            words = mutableListOf(WordPair(parentStackId = 3, word1 = "a", word2 = "b", wordPairId = 1))
        }
        val library = Library.of(listOf(spanish), listOf(stack(1, folderId = 1), own))

        val folder = library.folders.single()
        assertEquals(listOf(1L), folder.stacks.map { it.stackId })
        assertEquals(3L, folder.own?.stackId)
        assertEquals(listOf(1L, 3L), folder.allStacks.map { it.stackId })
        assertEquals(1, folder.wordCount)
    }

    @Test
    fun `stacks sit in their folder, the rest in the root`() {
        val library = Library.of(listOf(spanish), listOf(stack(1, folderId = 1), stack(2)))

        assertEquals(listOf(1L), library.folders.single().stacks.map { it.stackId })
        assertEquals(listOf(2L), library.rootStacks.map { it.stackId })
        assertEquals(listOf(1L, 2L), library.allStacks.map { it.stackId })
    }

    @Test
    fun `a deleted folder hands its stacks back to the root and waits among the deleted`() {
        val library = Library.of(listOf(spanish, gone), listOf(stack(1, folderId = 2), stack(2, folderId = 1)))

        assertEquals(listOf(1L), library.folders.map { it.folderId })
        assertEquals(listOf(1L), library.rootStacks.map { it.stackId })
        assertEquals(listOf(2L), library.deletedFolders.map { it.folderId })
        // It still knows them, for when it is restored.
        assertEquals(listOf(1L), library.deletedFolders.single().stacks.map { it.stackId })
    }

    @Test
    fun `a deleted stack is only among the deleted, wherever it was`() {
        val library = Library.of(listOf(spanish), listOf(stack(1, folderId = 1, deletedAt = 5), stack(2, deletedAt = 9)))

        assertTrue(library.folders.single().stacks.isEmpty())
        assertTrue(library.rootStacks.isEmpty())
        assertEquals(listOf(2L, 1L), library.deletedStacks.map { it.stackId })
        assertTrue(library.isEmpty.not())
    }

    @Test
    fun `pinned first, in folders and in the root`() {
        val library = Library.of(
            listOf(spanish, FolderEntity(folderId = 3, name = "Pinned", pinnedTime = 7)),
            listOf(stack(1, folderId = 1), stack(2, folderId = 1, pinned = 3), stack(4), stack(5, pinned = 1)),
        )

        assertEquals(listOf(3L, 1L), library.folders.map { it.folderId })
        assertEquals(listOf(2L, 1L), library.folders[1].stacks.map { it.stackId })
        assertEquals(listOf(5L, 4L), library.rootStacks.map { it.stackId })
    }
}
