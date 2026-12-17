package com.example.android.memoization.ui.features.language

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.memoization.data.repository.RecentLanguagesRepository
import com.example.android.memoization.utils.LoadingState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.vasilisasycheva.translation.data.TranslationState
import ru.vasilisasycheva.translation.domain.TranslationRepo
import javax.inject.Inject

/** The language picker's data: the api's languages by group, the recent ones, the keyboards. */
@HiltViewModel
class LanguagePickerViewModel @Inject constructor(
    application: Application,
    private val translationRepo: TranslationRepo,
    private val recentRepo: RecentLanguagesRepository,
) : AndroidViewModel(application) {

    private val _groups = MutableStateFlow<LoadingState<List<LanguageGroup>>>(LoadingState.Loading)
    val groups: StateFlow<LoadingState<List<LanguageGroup>>> = _groups.asStateFlow()

    val recent: StateFlow<List<String>> = recentRepo.recent
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _keyboards = MutableStateFlow(emptyList<KeyboardLayout>())
    val keyboards: StateFlow<List<KeyboardLayout>> = _keyboards.asStateFlow()

    init {
        load()
        refreshKeyboards()
    }

    fun load() {
        _groups.value = LoadingState.Loading
        viewModelScope.launch {
            _groups.value = when (val state = translationRepo.getLanguages()) {
                is TranslationState.Success<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    val items = state.content as List<ru.vasilisasycheva.translation.api.LanguageItem>
                    LoadingState.Collected(LanguageChoice.groups(items.map { it.full_code to it.englishName }))
                }
                is TranslationState.Error -> LoadingState.Error
                is TranslationState.Loading -> LoadingState.Loading
            }
        }
    }

    /** Read again on return from the system settings, where a keyboard may have been added. */
    fun refreshKeyboards() {
        _keyboards.value = InstalledKeyboards.read(getApplication())
    }

    fun picked(code: String) {
        viewModelScope.launch { recentRepo.picked(code) }
    }
}
