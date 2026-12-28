package dev.focusforge.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.TopicRow
import dev.focusforge.app.data.TrackRow
import dev.focusforge.app.data.TrackWithTopics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StudyViewModel @Inject constructor(private val study: StudyRepository) : ViewModel() {
    /** Null while loading. */
    val tracks: StateFlow<List<TrackWithTopics>?> = study.tracks.whileVisible(null)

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
