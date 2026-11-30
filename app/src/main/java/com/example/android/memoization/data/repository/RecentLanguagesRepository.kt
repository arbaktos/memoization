package com.example.android.memoization.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** The languages picked last, for any side of any stack: the picker offers them first. */
@Singleton
class RecentLanguagesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    /** Api codes, the latest first. */
    val recent: Flow<List<String>> = dataStore.data.map { prefs ->
        prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()
    }

    suspend fun picked(code: String) {
        dataStore.edit { prefs ->
            val before = prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()
            prefs[KEY] = (listOf(code) + before.filter { it != code }).take(KEPT).joinToString(SEPARATOR)
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("recent_languages")
        const val SEPARATOR = "|"
        /** More than the picker shows: two codes of one language count as one there. */
        const val KEPT = 10
    }
}
