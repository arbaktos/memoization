package com.example.android.memoization.data.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import com.example.android.memoization.data.anki.AnkiFormat
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.android.memoization.data.database.ankidb.AnkiCardEntity
import com.example.android.memoization.data.database.ankidb.AnkiDao
import com.example.android.memoization.data.database.ankidb.AnkiNoteEntity
import com.example.android.memoization.data.database.ankidb.AnkiRevlogEntity
import com.example.android.memoization.data.anki.AnkiFolders
import com.example.android.memoization.data.database.dismisseddb.DismissedMatchEntity
import com.example.android.memoization.data.database.folderdb.FolderEntity
import com.example.android.memoization.data.database.logdb.ReviewLogEntity
import com.example.android.memoization.data.database.logdb.SessionEntity
import com.example.android.memoization.data.database.sidedb.SideEntity
import com.example.android.memoization.data.database.stackdb.StackEntity
import com.example.android.memoization.data.database.wordpairdb.WordPairEntity

@Database(
    entities = [
        StackEntity::class, WordPairEntity::class, SideEntity::class,
        SessionEntity::class, ReviewLogEntity::class, DismissedMatchEntity::class,
        AnkiNoteEntity::class, AnkiCardEntity::class, AnkiRevlogEntity::class,
        FolderEntity::class,
    ],
    version = 12,
    exportSchema = true
)
abstract class MemoDatabase : RoomDatabase() {
    abstract val memoDao: MemoDao
    abstract val ankiDao: AnkiDao

    companion object {
        /**
         * Every schema change needs an entry here and a bumped version. Leaving this
         * empty and bumping the version makes Room throw on open, which is the point:
         * a crash is recoverable, a wiped vocabulary is not.
         */
        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
            MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10,
            MIGRATION_10_11, MIGRATION_11_12,
        )
    }
}

