package com.example.android.memoization.data.model

import java.util.Calendar

/**
 * When reminders come: [times] of day, as hour to minute, on [days] of the week
 * ([Calendar.DAY_OF_WEEK] values). The library has one of these in the settings, and a stack
 * can have its own (see [StackReminder]).
 */
data class ReminderTimes(
    val times: List<Pair<Int, Int>>,
    val days: Set<Int>,
) {

    /** Whether a reminder is due at [moment]: one of the times, to the minute, on one of the days. */
    fun firesAt(moment: Calendar): Boolean =
        moment.get(Calendar.DAY_OF_WEEK) in days &&
            (moment.get(Calendar.HOUR_OF_DAY) to moment.get(Calendar.MINUTE)) in times

    companion object {
        val EVERY_DAY: Set<Int> = (Calendar.SUNDAY..Calendar.SATURDAY).toSet()

        /** What a stack starts its own schedule from, and the library's until it is changed. */
        val DEFAULT = ReminderTimes(times = listOf(12 to 0), days = EVERY_DAY)
    }
}

/** Whether, and when, a stack reminds the learner about itself. */
sealed interface StackReminder {

    /** As the library's settings say: their schedule, or nothing while they are switched off. */
    data object Library : StackReminder

    /** Never: the stack is left out of every reminder. */
    data object Off : StackReminder

    /** On a schedule of its own, whatever the library's settings say. */
    data class Own(val times: ReminderTimes) : StackReminder

    /** The schedule this stack reminds on, given the library's; null for none. */
    fun effective(library: ReminderTimes?): ReminderTimes? = when (this) {
        Library -> library
        Off -> null
        is Own -> times
    }

    /** How it is kept in the stack's row; [fromStored] reads it back. */
    fun stored(): String? = when (this) {
        Library -> null
        Off -> OFF
        is Own -> OWN + times.times.joinToString(",") { (h, m) -> "%02d:%02d".format(h, m) } +
            ";" + times.days.sorted().joinToString(",")
    }

    companion object {
        private const val OFF = "OFF"
        private const val OWN = "OWN:"

        /** Null, and anything that cannot be read, follows the library. */
        fun fromStored(stored: String?): StackReminder = when {
            stored == null -> Library
            stored == OFF -> Off
            stored.startsWith(OWN) -> parseOwn(stored.removePrefix(OWN)) ?: Library
            else -> Library
        }

        private fun parseOwn(body: String): Own? {
            val parts = body.split(";")
            if (parts.size != 2) return null
            val times = parts[0].split(",").filter { it.isNotBlank() }.map { time ->
                val (h, m) = time.split(":").takeIf { it.size == 2 } ?: return null
                val hour = h.toIntOrNull()?.takeIf { it in 0..23 } ?: return null
                val minute = m.toIntOrNull()?.takeIf { it in 0..59 } ?: return null
                hour to minute
            }
            val days = parts[1].split(",").filter { it.isNotBlank() }.map { day ->
                day.toIntOrNull()?.takeIf { it in ReminderTimes.EVERY_DAY } ?: return null
            }.toSet()
            if (times.isEmpty()) return null
            return Own(ReminderTimes(times, days))
        }
    }
}
