package com.example.android.memoization.ui.features.addnewpair

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.android.memoization.R
import com.example.android.memoization.data.model.WordPair
import com.example.android.memoization.data.repository.WordDraft
import com.example.android.memoization.data.repository.WordDraftRepository
import com.example.android.memoization.data.repository.WordPairRepository
import com.example.android.memoization.domain.usecases.GetStackUseCase
import com.example.android.memoization.domain.usecases.GetWordPairLoadingStateUseCase
import com.example.android.memoization.ui.features.BaseViewModel
import com.example.android.memoization.utils.Default_folder_ID
import com.example.android.memoization.utils.FROM_LANGUAGE
import com.example.android.memoization.utils.LoadingState
import com.example.android.memoization.utils.STACK_ID
import com.example.android.memoization.utils.FOLDER_ID
import com.example.android.memoization.utils.NO_STACK_ID
import com.example.android.memoization.utils.NO_FOLDER_ID
import com.example.android.memoization.data.model.MemoFolder
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import com.example.android.memoization.data.repository.FolderRepository
import com.example.android.memoization.utils.TO_LANGUAGE
import com.example.android.memoization.utils.WORD
import com.example.android.memoization.utils.WORD_PAIR_ID
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.vasilisasycheva.translation.data.TranslationState
import ru.vasilisasycheva.translation.domain.TranslationRepo
import javax.inject.Inject