/**
 * Word pairs gain the New state (lastRep NULL = never repeated) and lose the dead toShow
 * column. SQLite cannot relax NOT NULL or drop a column in place, so the table is rebuilt.
 * Rows carry their ids across, and inserting explicit ids advances sqlite_sequence, so no id
 * is ever reused. Existing rows keep their lastRep - nothing becomes New retroactively.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `wordpair_entity_table_new` (
                `parentStackId` INTEGER NOT NULL,
                `word1` TEXT NOT NULL,
                `word2` TEXT,
                `lastRep` INTEGER,
                `level` INTEGER NOT NULL,
                `wordPairId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `isVisible` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `wordpair_entity_table_new`
                (parentStackId, word1, word2, lastRep, level, wordPairId, isVisible)
            SELECT parentStackId, word1, word2, lastRep, level, wordPairId, isVisible
            FROM `wordpair_entity_table`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `wordpair_entity_table`")
        db.execSQL("ALTER TABLE `wordpair_entity_table_new` RENAME TO `wordpair_entity_table`")
    }
}

/**
 * The schedule moves off the word pair and onto its two sides, where FSRS keeps stability and
 * difficulty. The side the app has always shown - the word, with the meaning to recall -
 * inherits the pair's progress: its level becomes the stability in days it stood for, and its
 * next review lands where the old five-level schedule would have put it. The other side starts
 * New, because it has never been practised.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `side_entity_table` (
                `sideId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `wordPairId` INTEGER NOT NULL,
                `shown` INTEGER NOT NULL,
                `state` INTEGER NOT NULL,
                `stability` REAL,
                `difficulty` REAL,
                `due` INTEGER,
                `lastReview` INTEGER,
                `reps` INTEGER NOT NULL,
                `lapses` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_side_entity_table_wordPairId` " +
                "ON `side_entity_table` (`wordPairId`)"
        )
        db.execSQL(
            """
            INSERT INTO `side_entity_table`
                (wordPairId, shown, state, stability, difficulty, due, lastReview, reps, lapses)
            SELECT wordPairId, $SHOWN_WORD,
                CASE WHEN lastRep IS NULL THEN $STATE_NEW ELSE $STATE_REVIEW END,
                CASE WHEN lastRep IS NULL THEN NULL ELSE $LEVEL_DAYS END,
                CASE WHEN lastRep IS NULL THEN NULL ELSE $DIFFICULTY_OF_A_GOOD_ANSWER END,
                CASE WHEN lastRep IS NULL THEN NULL ELSE lastRep + $LEVEL_DAYS * $DAY_MILLIS END,
                lastRep,
                CASE WHEN lastRep IS NULL THEN 0 ELSE 1 END,
                0
            FROM `wordpair_entity_table` ORDER BY wordPairId
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `side_entity_table`
                (wordPairId, shown, state, stability, difficulty, due, lastReview, reps, lapses)
            SELECT wordPairId, $SHOWN_MEANING, $STATE_NEW, NULL, NULL, NULL, NULL, 0, 0
            FROM `wordpair_entity_table` ORDER BY wordPairId
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `wordpair_entity_table_new` (
                `parentStackId` INTEGER NOT NULL,
                `word1` TEXT NOT NULL,
                `word2` TEXT,
                `wordPairId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `isVisible` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `wordpair_entity_table_new`
                (parentStackId, word1, word2, wordPairId, isVisible)
            SELECT parentStackId, word1, word2, wordPairId, isVisible
            FROM `wordpair_entity_table`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `wordpair_entity_table`")
        db.execSQL("ALTER TABLE `wordpair_entity_table_new` RENAME TO `wordpair_entity_table`")
    }
}

/**
 * The review log: a row per session and a row per answer, for the statistics. Purely additive -
 * nothing existing is touched - and history starts here; answers given before this version
 * have no rows, only the counts the sides already carry.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `session_table` (
                `sessionId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `stackId` INTEGER NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `finishedAt` INTEGER,
                `sidesOffered` INTEGER NOT NULL,
                `sidesWaiting` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `review_log_table` (
                `reviewId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionId` INTEGER NOT NULL,
                `sideId` INTEGER NOT NULL,
                `ratedAt` INTEGER NOT NULL,
                `shownMs` INTEGER NOT NULL,
                `rating` INTEGER NOT NULL,
                `requeued` INTEGER NOT NULL,
                `stabilityAfter` REAL,
                `difficultyAfter` REAL,
                `dueAfter` INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_log_table_sessionId` ON `review_log_table` (`sessionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_log_table_sideId` ON `review_log_table` (`sideId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_log_table_ratedAt` ON `review_log_table` (`ratedAt`)")
    }
}

/**
 * Sessions lose their size and gain an ending. Each stack keeps the running mean of where the
 * learner says "Enough for today" (two counters, see Stamina); a session records how it ended
 * (SessionEnding) and how many sides it closed. Additive: no stack has a stop recorded yet, and
 * a session finished before this version could only have drained its queue, so it is marked
 * so with every side it was given closed. A session left open before this version stays open:
 * whether it was walked out of or killed is not known.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `tiredSessions` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `tiredAnswersSum` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `session_table` ADD COLUMN `sidesDone` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `session_table` ADD COLUMN `ending` INTEGER")
        db.execSQL(
            "UPDATE `session_table` SET `ending` = $ENDING_DRAINED, `sidesDone` = `sidesOffered` " +
                "WHERE `finishedAt` IS NOT NULL"
        )
    }
}

/**
 * Merges the learner cancelled, so the same two pairs are never proposed again (ADR 0009).
 * Purely additive: nothing has been cancelled yet.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `dismissed_match_table` (
                `lowPairId` INTEGER NOT NULL,
                `highPairId` INTEGER NOT NULL,
                PRIMARY KEY(`lowPairId`, `highPairId`)
            )
            """.trimIndent()
        )
    }
}

/**
 * Stacks and pairs note when they were deleted, for the Deleted section they can be restored
 * from. Whatever was hidden before this version counts as deleted now - at the moment of the
 * migration, since when is not known. That includes copies a duplicates merge had folded away:
 * the learner chose to see them too. From here on a merge hides without deleting.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `deletedAt` INTEGER")
        db.execSQL("ALTER TABLE `wordpair_entity_table` ADD COLUMN `deletedAt` INTEGER")
        val now = "CAST(strftime('%s', 'now') AS INTEGER) * 1000"
        db.execSQL("UPDATE `stack_entity_table` SET `deletedAt` = $now WHERE `isVisible` = 0")
        db.execSQL("UPDATE `wordpair_entity_table` SET `deletedAt` = $now WHERE `isVisible` = 0")
    }
}

/**
 * Decks imported from Anki are kept whole beside the pairs made of them - notes, cards with
 * Anki's own schedule, the review history - for what the app cannot show yet. Additive.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `anki_note_table` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `guid` TEXT NOT NULL,
                `ankiNoteId` INTEGER NOT NULL,
                `noteType` TEXT NOT NULL,
                `noteTypeKind` INTEGER NOT NULL,
                `fieldNames` TEXT NOT NULL,
                `fields` TEXT NOT NULL,
                `tags` TEXT NOT NULL,
                `deckName` TEXT NOT NULL,
                `wordPairId` INTEGER,
                `importedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_anki_note_table_guid` ON `anki_note_table` (`guid`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_anki_note_table_wordPairId` ON `anki_note_table` (`wordPairId`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `anki_card_table` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `ankiCardId` INTEGER NOT NULL,
                `noteGuid` TEXT NOT NULL,
                `ord` INTEGER NOT NULL,
                `deckName` TEXT NOT NULL,
                `type` INTEGER NOT NULL,
                `queue` INTEGER NOT NULL,
                `due` INTEGER NOT NULL,
                `ivl` INTEGER NOT NULL,
                `factor` INTEGER NOT NULL,
                `reps` INTEGER NOT NULL,
                `lapses` INTEGER NOT NULL,
                `originalDue` INTEGER NOT NULL,
                `originalDeckId` INTEGER NOT NULL,
                `data` TEXT,
                `collectionCreated` INTEGER NOT NULL,
                `sideId` INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_anki_card_table_ankiCardId` ON `anki_card_table` (`ankiCardId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_anki_card_table_noteGuid` ON `anki_card_table` (`noteGuid`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `anki_revlog_table` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `ankiCardId` INTEGER NOT NULL,
                `reviewedAt` INTEGER NOT NULL,
                `ease` INTEGER NOT NULL,
                `ivl` INTEGER NOT NULL,
                `lastIvl` INTEGER NOT NULL,
                `factor` INTEGER NOT NULL,
                `timeMs` INTEGER NOT NULL,
                `type` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_anki_revlog_table_ankiCardId_reviewedAt` " +
                "ON `anki_revlog_table` (`ankiCardId`, `reviewedAt`)"
        )
    }
}

/**
 * A stack can choose its own Practice sides; null - every stack so far - follows the library's
 * setting, as all of them did. Additive.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `practiceSides` TEXT")
    }
}

/**
 * A stack can choose its own reminders - none, or a schedule of its own; null - every stack so
 * far - follows the library's notification settings, as all of them did. Additive.
 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `reminder` TEXT")
    }
}

/**
 * A keyboard layout of its own for each side of a stack; null - every stack so far - hints the
 * side's language, as the add-card fields always did. Additive.
 */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `fromKeyboard` TEXT")
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `toKeyboard` TEXT")
    }
}

