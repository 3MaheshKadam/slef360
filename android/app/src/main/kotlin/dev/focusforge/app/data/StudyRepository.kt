package dev.focusforge.app.data

import dev.focusforge.core.RevisionPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyRepository @Inject constructor(
    private val dao: StudyDao,
    private val settings: StudySettings,
    private val clock: PhoneClock,
) {
    val tracks: Flow<List<TrackWithTopics>> = dao.observeTracks()

    /** Soonest first. */
    val revisions: Flow<List<UpcomingRevision>> = dao.observeRevisions()

    fun today(): Long = dayOf(clock.read().wallMs)

    suspend fun addTrack(name: String) =
        dao.save(TrackRow(UUID.randomUUID().toString(), name.trim(), clock.read().wallMs))

    suspend fun addPlannedTracks() = PLANNED_TRACKS.forEach { addTrack(it) }

    suspend fun rename(track: TrackRow, name: String) = dao.save(track.copy(name = name.trim()))

    suspend fun save(topic: TopicRow) = dao.save(topic.copy(name = topic.name.trim()))

    /** Past sessions keep the topic's name, so the history stays readable. */
    suspend fun deleteTrack(id: String) = dao.deleteTrack(id)

    suspend fun deleteTopic(id: String) = dao.deleteTopic(id)

    /** [recalled] is null when the topic has no recall question. */
    suspend fun reviewSession(session: SessionRow, theoryMinutes: Int, confidence: Int, recalled: Boolean?) {
        val total = (session.durationMs / 60_000).toInt()
        val theory = theoryMinutes.coerceIn(0, total)
        dao.reviewSession(
            SessionReviewRow(session.id, theory, total - theory, confidence),
            session.topicId,
            isWeak = recalled?.not(),
            start = plan().start(today()),
        )
    }

    suspend fun revise(topicId: String, confidence: Int) {
        val current = dao.revision(topicId) ?: return
        dao.reviseTopic(
            RevisionLogRow(topicId = topicId, atMs = clock.read().wallMs, confidence = confidence),
            plan().afterReview(current.state, confidence, today()),
        )
    }

    private suspend fun plan() = RevisionPlan(settings.current.first().revisionDays)

    companion object {
        val PLANNED_TRACKS = listOf("Python and DSA", "LLM fundamentals", "RAG implementation")

        fun dayOf(wallMs: Long): Long =
            Instant.ofEpochMilli(wallMs).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

        fun newTopic(trackId: String) = TopicRow(UUID.randomUUID().toString(), trackId, name = "")
    }
}
