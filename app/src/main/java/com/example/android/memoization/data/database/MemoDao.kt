package com.example.android.memoization.data.database

import androidx.room.*
import com.example.android.memoization.data.database.dismisseddb.DismissedMatchEntity
import com.example.android.memoization.data.database.folderdb.FolderEntity
import com.example.android.memoization.data.database.logdb.ReviewLogEntity
import com.example.android.memoization.data.database.logdb.SessionEntity
import com.example.android.memoization.data.database.logdb.StackLastSession
import com.example.android.memoization.data.database.sidedb.SideEntity
import com.example.android.memoization.data.database.stackdb.StackEntity
import com.example.android.memoization.data.database.stackdb.StackWithWords
import com.example.android.memoization.data.database.wordpairdb.WordPairEntity
import com.example.android.memoization.domain.duplicates.MergePlan
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoDao {

    //stacks
    @Insert(entity = StackEntity::class, onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStack(stackEntity: StackEntity): Long

    @Query("SELECT * FROM STACK_ENTITY_TABLE WHERE stackId= :stackId")
    suspend fun getStackById(stackId: Long): StackEntity

    @Transaction
    @Query("SELECT * FROM stack_entity_table")
    fun getStacksWithWords(): Flow<List<StackWithWords>>

    @Query("SELECT * FROM stack_entity_table")
    fun getStacks(): Flow<List<StackEntity>>

    @Transaction
    @Query("SELECT * FROM stack_entity_table WHERE stackId = :stackId")
    fun getStackWithWordsById(stackId: Long): Flow<StackWithWords>

    @Update
    suspend fun updateStack(stackEntity: StackEntity)

    /**
     * Deleting a stack hides it and notes when; its words stay, so it can always come back.
     * A null [deletedAt] restores it.
     */
    @Query("UPDATE stack_entity_table SET isVisible = (:deletedAt IS NULL), deletedAt = :deletedAt WHERE stackId = :stackId")
    suspend fun setStackDeleted(stackId: Long, deletedAt: Long?)

    /** One more "Enough for today" on this stack, in place: no snapshot of the row to go stale. */
    @Query(
        "UPDATE stack_entity_table SET tiredSessions = tiredSessions + 1, " +
            "tiredAnswersSum = tiredAnswersSum + :answers WHERE stackId = :stackId"
    )
    suspend fun recordStoppedAt(stackId: Long, answers: Int)

    /** Into [folderId], or out to the library's root with null. */
    @Query("UPDATE stack_entity_table SET folderId = :folderId WHERE stackId = :stackId")
    suspend fun setStackFolder(stackId: Long, folderId: Long?)

    //folders
    @Insert
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("SELECT * FROM folder_table")
    fun getFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folder_table WHERE folderId = :folderId")
    fun getFolderById(folderId: Long): Flow<FolderEntity?>

    /** The stack holding the folder's own words, if it has any yet. */
    @Query("SELECT stackId FROM stack_entity_table WHERE folderId = :folderId AND folderOwn = 1 AND deletedAt IS NULL LIMIT 1")
    suspend fun ownStackOf(folderId: Long): Long?

    /** A live folder of this name, for an Anki import to put another deck of it into. */
    @Query("SELECT folderId FROM folder_table WHERE name = :name AND deletedAt IS NULL LIMIT 1")
    suspend fun liveFolderNamed(name: String): Long?

    @Query("UPDATE folder_table SET name = :name WHERE folderId = :folderId")
    suspend fun renameFolder(folderId: Long, name: String)

    @Query("UPDATE folder_table SET pinnedTime = :pinnedTime WHERE folderId = :folderId")
    suspend fun setFolderPinned(folderId: Long, pinnedTime: Long?)

    /** Deleting hides the folder and notes when; its stacks stay where they are. Null restores. */
    @Query("UPDATE folder_table SET deletedAt = :deletedAt WHERE folderId = :folderId")
    suspend fun setFolderDeleted(folderId: Long, deletedAt: Long?)

    /** One more "Enough for today" on the whole folder; see Stamina. */
    @Query(
        "UPDATE folder_table SET tiredSessions = tiredSessions + 1, " +
            "tiredAnswersSum = tiredAnswersSum + :answers WHERE folderId = :folderId"
    )
    suspend fun recordFolderStoppedAt(folderId: Long, answers: Int)

    //words
    @Insert
    suspend fun insertWordPair(wordPairEntity: WordPairEntity): Long

    /** A pair is never without its sides, so the two inserts go together. */
    @Transaction
    suspend fun insertWordPairWithSides(wordPairEntity: WordPairEntity): Long {
        val id = insertWordPair(wordPairEntity)
        insertSides(SideEntity.newSidesFor(id))
        return id
    }

    @Query("SELECT * FROM wordpair_entity_table WHERE parentStackId LIKE :stackId")
    suspend fun getWordsFromStack(stackId: Long): List<WordPairEntity>

    @Query("SELECT * FROM wordpair_entity_table WHERE wordPairId LIKE :id" )
    suspend fun findWordPairById(id: Long): WordPairEntity

    @Update
    suspend fun updateWordPair(wordPairEntity: WordPairEntity)

    /** Hides pairs without deleting them: what a duplicates merge does to the copies it folds away. */
    @Query("UPDATE wordpair_entity_table SET isVisible = :visible WHERE wordPairId IN (:wordPairIds)")
    suspend fun setWordPairsVisible(wordPairIds: Collection<Long>, visible: Boolean)

    /**
     * Deleting pairs hides them and notes when, for the Deleted section; nothing in the learning
     * database is ever thrown away. A null [deletedAt] restores them.
     */
    @Query(
        "UPDATE wordpair_entity_table SET isVisible = (:deletedAt IS NULL), deletedAt = :deletedAt " +
            "WHERE wordPairId IN (:wordPairIds)"
    )
    suspend fun setWordPairsDeleted(wordPairIds: Collection<Long>, deletedAt: Long?)

    @Query("SELECT * FROM wordpair_entity_table WHERE wordPairId LIKE :wpId")
    fun getWordPairByIdFlow(wpId: Long): Flow<WordPairEntity>

    //sides
    @Insert
    suspend fun insertSides(sides: List<SideEntity>)

    @Insert
    suspend fun insertSide(side: SideEntity): Long

    @Update
    suspend fun updateSide(side: SideEntity)

    @Update
    suspend fun updateSides(sides: List<SideEntity>)

    @Query(
        "SELECT * FROM side_entity_table WHERE wordPairId IN " +
            "(SELECT wordPairId FROM wordpair_entity_table WHERE parentStackId = :stackId)"
    )
    suspend fun getSidesOfStack(stackId: Long): List<SideEntity>

    @Query(
        "UPDATE side_entity_table SET state = 0, stability = NULL, difficulty = NULL, due = NULL, " +
            "lastReview = NULL, reps = 0, lapses = 0 WHERE wordPairId IN " +
            "(SELECT wordPairId FROM wordpair_entity_table WHERE parentStackId = :stackId)"
    )
    suspend fun setStackSidesNew(stackId: Long)

    /**
     * Every side of the stack - deleted pairs' too, so a restore does not bring old progress
     * back - starts over as New. Returns the sides as they were, for an undo.
     */
    @Transaction
    suspend fun resetStackSides(stackId: Long): List<SideEntity> {
        val before = getSidesOfStack(stackId)
        setStackSidesNew(stackId)
        return before
    }

    @Query("SELECT * FROM side_entity_table WHERE wordPairId = :wordPairId ORDER BY shown")
    suspend fun getSidesForPair(wordPairId: Long): List<SideEntity>

    //review log
    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Query(
        "UPDATE session_table SET finishedAt = :finishedAt, ending = :ending, " +
            "sidesDone = :sidesDone, sidesWaiting = :sidesWaiting WHERE sessionId = :sessionId"
    )
    suspend fun finishSession(sessionId: Long, finishedAt: Long, ending: Int, sidesDone: Int, sidesWaiting: Int)

    @Insert
    suspend fun insertReview(review: ReviewLogEntity): Long

    @Query("SELECT * FROM session_table WHERE sessionId = :sessionId")
    suspend fun getSession(sessionId: Long): SessionEntity?

    @Query("SELECT * FROM review_log_table WHERE sessionId = :sessionId ORDER BY ratedAt")
    suspend fun getReviewsOfSession(sessionId: Long): List<ReviewLogEntity>

    @Query("SELECT stackId, MAX(startedAt) AS lastStartedAt FROM session_table GROUP BY stackId")
    suspend fun getLastSessionPerStack(): List<StackLastSession>

    //duplicates
    @Query("UPDATE wordpair_entity_table SET word1 = :word1, word2 = :word2 WHERE wordPairId = :wordPairId")
    suspend fun setWordPairWords(wordPairId: Long, word1: String, word2: String?)

    /** Re-points answers given on a merged-away side at the side that now stands for it. */
    @Query("UPDATE review_log_table SET sideId = :toSideId WHERE sideId = :fromSideId")
    suspend fun moveReviews(fromSideId: Long, toSideId: Long)

    /**
     * Merging pairs, or removing copies, all in one go: a half-applied merge would leave a
     * hidden pair's answers on a side nobody sees, or two visible pairs with one schedule.
     */
    @Transaction
    suspend fun applyMerges(plans: List<MergePlan>) {
        for (plan in plans) {
            setWordPairWords(plan.keepPairId, plan.word1, plan.word2)
            plan.sides.forEach { updateSide(SideEntity.from(it)) }
            plan.moveReviews.forEach { (from, to) -> moveReviews(from, to) }
            setWordPairsVisible(plan.hidePairIds, visible = false)
        }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDismissedMatches(matches: List<DismissedMatchEntity>)

    @Query("SELECT * FROM dismissed_match_table")
    fun getDismissedMatches(): Flow<List<DismissedMatchEntity>>
}
