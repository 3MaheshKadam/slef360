package dev.focusforge.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.core.ClockReading
import dev.focusforge.core.SessionTimer
import dev.focusforge.core.StudyMode
import dev.focusforge.app.data.QuestionRow
import dev.focusforge.app.ui.InterviewViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val DAY = 24 * 60 * 60_000L
private const val HOUR = 60 * 60_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class StudyRecordsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private var now = ClockReading(wallMs = 1_800_000_000_000, elapsedMs = 0, bootCount = 1)
    private val study = StudyRepository(database.study(), database.time(), StudySettings(context), { now })

    @After fun tearDown() = database.close()

    private suspend fun topicId(): String {
        study.addTrack("RAG")
        val topic = StudyRepository.newTopic(study.tracks.first().single().track.id)
        study.save(topic.copy(name = "Hybrid retrieval", recallQuestion = "Why combine both?"))
        return topic.id
    }

    private suspend fun finishedSession(topicId: String?): SessionRow {
        val session = SessionRow(
            id = "s", topic = "Hybrid retrieval", mode = StudyMode.STRICT, status = SessionStatus.COMPLETED,
            startedAtMs = now.wallMs - HOUR, endedAtMs = now.wallMs, timer = SessionTimer.start(HOUR, now),
            blockedPackages = emptySet(), topicId = topicId,
        )
        database.sessions().insert(session)
        return session
    }

    private suspend fun history() = database.sessions().observeHistory().first()
    private suspend fun dueIn() = study.revisions.first().map { it.revision.state.dueDay - study.today() }
    private suspend fun topic() = study.tracks.first().single().topics.single()

    @Test fun `a reviewed session plans revisions that move on, and restart when confidence is low`() = runBlocking {
        val topicId = topicId()
        finishedSession(topicId)
        study.reviewSession(history().single(), confidence = 4, recalled = false)

        assertEquals(4, history().single().review!!.confidence)
        assertTrue(topic().isWeak)
        assertEquals(listOf(1L), dueIn())

        now = now.copy(wallMs = now.wallMs + DAY)
        study.revise(topicId, confidence = 4)
        assertFalse(topic().isWeak)
        assertEquals(listOf(2L), dueIn())

        now = now.copy(wallMs = now.wallMs + 2 * DAY)
        study.revise(topicId, confidence = 1)
        assertTrue(topic().isWeak)
        assertEquals(listOf(1L), dueIn())
    }

    @Test fun `editing a track or topic keeps its revisions, and deleting it keeps the history`() = runBlocking {
        val topicId = topicId()
        finishedSession(topicId)
        val session = history().single()
        study.reviewSession(session, 5, true)
        study.rename(study.tracks.first().single().track, "Advanced RAG")
        study.save(topic().copy(notes = "BM25 and vectors"))
        assertEquals(1, study.revisions.first().size)

        study.deleteTrack(study.tracks.first().single().track.id)
        assertEquals(0, study.revisions.first().size)
        study.reviewSession(session, 3, null)
        assertEquals("Hybrid retrieval", database.sessions().observeHistory().first().single().session.topic)
    }

    @Test fun `a mock interview marks weak questions and is saved once finished`() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        study.addTrack("RAG")
        val trackId = study.tracks.first().single().track.id
        val dao = database.interviews()
        dao.save(QuestionRow("q1", trackId, "What is RRF?"))
        dao.save(QuestionRow("q2", trackId, "Why rerank?"))
        val model = InterviewViewModel(dao) { now }
        model.start(dao.observeQuestions().first(), count = 5)
        val firstId = model.running.value!!.current!!.id
        model.rate(1)
        assertEquals(listOf(firstId), dao.observeQuestions().first { all -> all.any { it.isWeak } }.filter { it.isWeak }.map { it.id })
        assertTrue(dao.observeInterviews().first().isEmpty())
        model.rate(5)
        val saved = dao.observeInterviews().first { it.isNotEmpty() }.single()
        assertEquals(2 to 1, saved.asked to saved.confident)
        Dispatchers.resetMain()
    }
}
