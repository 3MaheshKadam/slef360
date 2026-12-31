package dev.focusforge.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.app.data.StudyTargets
import dev.focusforge.app.data.TopicRow
import dev.focusforge.app.data.TrackRow
import dev.focusforge.app.data.TrackWithTopics
import dev.focusforge.app.data.UpcomingRevision
import dev.focusforge.app.data.isUnsplit
import dev.focusforge.app.data.timeLog
import dev.focusforge.core.StudyGoal
import dev.focusforge.core.TimeKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TodayProgress(
    val productiveMs: Long,
    val streak: Int,
    val targets: StudyTargets,
    /** Sessions whose time does not count yet, newest first. */
    val toSplit: List<FinishedSession>,
    val due: List<TopicRow>,
)

@HiltViewModel
class StudyViewModel @Inject constructor(
    private val study: StudyRepository,
    private val settings: StudySettings,
    sessions: SessionRepository,
) : ViewModel() {
    /** Null while loading. */
    val tracks: StateFlow<List<TrackWithTopics>?> = study.tracks.whileVisible(null)

    val revisions: StateFlow<List<UpcomingRevision>> = study.revisions.whileVisible(emptyList())

    /** Changes at midnight are picked up when the app is opened again. */
    private val today = MutableStateFlow(study.today())

    /** Null while loading. */
    val progress: StateFlow<TodayProgress?> =
        combine(sessions.history, study.revisions, settings.current, today) { history, revisions, targets, today ->
            val productive = history.timeLog().productiveByDay
            TodayProgress(
                productiveMs = productive[today] ?: 0,
                streak = StudyGoal.streak(productive, targets.dailyMinutes * 60_000L, today),
                targets = targets,
                toSplit = history.filter { it.isUnsplit },
                due = revisions.filter { it.revision.state.dueDay <= today }.map { it.topic },
            )
        }.whileVisible(null)

    fun refresh() {
        today.value = study.today()
    }

    fun save(targets: StudyTargets) = run { settings.save(targets) }
    fun revise(topic: TopicRow, confidence: Int) = run { study.revise(topic.id, confidence) }

    fun split(finished: FinishedSession, minutes: Map<TimeKind, Int>, confidence: Int, recalled: Boolean?) = run {
        study.splitSession(finished.session, minutes)
        // Only a new answer plans revisions. Correcting the minutes must not start them again.
        if (confidence > 0 && (confidence != finished.review?.confidence || recalled != null)) {
            study.reviewSession(finished, confidence, recalled)
        }
    }

    fun addPlannedTracks() = run { study.addPlannedTracks() }
    fun addTrack(name: String) = run { study.addTrack(name) }
    fun rename(track: TrackRow, name: String) = run { study.rename(track, name) }
    fun delete(track: TrackRow) = run { study.deleteTrack(track.id) }
    fun save(topic: TopicRow) = run { study.save(topic) }
    fun delete(topic: TopicRow) = run { study.deleteTopic(topic.id) }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private fun <T> Flow<T>.whileVisible(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
