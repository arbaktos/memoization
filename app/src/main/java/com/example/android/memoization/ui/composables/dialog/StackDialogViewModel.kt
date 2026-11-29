package com.example.android.memoization.ui.composables.dialog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.data.repository.LearningSettingsRepository
import com.example.android.memoization.data.repository.ReminderSettingsRepository
import com.example.android.memoization.data.repository.FolderRepository
import com.example.android.memoization.data.database.folderdb.FolderEntity
import kotlinx.coroutines.flow.map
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
    folderRepository: FolderRepository,
) : ViewModel() {
    val libraryPractice: StateFlow<PracticeSides> = learningSettings.practiceSides
        .stateIn(viewModelScope, SharingStarted.Eagerly, PracticeSides.DEFAULT)

    /** The library's reminder schedule; null while its notifications are switched off. */
    val libraryReminder: StateFlow<ReminderTimes?> = reminderSettings.libraryTimes
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The folders not deleted, by name: where a stack can go. */
    val folders: StateFlow<List<FolderEntity>> = folderRepository.folders()
        .map { all -> all.filter { it.deletedAt == null }.sortedBy { it.name.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
}
