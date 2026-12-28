package dev.focusforge.app.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyRepository @Inject constructor(
    private val dao: StudyDao,
    private val clock: PhoneClock,
) {
    val tracks: Flow<List<TrackWithTopics>> = dao.observeTracks()

    suspend fun addTrack(name: String) =
        dao.save(TrackRow(UUID.randomUUID().toString(), name.trim(), clock.read().wallMs))

    suspend fun addPlannedTracks() = PLANNED_TRACKS.forEach { addTrack(it) }

    suspend fun rename(track: TrackRow, name: String) = dao.save(track.copy(name = name.trim()))

    suspend fun save(topic: TopicRow) = dao.save(topic.copy(name = topic.name.trim()))

    /** Past sessions keep the topic's name, so the history stays readable. */
    suspend fun deleteTrack(id: String) = dao.deleteTrack(id)

    suspend fun deleteTopic(id: String) = dao.deleteTopic(id)

    companion object {
        val PLANNED_TRACKS = listOf("Python and DSA", "LLM fundamentals", "RAG implementation")

        fun newTopic(trackId: String) = TopicRow(UUID.randomUUID().toString(), trackId, name = "")
    }
}
