package com.example.android.memoization.ui.features.memoizationscreen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.repository.LearningSettingsRepository
import com.example.android.memoization.data.repository.ReviewLogRepository
import com.example.android.memoization.data.repository.SideRepository
import com.example.android.memoization.data.repository.FolderRepository
import com.example.android.memoization.data.repository.StackRepository
import com.example.android.memoization.domain.session.Stamina
import com.example.android.memoization.domain.session.folderSessionSides
import com.example.android.memoization.utils.NO_FOLDER_ID
import com.example.android.memoization.di.ApplicationScope
import com.example.android.memoization.domain.scheduler.Rating
import com.example.android.memoization.domain.session.MemorizationSession
import com.example.android.memoization.domain.session.SessionEnding
import com.example.android.memoization.domain.session.SessionSide
import com.example.android.memoization.domain.session.SessionSummary
import com.example.android.memoization.domain.session.aheadSessionSides
import com.example.android.memoization.domain.session.dueSessionSides
import com.example.android.memoization.domain.session.stamina
import com.example.android.memoization.domain.usecases.GetStackUseCase
import com.example.android.memoization.utils.LoadingState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MemoizationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sideRepository: SideRepository,
    private val reviewLog: ReviewLogRepository,
    private val stackRepository: StackRepository,
    private val folderRepository: FolderRepository,
    @ApplicationScope private val appScope: CoroutineScope,
    getStackUseCase: GetStackUseCase,
    learningSettings: LearningSettingsRepository,
) : ViewModel() {

    private val stackId: Long = savedStateHandle.get<Long>(STACK_ID_ARG) ?: NO_STACK_ID_PASSED
    private val ahead: Boolean = savedStateHandle.get<Boolean>(AHEAD_ARG) ?: false
    /** Set when the session studies a whole folder; see MemorizationDestination. */
    private val folderId: Long? = savedStateHandle.get<Long>(FOLDER_ID_ARG)?.takeIf { it != NO_FOLDER_ID }

    private var session: MemorizationSession? = null

    /** The log row of this sitting; answers are written against it. */
    private var sessionId: Long = 0

    /** When the side now on screen appeared, so an answer can record how long it took. */
    private var shownAt: Long = 0

    /** Why the card is turned over to its answer. */
    enum class Turned {
        /** After Hard: waiting for the learner to say whether they had it right; see [onCheck]. */
        CHECK,
        /** After Forgot: already rated, the answer up until the learner moves on; see [onNext]. */
        FORGOT,
    }

    /**
     * The session as the screen draws it. [card] is the side on the card - the session's current
     * one, or, while [turned] is [Turned.FORGOT], the side just forgotten, which the session has
     * already sent to the back. [cardSerial] changes whenever another side comes onto the card,
     * so the card starts face-up for it. One value, so the next side and the card turning back
     * arrive in the same frame and the next side's answer is never shown. [summary] is set once
     * the session has ended, however it ended.
     */
    data class Screen(
        val session: MemorizationSession.State,
        val card: SessionSide?,
        val cardSerial: Int,
        val turned: Turned? = null,
        val summary: SessionSummary? = null,
    )

    private fun faceUp(state: MemorizationSession.State) = Screen(
        session = state,
        card = state.current,
        cardSerial = state.serial,
        summary = if (state.isFinished) session?.summary() else null,
    )

    /** null while the stack is loading. */
    private val _state = MutableStateFlow<Screen?>(null)
    val state: StateFlow<Screen?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // One snapshot: the session owns the queue from here on, so the database
            // re-emitting after each rating must not reshuffle or shrink it.
            val library = learningSettings.practiceSides.first()
            val (batch, offerStopFrom) = if (folderId != null) {
                val folder = folderRepository.folder(folderId).first()
                val stacks = folder?.allStacks.orEmpty()
                stacks.folderSessionSides(library, ahead) to (folder?.stamina ?: Stamina()).offerFrom
            } else {
                val stack = getStackUseCase(stackId)
                    .filterIsInstance<LoadingState.Collected<MemoStack>>()
                    .first()
                    .content
                val practice = stack.practice(library)
                val sides = if (ahead) stack.aheadSessionSides(practice) else stack.dueSessionSides(practice)
                sides to stack.stamina.offerFrom
            }
            val now = System.currentTimeMillis()
            // The session row is written before the first side is shown, so every answer has
            // a session to belong to; an empty sitting is recorded too, and finished at once.
            sessionId = reviewLog.startSession(stackId, batch.size, now, folderId)
            shownAt = now
            val started = MemorizationSession(batch, offerStopFrom = offerStopFrom)
                .also { session = it; _state.value = faceUp(it.state()) }
            if (batch.isEmpty()) reviewLog.finishSession(sessionId, SessionEnding.DRAINED, started.state(), now)
        }
    }

    /** Easy: rated, and the next side straight away. */
    fun onEasy() {
        if (_state.value?.turned != null) return
        rate(Rating.Easy)?.let { _state.value = faceUp(it) }
    }

    /**
     * Forgot is rated at once - leaving now loses nothing - and the card turns over to the
     * answer, so the learner sees what they could not recall. The side's time on screen stops
     * at the tap; [onNext] moves on.
     */
    fun onForgot() {
        val screen = _state.value?.takeIf { it.turned == null } ?: return
        val card = screen.card ?: return
        val after = rate(Rating.Again) ?: return
        _state.value = Screen(after, card, screen.cardSerial, Turned.FORGOT)
    }

    /** From the answer of a forgotten side to the next side. */
    fun onNext() {
        val screen = _state.value?.takeIf { it.turned == Turned.FORGOT } ?: return
        shownAt = System.currentTimeMillis()
        _state.value = faceUp(screen.session)
    }

    /** Hard is not taken at its word: the card turns over and the learner checks the answer. */
    fun onHard() {
        val screen = _state.value?.takeIf { it.turned == null && it.card != null } ?: return
        _state.value = screen.copy(turned = Turned.CHECK)
    }

    /**
     * The answer to the check after Hard. Right is rated Good - hard to get to, but got; wrong
     * is rated Hard - something came back, not the answer. Neither sends the side round again.
     * The side's time on screen runs to here.
     */
    fun onCheck(right: Boolean) {
        if (_state.value?.turned != Turned.CHECK) return
        rate(if (right) Rating.Good else Rating.Hard)?.let { _state.value = faceUp(it) }
    }

    /** Rates the side the session is on and writes the answer; returns the session after it. */
    private fun rate(rating: Rating): MemorizationSession.State? {
        val now = System.currentTimeMillis()
        val outcome = session?.rate(rating, now) ?: return null
        val shownMs = now - shownAt
        shownAt = now
        val id = sessionId
        viewModelScope.launch {
            outcome.toPersist?.let { side -> sideRepository.updateSide(side) }
            reviewLog.logAnswer(id, outcome.answer, shownMs, now)
            if (outcome.state.isFinished) reviewLog.finishSession(id, SessionEnding.DRAINED, outcome.state, now)
        }
        return outcome.state
    }

    /**
     * Enough for today: the session ends where it is. The stack remembers how far the learner
     * got, so next time the offer comes a little before that point; see Stamina.
     */
    fun onStop() {
        val s = session ?: return
        if (!s.state().stopOffered) return
        val now = System.currentTimeMillis()
        val answered = s.answered
        val id = sessionId
        // A Hard still being checked is not an answer yet: it is left waiting with the rest. A
        // Forgot whose answer is up was rated already.
        val stopped = s.stop()
        viewModelScope.launch {
            reviewLog.finishSession(id, SessionEnding.ENOUGH, stopped, now)
            if (folderId != null) folderRepository.recordStoppedAt(folderId, answered)
            else stackRepository.recordStoppedAt(stackId, answered)
        }
        _state.value = faceUp(stopped)
    }

    /**
     * Back ends the session where it is and shows its summary; true if it did. Before the first
     * answer there is nothing to sum up, so Back just leaves, and so it does once the summary
     * is up. A Hard still being checked is left waiting, as with "Enough for today".
     */
    fun onLeave(): Boolean {
        val s = session ?: return false
        if (s.state().isFinished || s.answered == 0) return false
        val now = System.currentTimeMillis()
        val id = sessionId
        val left = s.stop()
        viewModelScope.launch { reviewLog.finishSession(id, SessionEnding.LEFT, left, now) }
        _state.value = faceUp(left)
        return true
    }

    /**
     * Leaving the screen ends the session too: it is closed in the log with whatever was left
     * in the queue. The ViewModel's own scope is already cancelled here, so the write goes to
     * a scope that outlives the screen.
     */
    override fun onCleared() {
        val s = session ?: return
        val state = s.state()
        if (state.isFinished) return
        val id = sessionId
        val now = System.currentTimeMillis()
        appScope.launch { reviewLog.finishSession(id, SessionEnding.LEFT, state, now) }
    }

    companion object {
        // Matches MemorizationDestination.id
        private const val STACK_ID_ARG = "id"
        // Matches MemorizationDestination.ahead
        private const val AHEAD_ARG = "ahead"
        // Matches MemorizationDestination.folderId
        private const val FOLDER_ID_ARG = "folderId"
        private const val NO_STACK_ID_PASSED = -1L
    }
}
