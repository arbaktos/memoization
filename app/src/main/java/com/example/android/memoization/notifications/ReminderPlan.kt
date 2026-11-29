package com.example.android.memoization.notifications

import com.example.android.memoization.data.model.BaseStack
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.data.model.StackReminder
import java.util.Calendar
import java.util.TimeZone

/**
 * Reminders across the library: every stack reminds on its own schedule - the library's,
 * none, or one of its own (StackReminder) - and the app keeps a single alarm, at the earliest
 * of them. When it goes off, the stacks whose schedule it was are the ones offered.
 */
object ReminderPlan {

    /** At most this many stacks are offered; a notification has room for three actions. */
    const val MAX_OFFERED = 3

    /** A stack offered by a reminder, with the pairs it has to review. */
    data class Offer(val stack: MemoStack, val duePairs: Int)

    /**
     * The next moment any stack reminds, after [from]; null when none does.
     * [library] is the library's schedule, null while its notifications are switched off.
     * Only the stacks' rows are needed, not their pairs: a stack with nothing to review when
     * the time comes is simply not offered.
     */
    fun nextTriggerAt(
        stacks: List<BaseStack>,
        library: ReminderTimes?,
        from: Calendar = Calendar.getInstance(),
    ): Long? = schedules(stacks, library)
        .mapNotNull { ReminderSchedule.nextTriggerAt(it.times, it.days, from) }
        .minOrNull()

    /**
     * The stacks to offer for the reminder that fired at [firedAt]: those whose schedule it was,
     * with something to review, the most to review first.
     */
    fun offers(
        stacks: List<MemoStack>,
        library: ReminderTimes?,
        libraryPractice: PracticeSides,
        firedAt: Calendar,
        now: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault(),
    ): List<Offer> = stacks
        .filter { isLive(it) && it.words.isNotEmpty() }
        .filter { it.ownReminder.effective(library)?.firesAt(firedAt) == true }
        .map { Offer(it, it.duePairs(it.practice(libraryPractice), now, zone).size) }
        .filter { it.duePairs > 0 }
        .sortedByDescending { it.duePairs }
        .take(MAX_OFFERED)

    private fun schedules(stacks: List<BaseStack>, library: ReminderTimes?): Set<ReminderTimes> =
        stacks.filter(::isLive).mapNotNull { StackReminder.fromStored(it.reminder).effective(library) }.toSet()

    /** A deleted stack has nothing to remind about. */
    private fun isLive(stack: BaseStack): Boolean = stack.isVisible && stack.deletedAt == null
}
