package com.example.android.memoization.domain.session

import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.Shown
import com.example.android.memoization.data.model.Side
import com.example.android.memoization.data.model.SideState
import com.example.android.memoization.data.model.WordPair
import com.example.android.memoization.domain.scheduler.DAY_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone
import kotlin.random.Random

class FolderSessionTest {

    private val now = 1_800_000_000_000L
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    /** A pair whose two sides are reviews [overdueDays] overdue on a five-day memory. */
    private fun pair(stackId: Long, id: Long, overdueDays: Long, notDue: Boolean = false) = WordPair(
        parentStackId = stackId, word1 = "w$id", word2 = "m$id", wordPairId = id,
        sides = Shown.entries.map { shown ->
            Side(
                sideId = id * 10 + shown.code, wordPairId = id, shown = shown,
                state = SideState.Review, stability = 5.0, reps = 3,
                due = if (notDue) now + 10 * DAY_MILLIS else now - overdueDays * DAY_MILLIS,
                lastReview = now - (overdueDays + 5) * DAY_MILLIS,
            )
        }
    )

    private fun stack(id: Long, practice: PracticeSides?, vararg pairs: WordPair) =
        MemoStack(name = "s$id", stackId = id, practiceSides = practice?.name).apply { words = pairs.toMutableList() }

    @Test
    fun `one queue across the stacks, the most forgotten first, each stack with its own sides`() {
        val folder = listOf(
            stack(1, PracticeSides.WORD_TO_MEANING, pair(1, 1, overdueDays = 1)),
            stack(2, null, pair(2, 2, overdueDays = 20)),
        )

        val queue = folder.folderSessionSides(PracticeSides.MEANING_TO_WORD, ahead = false, now, utc, Random(1))

        // Stack 1 asks word → meaning, stack 2 follows the library: meaning → word.
        assertEquals(listOf("m2", "w1"), queue.map { it.front })
    }

    @Test
    fun `ahead takes what is not due as well`() {
        val folder = listOf(stack(1, PracticeSides.BOTH, pair(1, 1, overdueDays = 0, notDue = true)))

        assertEquals(0, folder.folderSessionSides(PracticeSides.BOTH, ahead = false, now, utc).size)
        assertEquals(2, folder.folderSessionSides(PracticeSides.BOTH, ahead = true, now, utc).size)
    }
}
