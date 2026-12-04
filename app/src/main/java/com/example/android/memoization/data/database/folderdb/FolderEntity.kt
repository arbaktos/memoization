package com.example.android.memoization.data.database.folderdb

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.android.memoization.data.database.TableNames

/**
 * A folder of stacks, one level deep: a stack belongs to at most one (StackEntity.folderId).
 * Deleting it hides it and notes when, as with a stack; its stacks keep their folderId and
 * stand in the library's root until it is restored. The two counters are the folder's own
 * Stamina, for sessions that study the whole folder at once.
 */
@Entity(tableName = TableNames.FOLDER_TABLE)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val folderId: Long = 0,
    val name: String,
    val pinnedTime: Long? = null,
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val tiredSessions: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val tiredAnswersSum: Int = 0,
)
