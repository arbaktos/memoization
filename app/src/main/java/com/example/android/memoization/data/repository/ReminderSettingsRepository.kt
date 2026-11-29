package com.example.android.memoization.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.utils.DatastoreKey
import com.example.android.memoization.utils.SettingsDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/** The library's notification settings, which every stack without its own choice follows. */
@Singleton
class ReminderSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    /** The library's schedule; null while its notifications are switched off. */
    val libraryTimes: Flow<ReminderTimes?> = dataStore.data
        .map { prefs -> if (prefs[DatastoreKey.TO_SHOW_NOTIFICATIONS] != false) timesOf(prefs) else null }
        .distinctUntilChanged()

    private fun timesOf(prefs: Preferences) = ReminderTimes(times = notifTimes(prefs), days = enabledWeekDays(prefs))

    /** Times of day the learner asked for, defaulting to a single 12:00 reminder. */
    private fun notifTimes(prefs: Preferences): List<Pair<Int, Int>> {
        val timesADay = (prefs[DatastoreKey.TIMES_A_DAY] ?: SettingsDefaults.MIN_TIMES_A_DAY)
            .coerceIn(SettingsDefaults.MIN_TIMES_A_DAY, SettingsDefaults.MAX_TIMES_A_DAY)
        return (0 until timesADay).map { index ->
            val hour = prefs[HOUR_KEYS[index]] ?: SettingsDefaults.DEFAULT_HOUR_NOTIFICATION
            val minute = prefs[MINUTE_KEYS[index]] ?: SettingsDefaults.DEFAULT_MINUTE_NOTIFICATION
            hour to minute
        }
    }

    /** Calendar.DAY_OF_WEEK values the learner enabled; every day until they say otherwise. */
    private fun enabledWeekDays(prefs: Preferences): Set<Int> =
        DAY_KEYS.filterValues { prefs[it] ?: true }.keys

    private companion object {
        val HOUR_KEYS = listOf(
            DatastoreKey.NOTIF_HOUR, DatastoreKey.NOTIF_HOUR_2, DatastoreKey.NOTIF_HOUR_3, DatastoreKey.NOTIF_HOUR_4,
        )
        val MINUTE_KEYS = listOf(
            DatastoreKey.NOTIF_MINUTE, DatastoreKey.NOTIF_MINUTE_2, DatastoreKey.NOTIF_MINUTE_3, DatastoreKey.NOTIF_MINUTE_4,
        )
        val DAY_KEYS = mapOf(
            Calendar.MONDAY to DatastoreKey.NOTIF_MONDAY,
            Calendar.TUESDAY to DatastoreKey.NOTIF_TUESDAY,
            Calendar.WEDNESDAY to DatastoreKey.NOTIF_WEDNESDAY,
            Calendar.THURSDAY to DatastoreKey.NOTIF_THURSDAY,
            Calendar.FRIDAY to DatastoreKey.NOTIF_FRIDAY,
            Calendar.SATURDAY to DatastoreKey.NOTIF_SATURDAY,
            Calendar.SUNDAY to DatastoreKey.NOTIF_SUNDAY,
        )
    }
}
