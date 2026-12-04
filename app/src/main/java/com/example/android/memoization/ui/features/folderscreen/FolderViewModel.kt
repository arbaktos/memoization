package com.example.android.memoization.ui.features.folderscreen

import android.net.Uri
import android.util.Log
import androidx.lifecycle.LiveData
import com.example.android.memoization.data.anki.AnkiImportResult
import com.example.android.memoization.data.anki.AnkiImporter
import com.example.android.memoization.data.anki.NotAnAnkiPackageException
import com.example.android.memoization.ui.composables.dialog.AnkiImportOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.example.android.memoization.data.database.stackdb.StackEntity
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.repository.LearningSettingsRepository
import com.example.android.memoization.data.repository.StackRepository
import com.example.android.memoization.data.repository.FolderRepository
import com.example.android.memoization.data.model.Library
import com.example.android.memoization.data.model.MemoFolder
import com.example.android.memoization.ui.navigateToFolderMemorization
import com.example.android.memoization.ui.navigateToStackFolder
import com.example.android.memoization.utils.NO_STACK_ID
import kotlinx.coroutines.flow.catch
import com.example.android.memoization.domain.usecases.GetStacksWithWordsUseCase
import com.example.android.memoization.domain.usecases.UpdateStackUseCase
import com.example.android.memoization.ui.features.BaseViewModel
import com.example.android.memoization.ui.navigateToMemorization
import com.example.android.memoization.ui.navigateToNewPair
import com.example.android.memoization.ui.navigateToStackScreen
import com.example.android.memoization.utils.LoadingState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import com.example.android.memoization.data.database.stackdb.toMemoStack
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject


