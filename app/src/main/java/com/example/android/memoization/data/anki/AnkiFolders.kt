package com.example.android.memoization.data.anki

/**
 * Anki nests decks to any depth ("Испанский::Глаголы::Неправильные"); here a folder holds
 * stacks, one level deep. The top of a deck's path is its folder, and the rest names the stack
 * in it. A top-level deck goes into the folder of its own name when it has decks under it -
 * its own cards next to theirs - and stays in the library's root when it has none.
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

    /** The stack's name inside its folder: the path under the folder, or the deck's own name. */
    fun nameInFolder(deckName: String): String {
        val parts = parts(deckName)
        return if (parts.size > 1) parts.drop(1).joinToString(" · ") else parts.firstOrNull() ?: deckName
    }

    private fun parts(deckName: String): List<String> =
        deckName.split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
}
