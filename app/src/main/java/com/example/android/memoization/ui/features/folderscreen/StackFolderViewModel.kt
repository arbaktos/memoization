package com.example.android.memoization.ui.features.folderscreen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.example.android.memoization.data.database.stackdb.StackEntity
import com.example.android.memoization.data.model.MemoFolder
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.repository.FolderRepository
import com.example.android.memoization.data.repository.LearningSettingsRepository
import com.example.android.memoization.data.repository.StackRepository
import com.example.android.memoization.data.repository.WordPairRepository
import com.example.android.memoization.data.model.WordPair
import com.example.android.memoization.ui.navigateToEditPair
import com.example.android.memoization.domain.usecases.UpdateStackUseCase
import com.example.android.memoization.ui.navigateToFolderMemorization
import com.example.android.memoization.ui.navigateToMemorization
import com.example.android.memoization.ui.navigateToNewPair
import com.example.android.memoization.ui.navigateToStackScreen
import com.example.android.memoization.utils.NO_STACK_ID
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One folder: its stacks, Study all, and what can be done to the folder itself. */
@HiltViewModel
class StackFolderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val folderRepository: FolderRepository,
    private val stackRepository: StackRepository,
    private val updateStack: UpdateStackUseCase,
    private val wordPairRepository: WordPairRepository,
    learningSettings: LearningSettingsRepository,
) : ViewModel() {

    // Matches StackFolderDestination.id
    private val folderId: Long = savedStateHandle.get<Long>("id") ?: -1L

    /** Gone once the folder is deleted, and the screen closes. */
    val folder: StateFlow<FolderState> = folderRepository.folder(folderId)
        .map { if (it == null) FolderState.Gone else FolderState.Shown(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolderState.Loading)

    val practiceSides: StateFlow<PracticeSides> = learningSettings.practiceSides
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PracticeSides.DEFAULT)

    fun rename(name: String) {
        viewModelScope.launch { folderRepository.rename(folderId, name) }
    }

    fun delete() {
        viewModelScope.launch { folderRepository.setDeleted(folderId, deleted = true) }
    }

    fun studyAll(navController: NavController, ahead: Boolean) = navController.navigateToFolderMemorization(folderId, ahead)

    fun study(navController: NavController, stack: MemoStack, ahead: Boolean) =
        navController.navigateToMemorization(stack.stackId, ahead)

    fun open(navController: NavController, stack: MemoStack) = navController.navigateToStackScreen(stack.stackId)

    fun addWord(navController: NavController, stack: MemoStack) =
        navController.navigateToNewPair(stack.stackId, stack.fromLanguage, stack.toLanguage)

    /** A new card, going into the folder itself unless the learner picks one of its stacks. */
    fun addCard(navController: NavController) =
        navController.navigateToNewPair(NO_STACK_ID, null, null, folderId = folderId)

    fun editWord(navController: NavController, pair: WordPair, folder: MemoFolder) =
        navController.navigateToEditPair(pair.wordPairId, folder.own?.fromLanguage, folder.own?.toLanguage)

    /** The folder's own words are deleted as a stack's are: hidden, and restorable. */
    fun setWordDeleted(pair: WordPair, deleted: Boolean) {
        viewModelScope.launch { wordPairRepository.setDeleted(listOf(pair.wordPairId), deleted) }
    }

    /** A stack made here goes into this folder, unless the dialog moved it elsewhere. */
    fun addStackAndOpenIt(stack: MemoStack, navController: NavController) {
        viewModelScope.launch {
            val id = stackRepository.insertStack(StackEntity.create(stack))
            navController.navigateToStackScreen(id)
        }
    }

    fun pin(stack: MemoStack) {
        viewModelScope.launch {
            updateStack(stack.copy(pinnedTime = if (stack.pinnedTime == null) System.currentTimeMillis() else null))
        }
    }

    fun setStackDeleted(stack: MemoStack, deleted: Boolean) {
        viewModelScope.launch { stackRepository.setStackDeleted(stack.stackId, deleted) }
    }

}

sealed interface FolderState {
    data object Loading : FolderState
    /**
     * Not a data class on purpose: a stack's words are not part of its equality (MemoStack),
     * so a folder that only gained a word would equal the one before, and the StateFlow would
     * drop it as a repeat. Each load is new.
     */
    class Shown(val folder: MemoFolder) : FolderState
    data object Gone : FolderState
}