@HiltViewModel
class FolderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private var stackRepository: StackRepository,
    val getStacksWithWordsUseCase: GetStacksWithWordsUseCase,
    val updateStackUseCase: UpdateStackUseCase,
    learningSettings: LearningSettingsRepository,
    private val ankiImporter: AnkiImporter,
    private val folderRepository: FolderRepository,
) : BaseViewModel<LoadingState<Library>>() {

    val practiceSides = learningSettings.practiceSides.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(STOP_COLLECTING_AFTER_MS), PracticeSides.DEFAULT
    )

    private var _showAddStackDialog: MutableLiveData<Boolean> = MutableLiveData(false)
    val showAddStackDialog: LiveData<Boolean> = _showAddStackDialog

    // Built once: collectAsState keys on the flow instance, so a new one per
    // recomposition would restart collection and recompose forever.
    private val library: Flow<LoadingState<Library>> by lazy {
        folderRepository.library().map<Library, LoadingState<Library>> { LoadingState.Collected(it) }
            .catch { emit(LoadingState.Error) }
    }

    fun updateStack(stack: MemoStack) {
        viewModelScope.launch(Dispatchers.IO) {
            updateStackUseCase(stack)
        }
    }

    private val _ankiImport = MutableStateFlow<AnkiImportState>(AnkiImportState.Idle)
    val ankiImport: StateFlow<AnkiImportState> = _ankiImport.asStateFlow()

    /** Chosen in the dialog before the file picker opens; kept across the trip to it. */
    fun setAnkiImportOptions(options: AnkiImportOptions) {
        handle[ANKI_PRACTICE] = options.practiceSides
        handle[ANKI_RESET] = options.resetProgress
    }

    /** Imports the Anki package the learner picked; the screen shows the outcome once. */
    fun importAnki(uri: Uri) {
        val practiceSides = handle.get<String>(ANKI_PRACTICE)
        val resetProgress = handle.get<Boolean>(ANKI_RESET) ?: false
        if (_ankiImport.value == AnkiImportState.Running) return
        _ankiImport.value = AnkiImportState.Running
        viewModelScope.launch {
            _ankiImport.value = try {
                AnkiImportState.Done(withContext(Dispatchers.IO) { ankiImporter.import(uri, practiceSides, resetProgress) })
            } catch (e: NotAnAnkiPackageException) {
                Log.w(TAG, "Not an Anki package", e)
                AnkiImportState.NotAnki
            } catch (e: Exception) {
                Log.e(TAG, "Anki import failed", e)
                AnkiImportState.Failed
            }
        }
    }

    fun onAnkiImportReported() {
        if (_ankiImport.value != AnkiImportState.Running) _ankiImport.value = AnkiImportState.Idle
    }

    fun showAddStackDialog(toShow: Boolean) {
        _showAddStackDialog.postValue(toShow)
    }

    /** Deleting a stack hides it; the words stay, so an undo or a restore costs nothing. */
    fun hideStack(stack: MemoStack) = unhideStack(stack.stackId, hidden = true)

    fun unhideStack(stack: MemoStack) = unhideStack(stack.stackId)

    fun createFolder(name: String) {
        viewModelScope.launch { folderRepository.createFolder(name.trim()) }
    }

    /** Deleting a folder hides it; its stacks stand in the root until it is restored. */
    fun setFolderDeleted(folder: MemoFolder, deleted: Boolean) {
        viewModelScope.launch { folderRepository.setDeleted(folder.folderId, deleted) }
    }

    fun onPinFolder(folder: MemoFolder) {
        viewModelScope.launch { folderRepository.setPinned(folder.folderId, folder.pinnedTime == null) }
    }

    fun onOpenFolder(navController: NavController, folder: MemoFolder) {
        navController.navigateToStackFolder(folder.folderId)
    }

    fun onStudyFolder(navController: NavController, folder: MemoFolder, ahead: Boolean) {
        navController.navigateToFolderMemorization(folder.folderId, ahead)
    }

    /** A new card with the stack still to be picked, on the card screen itself. */
    fun onAddCard(navController: NavController) {
        navController.navigateToNewPair(stackId = NO_STACK_ID, fromLanguage = null, toLanguage = null)
    }

    /** A stack deleted from its own screen, handed back here so the list can offer the undo. */
    val hiddenFromStackScreen: StateFlow<Long?> = savedStateHandle.getStateFlow(HIDDEN_STACK_ID, null)
    private val handle = savedStateHandle

    fun hiddenStackName(): String = handle.get<String>(HIDDEN_STACK_NAME).orEmpty()

    fun onHiddenStackShown() {
        handle[HIDDEN_STACK_ID] = null
    }

    fun unhideStack(stackId: Long, hidden: Boolean = false) {
        viewModelScope.launch { stackRepository.setStackDeleted(stackId, deleted = hidden) }
    }

    fun addStackAndOpenIt(stack: MemoStack, navController: NavController) {
        viewModelScope.launch {
            val stackId = stackRepository.insertStack(StackEntity.create(stack))
            navController.navigateToStackScreen(stackId)
        }
    }

    fun onNavigateToStack(navController: NavController, stackId: Long) {
        navController.navigateToStackScreen(stackId)
    }

    fun onAddNewWord(navController: NavController, stack: MemoStack) {
        navController.navigateToNewPair(
            stackId = stack.stackId,
            fromLanguage = stack.fromLanguage,
            toLanguage = stack.toLanguage
        )
    }

    override fun getDataToDisplay(): Flow<LoadingState<Library>> {
        return library
    }

    /** Study: what is due, or - with nothing due - every practised side ahead of time. */
    fun onPlayWords(navController: NavController, stackId: Long, ahead: Boolean) {
        navController.navigateToMemorization(stackId, ahead)
    }

    companion object {
        private const val TAG = "FolderViewModel"
        private const val STOP_COLLECTING_AFTER_MS = 5_000L
        /** Keys in the stack list's saved state, set by the stack screen as it closes. */
        const val HIDDEN_STACK_ID = "hiddenStackId"
        const val HIDDEN_STACK_NAME = "hiddenStackName"
        private const val ANKI_PRACTICE = "ankiPractice"
        private const val ANKI_RESET = "ankiReset"
    }

    fun onPin(stack: MemoStack) {
        if (stack.pinnedTime == null) updateStack(stack.copy(pinnedTime = System.currentTimeMillis()))
        else updateStack(stack.copy(pinnedTime = null))
    }
}

sealed interface AnkiImportState {
    object Idle : AnkiImportState
    object Running : AnkiImportState
    data class Done(val result: AnkiImportResult) : AnkiImportState
    object NotAnki : AnkiImportState
    object Failed : AnkiImportState
}
