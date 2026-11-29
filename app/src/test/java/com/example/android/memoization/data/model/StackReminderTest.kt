package com.example.android.memoization.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class StackReminderTest {

    private val own = StackReminder.Own(
        ReminderTimes(times = listOf(9 to 5, 18 to 30), days = setOf(Calendar.MONDAY, Calendar.FRIDAY))
    )

    @Test
    fun `every choice reads back as it was stored`() {
        listOf(StackReminder.Library, StackReminder.Off, own).forEach {
            assertEquals(it, StackReminder.fromStored(it.stored()))
        }
    }

    @Test
    fun `a stack that never chose follows the library`() {
        assertNull(StackReminder.Library.stored())
        assertEquals(StackReminder.Library, StackReminder.fromStored(null))
    }

    @Test
    fun `an own schedule with no days is kept, and reminds never`() {
        val noDays = StackReminder.Own(ReminderTimes(listOf(12 to 0), emptySet()))
        assertEquals(noDays, StackReminder.fromStored(noDays.stored()))
    }

    @Test
    fun `what cannot be read follows the library`() {
        listOf("", "garbage", "OWN:", "OWN:25:00;2", "OWN:12:00;9", "OWN:12:00").forEach {
            assertEquals(it, StackReminder.Library, StackReminder.fromStored(it))
        }
    }

    @Test
    fun `the effective schedule`() {
        val library = ReminderTimes.DEFAULT
        assertEquals(library, StackReminder.Library.effective(library))
        assertNull(StackReminder.Library.effective(null))
        assertNull(StackReminder.Off.effective(library))
        assertEquals(own.times, own.effective(null))
    }

    @Test
    fun `fires at one of its times on one of its days, to the minute`() {
        fun at(day: Int, hour: Int, minute: Int) = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(2026, Calendar.NOVEMBER, day, hour, minute)
        }
        // 2026-11-30 is a Monday, 2026-12-01 a Tuesday.
        assertTrue(own.times.firesAt(at(30, 18, 30)))
        assertFalse(own.times.firesAt(at(30, 18, 31)))
        assertFalse(own.times.firesAt(at(31, 18, 30)))
    }
}