/**
 * Adding a word, or editing one (design handoff "Добавление карточки", 11b). The two fields'
 * text lives here, so a translation or a draft can fill them and a rotation keeps them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddNewPairViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: WordPairRepository,
    private val translationRepo: TranslationRepo,
    private val drafts: WordDraftRepository,
    private val getWordPairLoadingState: GetWordPairLoadingStateUseCase,
    getStackUseCase: GetStackUseCase,
    private val folderRepository: FolderRepository,
) : BaseViewModel<LoadingState<WordPair>>() {

    // EditPairDestination carries a word pair id, NewPairDestination carries a stack id
    private val currentWpId: Long? = savedStateHandle[WORD_PAIR_ID]

    val editMode: Boolean = currentWpId != null

    /**
     * A new card from the library's "+" names no stack: the learner picks it on this screen,
     * and the languages - labels, keyboards, translation - follow the stack picked.
     */
    val picksStack: Boolean = !editMode && savedStateHandle.get<Long>(STACK_ID) == NO_STACK_ID

    /** The stack's two languages, from the way in, or from the stack picked here. */
    private val languages = MutableStateFlow<Pair<String?, String?>>(
        savedStateHandle.get<String>(FROM_LANGUAGE) to savedStateHandle.get<String>(TO_LANGUAGE)
    )

    /**
     * A word shared in from another app, already in the pair before the learner types: the
     * word field starts with it and the explanation field is the one waiting for an answer.
     */
    val sharedWord: String? = savedStateHandle[WORD]

    /**
     * Drafts are kept per stack, for words typed here; an edit or a shared word starts from
     * what it brings, and a card whose stack is still to be picked has no stack to keep one in.
     */
    private val keepsDraft = !editMode && sharedWord == null && !picksStack

    /** The two fields' languages, as the screen shows and types them. */
    data class Languages(
        /** "SR", "RU": in front of each field's label; null when the stack names no language. */
        val wordLabel: String?,
        val meaningLabel: String?,
        /** Keyboard language hints for the two fields; null when the stack names no language. */
        val wordKeyboard: String?,
        val meaningKeyboard: String?,
        /** Both set on the stack: only then does translating mean anything. */
        val canTranslate: Boolean,
    )

    private fun languagesOf(from: String?, to: String?, keyboards: Pair<String?, String?> = null to null) = Languages(
        wordLabel = languageLabel(from),
        meaningLabel = languageLabel(to),
        // The layout picked for the side in the stack's settings, else the side's language.
        wordKeyboard = keyboards.first ?: keyboardLocaleTag(from),
        meaningKeyboard = keyboards.second ?: keyboardLocaleTag(to),
        canTranslate = !from.isNullOrBlank() && !to.isNullOrBlank(),
    )

    private val _word = MutableStateFlow(sharedWord.orEmpty())
    val word: StateFlow<String> = _word.asStateFlow()

    private val _meaning = MutableStateFlow("")
    val meaning: StateFlow<String> = _meaning.asStateFlow()

    /** The meaning came from the translator and is untouched since; the field says so. */
    private val _autoTranslated = MutableStateFlow(false)
    val autoTranslated: StateFlow<Boolean> = _autoTranslated.asStateFlow()

    /** The fields hold what was left unsaved last time; the screen offers to clear it. */
    private val _fromDraft = MutableStateFlow(false)
    val fromDraft: StateFlow<Boolean> = _fromDraft.asStateFlow()

    private val _translating = MutableStateFlow(false)
    val translating: StateFlow<Boolean> = _translating.asStateFlow()


    private var currentWordPair: WordPair? = null
    private val TAG = "AddNewPairViewModel"

    /** Known at once when adding; when editing, once the pair is loaded; picked, from "+". */
    private val stackId = MutableStateFlow<Long?>(savedStateHandle.get<Long>(STACK_ID)?.takeIf { it != NO_STACK_ID })

    /**
     * Where a card can go: a stack, named with its folder ("Испанский · Глаголы"), or a folder
     * itself ([folder] set), whose own words it joins - [stackId] is null until it has any.
     */
    data class StackChoice(
        val stackId: Long?,
        val label: String,
        val fromLanguage: String?,
        val toLanguage: String?,
        val folder: MemoFolder? = null,
    )

    /** What the learner picked, from "+"; the screen names it in the picker row. */
    private val _picked = MutableStateFlow<StackChoice?>(null)
    val picked: StateFlow<StackChoice?> = _picked.asStateFlow()

    /** A card needs somewhere to go, as well as both its sides. */
    val canSave: StateFlow<Boolean> = combine(_word, _meaning, stackId, _picked) { word, meaning, stack, picked ->
        word.isNotBlank() && meaning.isNotBlank() && (stack != null || picked?.folder != null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** The folder a card from a folder's screen starts in. */
    private var startFolderId: Long? = savedStateHandle.get<Long>(FOLDER_ID)?.takeIf { it != NO_FOLDER_ID }

    /** Made from a folder's screen: the folder itself is picked already. */
    val startsInFolder: Boolean = startFolderId != null

    /**
     * Each folder itself, then its stacks, then the stacks in the root, for [picksStack]; empty
     * otherwise. A folder itself takes the languages of its own words, or of its first stack
     * that names both.
     */
    val stackChoices: StateFlow<List<StackChoice>> =
        (if (picksStack) folderRepository.library() else emptyFlow())
            .map { library ->
                library.folders.flatMap { folder ->
                    val langs = folder.own ?: folder.stacks.firstOrNull { it.fromLanguage != null && it.toLanguage != null }
                    listOf(StackChoice(folder.own?.stackId, folder.name, langs?.fromLanguage, langs?.toLanguage, folder)) +
                        folder.stacks.map { StackChoice(it.stackId, "${folder.name} · ${it.name}", it.fromLanguage, it.toLanguage) }
                } + library.rootStacks.map { StackChoice(it.stackId, it.name, it.fromLanguage, it.toLanguage) }
            }
            .onEach { choices ->
                val start = startFolderId ?: return@onEach
                choices.firstOrNull { it.folder?.folderId == start }?.let { onStackPicked(it) }
                startFolderId = null
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun onStackPicked(choice: StackChoice) {
        _picked.value = choice
        stackId.value = choice.stackId
        languages.value = choice.fromLanguage to choice.toLanguage
    }

    private val stack = stackId.filterNotNull()
        .flatMapLatest { getStackUseCase(it) }
        .map { (it as? LoadingState.Collected)?.content }

    val stackName: StateFlow<String?> = stack.map { it?.name }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Each side's keyboard layout, if the stack's settings picked one. */
    private val keyboards: Flow<Pair<String?, String?>> = stack.map { (it?.fromKeyboard to it?.toKeyboard) }
        .onStart { emit(null to null) }

    val fieldLanguages: StateFlow<Languages> = combine(languages, keyboards) { (from, to), keyboards -> languagesOf(from, to, keyboards) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, languages.value.let { (f, t) -> languagesOf(f, t) })

    init {
        if (currentWpId == null && stackId.value == null && !picksStack) {
            updateToastMessage(R.string.someting_went_wrong)
        }
        viewModelScope.launch {
            if (currentWpId != null) {
                val pair = getWordPairLoadingState(currentWpId)
                    .filterIsInstance<LoadingState.Collected<WordPair>>().first().content
                currentWordPair = pair
                stackId.value = pair.parentStackId
                _word.value = pair.word1
                _meaning.value = pair.word2.orEmpty()
            } else if (keepsDraft) {
                val draft = stackId.value?.let { drafts.draft(it) } ?: return@launch
                // Typing already begun wins over the draft.
                if (_word.value.isEmpty() && _meaning.value.isEmpty()) {
                    _word.value = draft.word
                    _meaning.value = draft.meaning
                    _fromDraft.value = true
                }
            }
        }
    }

    fun onWordChange(word: String) {
        _word.value = word
    }

    fun onMeaningChange(meaning: String) {
        _meaning.value = meaning
        _autoTranslated.value = false
    }

    fun onTranslate() {
        val (from, to) = languages.value
        val wordToTranslate = _word.value
        if (from.isNullOrBlank() || to.isNullOrBlank() || wordToTranslate.isBlank()) return

        viewModelScope.launch {
            _translating.value = true
            when (val state = translationRepo.getTranslation(from, to, wordToTranslate)) {
                is TranslationState.Success<*> -> {
                    val translated = state.content as? String
                    if (translated.isNullOrBlank()) {
                        updateToastMessage(R.string.translation_error)
                    } else {
                        _meaning.value = translated
                        _autoTranslated.value = true
                    }
                }
                is TranslationState.Error -> {
                    // The api's or the network's own words are English and technical; the
                    // learner reads ours, the log keeps theirs.
                    Log.w(TAG, "Translation failed: ${state.errorMessage}")
                    updateToastMessage(R.string.translation_error)
                }
                is TranslationState.Loading -> Unit
            }
            _translating.value = false
        }
    }

    /** Saves the pair; the caller waits for it before leaving the screen. */
    suspend fun save() {
        // The folder's first own word makes the stack its own words are kept in.
        if (stackId.value == null) _picked.value?.folder?.let { stackId.value = folderRepository.ownStack(it) }
        val pair = currentWordPair?.copy(word1 = _word.value, word2 = _meaning.value)
            ?: WordPair(parentStackId = stackId.value ?: Default_folder_ID, word1 = _word.value, word2 = _meaning.value)
        if (editMode) repo.updateWordPairInDb(pair) else repo.insertWordPair(pair)
        if (keepsDraft) stackId.value?.let { drafts.clear(it) }
    }

    /** Saves the pair and empties the fields for the next one. */
    suspend fun saveAndNext() {
        save()
        clearFields()
    }

    /** Leaving without saving: whatever is typed waits as a draft for the next visit. */
    suspend fun keepDraft() {
        if (!keepsDraft) return
        val id = stackId.value ?: return
        drafts.keep(id, WordDraft(_word.value, _meaning.value))
    }

    /** Throws away last time's draft, in the fields and in storage. */
    fun clearDraft() {
        clearFields()
        viewModelScope.launch { stackId.value?.let { drafts.clear(it) } }
    }

    private fun clearFields() {
        _word.value = ""
        _meaning.value = ""
        _autoTranslated.value = false
        _fromDraft.value = false
    }

    override fun getDataToDisplay(): Flow<LoadingState<WordPair>> = emptyFlow()
}
