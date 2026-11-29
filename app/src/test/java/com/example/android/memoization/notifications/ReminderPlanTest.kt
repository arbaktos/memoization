package com.example.android.memoization.notifications

import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.data.model.Shown
import com.example.android.memoization.data.model.Side
import com.example.android.memoization.data.model.SideState
import com.example.android.memoization.data.model.StackReminder
import com.example.android.memoization.data.model.WordPair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderPlanTest {

    private val zone: TimeZone = TimeZone.getTimeZone("Europe/Belgrade")

    private fun at(day: Int, hour: Int, minute: Int): Calendar = Calendar.getInstance(zone).apply {
        clear(); timeZone = zone; set(2026, Calendar.NOVEMBER, day, hour, minute, 0)
    }

    /** 2026-11-30, a Monday, 8:00. */
    private val monday = at(30, 8, 0)

    private val noon = ReminderTimes(listOf(12 to 0), ReminderTimes.EVERY_DAY)
    private val nine = ReminderTimes(listOf(9 to 0), ReminderTimes.EVERY_DAY)

    private var nextId = 1L

    /** A stack with [due] pairs due and [notDue] answered and scheduled a month on. */
    private fun stack(
        id: Long,
        reminder: StackReminder = StackReminder.Library,
        due: Int = 1,
        notDue: Int = 0,
        deleted: Boolean = false,
    ) = MemoStack(
        name = "stack$id",
        stackId = id,
        reminder = reminder.stored(),
        isVisible = !deleted,
        deletedAt = if (deleted) 1L else null,
    ).apply {
        words = (List(due) { null } + List(notDue) { monday.timeInMillis + 30L * 86_400_000 })
            .map { dueAt ->
                val pairId = nextId++
                WordPair(
                    parentStackId = id, word1 = "w$pairId", word2 = "m$pairId", wordPairId = pairId,
                    sides = listOf(
                        Side(
                            sideId = pairId, wordPairId = pairId, shown = Shown.WORD,
                            state = if (dueAt == null) SideState.New else SideState.Review,
                            stability = dueAt?.let { 30.0 }, due = dueAt, reps = if (dueAt == null) 0 else 3,
                        )
                    )
                )
            }.toMutableList()
    }

    private fun offers(stacks: List<MemoStack>, library: ReminderTimes?, firedAt: Calendar) =
        ReminderPlan.offers(stacks, library, PracticeSides.WORD_TO_MEANING, firedAt, firedAt.timeInMillis, zone)
            .map { it.stack.stackId to it.duePairs }

    @Test
    fun `the alarm goes at the earliest of every stacks schedule`() {
        val stacks = listOf(stack(1), stack(2, StackReminder.Own(nine)))

        assertEquals(at(30, 9, 0).timeInMillis, ReminderPlan.nextTriggerAt(stacks, noon, monday))
    }

    @Test
    fun `with the library switched off, only stacks of their own remind`() {
        val stacks = listOf(stack(1), stack(2, StackReminder.Own(nine)))

        assertEquals(at(30, 9, 0).timeInMillis, ReminderPlan.nextTriggerAt(listOf(stacks[1]), null, monday))
        assertNull(ReminderPlan.nextTriggerAt(listOf(stacks[0]), null, monday))
    }

    @Test
    fun `a stack switched off or deleted sets no alarm`() {
        val stacks = listOf(
            stack(1, StackReminder.Off),
            stack(2, StackReminder.Own(nine), deleted = true),
        )

        assertNull(ReminderPlan.nextTriggerAt(stacks, noon, monday))
    }

    @Test
    fun `only the stacks whose schedule fired are offered`() {
        val stacks = listOf(stack(1), stack(2, StackReminder.Own(nine)), stack(3, StackReminder.Off))

        assertEquals(listOf(2L to 1), offers(stacks, noon, at(30, 9, 0)))
        assertEquals(listOf(1L to 1), offers(stacks, noon, at(30, 12, 0)))
    }

    @Test
    fun `the three with the most to review, the most first, and none with nothing`() {
        val stacks = listOf(
            stack(1, due = 2), stack(2, due = 5), stack(3, due = 0, notDue = 4),
            stack(4, due = 1), stack(5, due = 3, notDue = 9),
        )

        assertEquals(listOf(2L to 5, 5L to 3, 1L to 2), offers(stacks, noon, at(30, 12, 0)))
    }

    @Test
    fun `an empty stack still sets its alarm, and is not offered`() {
        val stacks = listOf(stack(1, StackReminder.Own(nine), due = 0))

        assertEquals(at(30, 9, 0).timeInMillis, ReminderPlan.nextTriggerAt(stacks, null, monday))
        assertEquals(emptyList<Pair<Long, Int>>(), offers(stacks, null, at(30, 9, 0)))
    }

    @Test
    fun `a day left out of a schedule offers nothing`() {
        val weekdays = ReminderTimes(listOf(12 to 0), setOf(Calendar.MONDAY))
        val stacks = listOf(stack(1, StackReminder.Own(weekdays)))

        assertEquals(listOf(1L to 1), offers(stacks, null, at(30, 12, 0)))
        assertEquals(emptyList<Pair<Long, Int>>(), offers(stacks, null, at(29, 12, 0)))
    }
}
