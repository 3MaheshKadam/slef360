package dev.focusforge.app.data

import dev.focusforge.core.RevisionPlan
import dev.focusforge.core.TimeKind
import dev.focusforge.core.TimeSplit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyRepository @Inject constructor(
    private val dao: StudyDao,
    private val time: TimeDao,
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

    /** How many job applications were sent on each day. */
    val applications: Flow<Map<Long, Int>> =
        time.observeApplications().map { rows -> rows.associate { it.day to it.sent } }

    suspend fun addApplication() = time.addApplication(today())
    suspend fun removeApplication() = time.removeApplication(today())

    /** Says where the time of a finished session went. Its length, timer and blocking stay as they are. */
    suspend fun splitSession(session: SessionRow, minutes: Map<TimeKind, Int>) {
        require(session.status != SessionStatus.ACTIVE) { "A running session cannot be split" }
        val split = TimeSplit(session.fullMinutes, minutes)
        time.replace(session.id, split.minutes.filterValues { it > 0 }.map { (kind, spent) -> SplitRow(session.id, kind, spent) })
    }

    /** [recalled] is null when the topic has no recall question. */
    suspend fun reviewSession(finished: FinishedSession, confidence: Int, recalled: Boolean?) {
        val session = finished.session
        dao.reviewSession(
            SessionReviewRow(session.id, finished.review?.theoryMinutes ?: 0, finished.review?.practiceMinutes ?: 0, confidence),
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
