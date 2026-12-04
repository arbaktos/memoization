package com.example.android.memoization.data.anki

/**
 * Anki nests decks to any depth ("Испанский::Глаголы::Неправильные"); here a folder holds
 * stacks, one level deep. The top of a deck's path is its folder, and the rest names the stack
 * in it. A top-level deck with decks under it is the folder itself: its own cards become the
 * folder's own words, after its stacks. With nothing under it, it stays a stack in the root.
 */
object AnkiFolders {

    private const val SEPARATOR = "::"

    /** The folder [deckName] goes into, given every deck known by now; null for the root. */
    fun folderOf(deckName: String, allDecks: Collection<String>): String? {
        val parts = parts(deckName)
        if (parts.size > 1) return parts.first()
        val top = parts.firstOrNull() ?: return null
        return top.takeIf { allDecks.any { other -> parts(other).let { it.size > 1 && it.first() == top } } }
    }

    /** The deck's cards are the words of the folder itself, not of a stack in it. */
    fun isFolderOwn(deckName: String, allDecks: Collection<String>): Boolean =
        parts(deckName).size == 1 && folderOf(deckName, allDecks) != null

    /** The stack's name inside its folder: the path under the folder, or the deck's own name. */
    fun nameInFolder(deckName: String): String {
        val parts = parts(deckName)
        return if (parts.size > 1) parts.drop(1).joinToString(" · ") else parts.firstOrNull() ?: deckName
    }

    private fun parts(deckName: String): List<String> =
        deckName.split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
}
