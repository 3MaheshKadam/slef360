package dev.focusforge.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.focusforge.app.data.InterviewDao
import dev.focusforge.app.data.InterviewRow
import dev.focusforge.app.data.PhoneClock
import dev.focusforge.app.data.QuestionRow
import dev.focusforge.core.AskableQuestion
import dev.focusforge.core.InterviewPicker
import dev.focusforge.core.RevisionPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RunningInterview(
    val questions: List<QuestionRow>,
    val startedAtMs: Long,
    val startedElapsedMs: Long,
    val ratings: List<Int> = emptyList(),
) {
    /** Null once every question has been rated. */
    val current: QuestionRow? get() = questions.getOrNull(ratings.size)
    val confident: Int get() = ratings.count { !RevisionPlan.isWeak(it) }
}

@HiltViewModel
class InterviewViewModel @Inject constructor(
    private val dao: InterviewDao,
    private val clock: PhoneClock,
) : ViewModel() {
    val questions: StateFlow<List<QuestionRow>> = dao.observeQuestions().whileVisible(emptyList())
    val interviews: StateFlow<List<InterviewRow>> = dao.observeInterviews().whileVisible(emptyList())

    /** Kept here so that turning the phone does not restart the interview. */
    val running = MutableStateFlow<RunningInterview?>(null)

    fun save(question: QuestionRow) {
        viewModelScope.launch { dao.save(question) }
    }

    fun delete(question: QuestionRow) {
        viewModelScope.launch { dao.deleteQuestion(question.id) }
    }

    fun start(from: List<QuestionRow>, count: Int) {
        val byId = from.associateBy { it.id }
        val picked = InterviewPicker.pick(from.map { AskableQuestion(it.id, it.isWeak, it.lastAskedAtMs) }, count)
        if (picked.isEmpty()) return
        val now = clock.read()
        running.value = RunningInterview(picked.map(byId::getValue), now.wallMs, now.elapsedMs)
    }

    /** Ratings are saved one by one, so stopping halfway keeps what was answered. */
    fun rate(confidence: Int) {
        val before = running.value ?: return
        val question = before.current ?: return
        val now = clock.read()
        val after = before.copy(ratings = before.ratings + confidence)
        running.value = after
        viewModelScope.launch {
            dao.rate(question.id, RevisionPlan.isWeak(confidence), now.wallMs)
            if (after.current == null) {
                dao.insert(
                    InterviewRow(
                        startedAtMs = after.startedAtMs,
                        durationMs = now.elapsedMs - after.startedElapsedMs,
                        asked = after.questions.size,
                        confident = after.confident,
                    ),
                )
            }
        }
    }

    fun close() {
        running.value = null
    }

    private fun <T> Flow<T>.whileVisible(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
