package dev.focusforge.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionSignals
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.core.ClockReading
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

private const val MINUTE = 60_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class RoutineTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private var now = ClockReading(at("05:00"), elapsedMs = 1_000_000, bootCount = 1)
    private var alarmAt: Long? = null
    private val scope = CoroutineScope(Job())
    private val sessions = SessionRepository(database.sessions(), { now }, Silent, scope)
    private val runner =
        RoutineRunner(database.routines(), sessions, { setOf("instagram") }, { now }, { alarmAt = it })

    private fun at(time: String) =
        LocalDateTime.parse("2026-12-28T$time").atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private suspend fun goTo(time: String) {
        now = now.copy(wallMs = at(time), elapsedMs = now.elapsedMs + at(time) - now.wallMs)
        runner.sync()
    }

    private suspend fun add(name: String, from: Int, to: Int, mode: StudyMode) =
        runner.save(RoutineRow(name, name, RoutineRow.EVERY_DAY, from * 60, to * 60, mode))

    private suspend fun active() = database.sessions().active()
    private suspend fun history() = sessions.history.first().reversed().map { it.session.topic to it.session.status }

    @After fun tearDown() {
        scope.cancel()
        database.close()
    }

    @Test fun `starts and ends by itself, and sets the alarm for the next start`() = runBlocking {
        add("python", 6, 8, StudyMode.STRICT)
        assertNull(active())
        assertEquals(at("06:00"), alarmAt)

        goTo("06:00")
        val session = active()!!
        assertEquals(StudyMode.STRICT, session.mode)
        assertEquals(setOf("instagram"), session.blockedPackages)
        assertEquals(120 * MINUTE, sessions.remaining(session))
        assertEquals(at("06:00") + 24 * 60 * MINUTE, alarmAt)

        goTo("08:00")
        assertNull(active())
        assertEquals(listOf("python" to SessionStatus.COMPLETED), history())
    }

    @Test fun `picks up in the middle after the phone was off`() = runBlocking {
        add("python", 6, 8, StudyMode.STRICT)
        now = ClockReading(at("07:15"), elapsedMs = 20_000, bootCount = 2)
        runner.sync()
        assertEquals(45 * MINUTE, sessions.remaining(active()!!))
    }

    @Test fun `deleting a routine does not end its strict session`() = runBlocking {
        add("python", 6, 8, StudyMode.STRICT)
        goTo("06:30")
        runner.delete("python")
        assertEquals("python", active()?.topic)
        assertNull(alarmAt)
    }

    @Test fun `strict takes over from discipline, which then carries on`() = runBlocking {
        add("evening", 18, 22, StudyMode.DISCIPLINE)
        add("rag", 20, 21, StudyMode.STRICT)
        goTo("18:00")
        goTo("20:00")
        assertEquals("rag", active()?.topic)
        goTo("21:00")
        assertEquals("evening", active()?.topic)
        assertEquals(60 * MINUTE, sessions.remaining(active()!!))
        assertEquals(listOf("evening" to SessionStatus.REPLACED, "rag" to SessionStatus.COMPLETED), history())
    }

    @Test fun `one the user ended stays ended, and one that is over does not start again`() = runBlocking {
        add("evening", 18, 22, StudyMode.DISCIPLINE)
        goTo("18:00")
        assertTrue(sessions.endEarly())
        goTo("19:00")
        assertNull(active())

        add("late", 22, 23, StudyMode.STRICT)
        goTo("22:00")
        goTo("23:00")
        now = now.copy(wallMs = at("22:30"))
        runner.sync()
        assertNull(active())
    }

    @Test fun `ending a session while routines are being checked does not start it again`() = runBlocking {
        add("evening", 18, 22, StudyMode.DISCIPLINE)
        goTo("18:00")
        // The apps are read after the check for finished runs and before the start.
        val interrupted = RoutineRunner(
            database.routines(), sessions, { sessions.endEarly(); emptySet() }, { now }, { alarmAt = it },
        )
        interrupted.sync()
        assertNull(active())
    }

    @Test fun `a manual strict session runs to its end first`() = runBlocking {
        goTo("05:50")
        sessions.start("mine", StudyMode.STRICT, 30 * MINUTE, setOf("x"))
        add("python", 6, 8, StudyMode.STRICT)
        goTo("06:00")
        assertEquals("mine", active()?.topic)
        goTo("06:20")
        assertEquals("python", active()?.topic)
        assertEquals(100 * MINUTE, sessions.remaining(active()!!))
    }

    private object Silent : SessionSignals {
        override fun running(session: SessionRow, remainingMs: Long) = Unit
        override fun startedByRoutine(session: SessionRow, remainingMs: Long) = Unit
        override fun completed(session: SessionRow) = Unit
        override fun cleared() = Unit
    }
}
