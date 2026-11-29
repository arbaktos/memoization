package com.example.android.memoization.data.model

import com.example.android.memoization.data.database.folderdb.FolderEntity
import com.example.android.memoization.domain.session.Stamina

/**
 * A folder with the stacks in it that are not deleted, the pinned first, and [own] - the stack
 * that keeps the folder's own words, shown after the stacks as words, never as a stack.
 */
data class MemoFolder(
    val folderId: Long,
    val name: String,
    val pinnedTime: Long? = null,
    val deletedAt: Long? = null,
    val tiredSessions: Int = 0,
    val tiredAnswersSum: Int = 0,
    val stacks: List<MemoStack> = emptyList(),
    val own: MemoStack? = null,
) {
    /** The stacks and the folder's own words: what Study all, the counts and the levels take. */
    val allStacks: List<MemoStack> get() = stacks + listOfNotNull(own)

    /** The folder's own words, not deleted. */
    val ownWords: List<WordPair> get() = own?.words.orEmpty()

    /** How far the learner tends to get studying the whole folder; its own, not its stacks'. */
    val stamina: Stamina get() = Stamina(tiredSessions, tiredAnswersSum)

    val wordCount: Int get() = allStacks.sumOf { it.words.size }

    fun hasDue(library: PracticeSides): Boolean = allStacks.any { it.hasDue(it.practice(library)) }

    fun toEntity() = FolderEntity(folderId, name, pinnedTime, deletedAt, tiredSessions, tiredAnswersSum)

    companion object {
        /** [stacks] may include the own stack; it is taken out of them into [own]. */
        fun of(entity: FolderEntity, stacks: List<MemoStack>) = MemoFolder(
            folderId = entity.folderId,
            name = entity.name,
            pinnedTime = entity.pinnedTime,
            deletedAt = entity.deletedAt,
            tiredSessions = entity.tiredSessions,
            tiredAnswersSum = entity.tiredAnswersSum,
            stacks = stacks.filterNot { it.folderOwn },
            own = stacks.firstOrNull { it.folderOwn },
        )
    }
}

/**
 * The library as the main screen shows it: the folders, then the stacks in no folder - or in a
 * folder that is deleted, which hands its stacks back to the root until it is restored. Each
 * part has the pinned first. The deleted are listed apart, the latest first.
 */
data class Library(
    val folders: List<MemoFolder>,
    val rootStacks: List<MemoStack>,
    val deletedFolders: List<MemoFolder>,
    val deletedStacks: List<MemoStack>,
) {
    val isEmpty: Boolean get() = folders.isEmpty() && rootStacks.isEmpty()
    val hasDeleted: Boolean get() = deletedFolders.isNotEmpty() || deletedStacks.isNotEmpty()

    /** Every stack not deleted, wherever it is, and every folder's own words. */
    val allStacks: List<MemoStack> get() = folders.flatMap { it.allStacks } + rootStacks

    companion object {
        fun of(folders: List<FolderEntity>, stacks: List<MemoStack>): Library {
            val live = folders.filter { it.deletedAt == null }
            val liveIds = live.map { it.folderId }.toSet()
            val (deletedStacks, liveStacks) = stacks.partition { !it.isVisible || it.deletedAt != null }
            val byPin = compareByDescending<MemoStack> { it.pinnedTime ?: Long.MIN_VALUE }
            val inFolder = liveStacks.filter { it.folderId in liveIds }.groupBy { it.folderId }
            return Library(
                folders = live
                    .map { MemoFolder.of(it, inFolder[it.folderId].orEmpty().sortedWith(byPin)) }
                    .sortedWith(compareByDescending<MemoFolder> { it.pinnedTime ?: Long.MIN_VALUE }),
                rootStacks = liveStacks.filter { it.folderId !in liveIds }.sortedWith(byPin),
                deletedFolders = folders.filter { it.deletedAt != null }
                    .sortedByDescending { it.deletedAt }
                    .map { folder -> MemoFolder.of(folder, liveStacks.filter { it.folderId == folder.folderId }) },
                deletedStacks = deletedStacks.sortedByDescending { it.deletedAt },
            )
        }
    }
}
