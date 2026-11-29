package com.example.android.memoization.ui.composables.dialog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.data.repository.LearningSettingsRepository
import com.example.android.memoization.data.repository.ReminderSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The library's Practice sides and reminders, which a stack without its own choice follows. */
@HiltViewModel
class StackDialogViewModel @Inject constructor(
    learningSettings: LearningSettingsRepository,
    reminderSettings: ReminderSettingsRepository,
) : ViewModel() {
    val libraryPractice: StateFlow<PracticeSides> = learningSettings.practiceSides
        .stateIn(viewModelScope, SharingStarted.Eagerly, PracticeSides.DEFAULT)

    /** The library's reminder schedule; null while its notifications are switched off. */
    val libraryReminder: StateFlow<ReminderTimes?> = reminderSettings.libraryTimes
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