/**
 * Folders of stacks, one level deep, and sessions that study a whole folder. Stacks made from
 * nested Anki decks are put into folders, as an import makes them from here on (AnkiFolders):
 * "Испанский · Глаголы" becomes "Глаголы" in the folder "Испанский", and the cards of the deck
 * "Испанский" itself become the folder's own words (StackEntity.folderOwn). A stack is renamed
 * only if it still has the name the import gave it. Pairs, sides and the log are not touched.
 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `folder_table` (
                `folderId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `pinnedTime` INTEGER,
                `deletedAt` INTEGER,
                `tiredSessions` INTEGER NOT NULL DEFAULT 0,
                `tiredAnswersSum` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `folderId` INTEGER")
        db.execSQL("ALTER TABLE `stack_entity_table` ADD COLUMN `folderOwn` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `session_table` ADD COLUMN `folderId` INTEGER")

        // Each stack once, with the deck most of its notes came from.
        val deckOfStack = mutableMapOf<Long, String>()
        db.query(
            """
            SELECT w.parentStackId, n.deckName, COUNT(*) AS c FROM anki_note_table n
            JOIN wordpair_entity_table w ON w.wordPairId = n.wordPairId
            GROUP BY w.parentStackId, n.deckName ORDER BY c DESC
            """.trimIndent()
        ).use { while (it.moveToNext()) deckOfStack.putIfAbsent(it.getLong(0), it.getString(1)) }
        val allDecks = deckOfStack.values.toSet()

        val folderIds = mutableMapOf<String, Long>()
        for ((stackId, deck) in deckOfStack) {
            val folder = AnkiFolders.folderOf(deck, allDecks) ?: continue
            val folderId = folderIds.getOrPut(folder) {
                db.insert("folder_table", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply { put("name", folder) })
            }
            val own = if (AnkiFolders.isFolderOwn(deck, allDecks)) 1 else 0
            db.execSQL(
                "UPDATE stack_entity_table SET folderId = ?, folderOwn = ? WHERE stackId = ?",
                arrayOf<Any>(folderId, own, stackId)
            )
            db.execSQL(
                "UPDATE stack_entity_table SET name = ? WHERE stackId = ? AND name = ?",
                arrayOf<Any>(AnkiFolders.nameInFolder(deck), stackId, AnkiFormat.stackName(deck))
            )
        }
    }
}

/** SessionEnding.DRAINED.code as it was at version 5; SessionEndingTest pins the two together. */
private const val ENDING_DRAINED = 1
const val MIGRATION_ENDING_DRAINED_FOR_TEST = ENDING_DRAINED

private const val SHOWN_WORD = 0
private const val SHOWN_MEANING = 1
private const val STATE_NEW = 0
private const val STATE_REVIEW = 1
private const val DAY_MILLIS = 86_400_000L

/**
 * The five levels stood for 1, 2, 7, 14 and 30 days between repetitions; that is what
 * stability means in FSRS, so the numbers carry straight over.
 */
private const val LEVEL_DAYS =
    "(CASE level WHEN 1 THEN 1 WHEN 2 THEN 2 WHEN 3 THEN 7 WHEN 4 THEN 14 WHEN 5 THEN 30 ELSE 1 END)"

/**
 * Migrated sides are treated as if their last answer had been "Good"; WordStatusTest pins this
 * to Fsrs.initialDifficulty(Rating.Good) so the two cannot drift apart.
 */
private const val DIFFICULTY_OF_A_GOOD_ANSWER = 2.11810397045901

/** Visible for tests only. */
const val MIGRATION_D0_GOOD_FOR_TEST = DIFFICULTY_OF_A_GOOD_ANSWER
