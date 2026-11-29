package com.example.android.memoization.data.repository

import com.example.android.memoization.data.database.MemoDao
import com.example.android.memoization.data.database.folderdb.FolderEntity
import com.example.android.memoization.data.database.stackdb.StackEntity
import com.example.android.memoization.data.database.stackdb.toMemoStack
import com.example.android.memoization.data.model.Library
import com.example.android.memoization.data.model.MemoFolder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class FolderRepository @Inject constructor(private val memoDao: MemoDao) {

    /** The whole library, folders and stacks, as the main screen lays it out. */
    fun library(): Flow<Library> = combine(memoDao.getFolders(), memoDao.getStacksWithWords()) { folders, stacks ->
        Library.of(folders, stacks.map { it.toMemoStack() })
    }

    /** The live folders, for picking the one a stack goes into. */
    fun folders(): Flow<List<FolderEntity>> = memoDao.getFolders()

    /** A folder with its stacks; null once it is deleted or never was. */
    fun folder(folderId: Long): Flow<MemoFolder?> = combine(
        memoDao.getFolderById(folderId), memoDao.getStacksWithWords()
    ) { folder, stacks ->
        folder?.takeIf { it.deletedAt == null }?.let { entity ->
            MemoFolder.of(
                entity,
                stacks.map { it.toMemoStack() }
                    .filter { it.folderId == folderId && it.isVisible && it.deletedAt == null }
                    .sortedByDescending { it.pinnedTime ?: Long.MIN_VALUE }
            )
        }
    }

    suspend fun createFolder(name: String): Long = memoDao.insertFolder(FolderEntity(name = name))

    /** The own words' stack goes by the folder's name too: it shows in the root if the folder is deleted. */
    suspend fun rename(folderId: Long, name: String) {
        memoDao.renameFolder(folderId, name)
        memoDao.ownStackOf(folderId)?.let { id -> memoDao.updateStack(memoDao.getStackById(id).copy(name = name)) }
    }

    /**
     * The stack the folder keeps its own words in, made with its first word. It takes the
     * languages of the folder's first stack that names both, for translation and keyboards.
     */
    suspend fun ownStack(folder: MemoFolder): Long = memoDao.ownStackOf(folder.folderId) ?: run {
        val languages = folder.stacks.firstOrNull { it.fromLanguage != null && it.toLanguage != null }
        memoDao.insertStack(
            StackEntity(
                name = folder.name,
                folderId = folder.folderId,
                folderOwn = true,
                fromLanguage = languages?.fromLanguage,
                toLanguage = languages?.toLanguage,
            )
        )
    }

    suspend fun setPinned(folderId: Long, pinned: Boolean) =
        memoDao.setFolderPinned(folderId, if (pinned) System.currentTimeMillis() else null)

    /** Deleting hides the folder; its stacks go back to the root until it is restored. */
    suspend fun setDeleted(folderId: Long, deleted: Boolean) =
        memoDao.setFolderDeleted(folderId, if (deleted) System.currentTimeMillis() else null)

    suspend fun moveStack(stackId: Long, folderId: Long?) = memoDao.setStackFolder(stackId, folderId)

    suspend fun recordStoppedAt(folderId: Long, answers: Int) = memoDao.recordFolderStoppedAt(folderId, answers)
}
