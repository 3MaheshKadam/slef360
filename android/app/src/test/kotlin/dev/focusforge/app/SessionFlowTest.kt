package dev.focusforge.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.block.AppGuard
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionSignals
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.core.ClockReading
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val INSTAGRAM = "com.instagram.android"
private const val MINUTE = 60_000L

/** The real database, repository and guard together, with a clock the test controls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class SessionFlowTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private var now = ClockReading(wallMs = 1_800_000_000_000, elapsedMs = 5_000_000, bootCount = 3)
    private val signals = RecordingSignals()
    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var sessions: SessionRepository
    private lateinit var guard: AppGuard

    /** Builds everything again on the same database, as a new process would. */
    private fun startProcess() {
        val scope = CoroutineScope(Job() + Dispatchers.Default).also(scopes::add)
        sessions = SessionRepository(database.sessions(), { now }, signals, scope)
        guard = AppGuard(sessions, InstalledApps(context), { now })
    }

    private fun pass(ms: Long) {
        now = now.copy(wallMs = now.wallMs + ms, elapsedMs = now.elapsedMs + ms)
    }

    private suspend fun startStrict() {
        assertTrue(sessions.start("RAG", StudyMode.STRICT, 15 * MINUTE, setOf(INSTAGRAM, context.packageName)))
        awaitActive(true)
    }

    private suspend fun awaitActive(running: Boolean) =
        withTimeout(5_000) { sessions.active.first { (it != null) == running } }

    @Before fun setUp() = startProcess()

    @After fun tearDown() {
        scopes.forEach { it.cancel() }
        database.close()
    }

    @Test fun `blocks during a session, returns access at the end and is in history once`() = runBlocking {
        assertNull(guard.onAppInFront(INSTAGRAM))
        startStrict()
        assertNotNull(guard.onAppInFront(INSTAGRAM))
        assertNull(guard.onAppInFront("com.example.reader"))
        assertNull(guard.onAppInFront(context.packageName))

        pass(15 * MINUTE)
        assertNull("access returns before anything has settled", guard.onAppInFront(INSTAGRAM))
        repeat(3) { sessions.settle() }

        val history = sessions.history.first()
        assertEquals(1, history.size)
        assertEquals(SessionStatus.COMPLETED, history.single().session.status)
        assertEquals(1, signals.completed)
        assertNull(database.sessions().active())
    }

    @Test fun `strict cannot be ended or replaced`() = runBlocking {
        startStrict()
        assertFalse(sessions.endEarly())
        assertFalse(sessions.start("Other", StudyMode.NORMAL, MINUTE, emptySet()))
        assertEquals("RAG", database.sessions().active()?.topic)
    }

    @Test fun `continues after a restart with the same end time`() = runBlocking {
        startStrict()
        pass(5 * MINUTE)
        now = now.copy(wallMs = now.wallMs + MINUTE, elapsedMs = 30_000, bootCount = 4)
        startProcess()
        sessions.settle()
        withTimeout(5_000) { sessions.active.first { it?.timer?.bootCount == 4 } }
        assertEquals(9 * MINUTE, signals.lastRemainingMs)
        assertNotNull(guard.onAppInFront(INSTAGRAM))
        pass(9 * MINUTE)
        assertNull(guard.onAppInFront(INSTAGRAM))
    }

    @Test fun `attempts are stored with the session`() = runBlocking {
        startStrict()
        val verdict = guard.onAppInFront(INSTAGRAM)!!
        assertTrue(verdict.isNewAttempt)
        sessions.recordAttempt(verdict.sessionId, INSTAGRAM)
        assertFalse(guard.onAppInFront(INSTAGRAM)!!.isNewAttempt)
        pass(15 * MINUTE)
        sessions.settle()
        assertEquals(1, sessions.history.first().single().attempts)
    }

    private class RecordingSignals : SessionSignals {
        var completed = 0
        var lastRemainingMs = 0L
        override fun running(session: SessionRow, remainingMs: Long) {
            lastRemainingMs = remainingMs
        }
        override fun completed(session: SessionRow) {
            completed++
        }
        override fun cleared() = Unit
    }
}
