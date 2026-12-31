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
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.app.voice.Answer
import dev.focusforge.app.voice.CommandRunner
import dev.focusforge.core.ClockReading
import dev.focusforge.core.CommandParser
import dev.focusforge.core.StudyMode
import dev.focusforge.core.TimeKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

private const val MINUTE = 60_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class CommandRunnerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private val noon =
        LocalDateTime.parse("2026-12-28T12:00").atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private var now = ClockReading(noon, elapsedMs = 1_000_000, bootCount = 1)
    private var strictApps = setOf("instagram")
    private var blockerReady = true
    private val scope = CoroutineScope(Job())
    private val sessions = SessionRepository(database.sessions(), { now }, Silent, scope)
    private val routines = RoutineRunner(database.routines(), sessions, { strictApps }, { now }, {})
    private val study = StudyRepository(database.study(), database.time(), StudySettings(context), { now })
    private val runner = CommandRunner(sessions, routines, study, { now }, { strictApps }, { blockerReady })

    private suspend fun say(sentence: String): Answer = runner.run(CommandParser.parse(sentence)!!)
    private suspend fun active() = database.sessions().active()

    private fun pass(minutes: Long) {
        now = now.copy(wallMs = now.wallMs + minutes * MINUTE, elapsedMs = now.elapsedMs + minutes * MINUTE)
    }

    @After fun tearDown() {
        scope.cancel()
        database.close()
    }

    @Test fun `a normal session starts at once and can be ended`() = runBlocking {
        assertEquals("Normal, 25 minutes, RAG. Started", say("start normal for 25 minutes topic RAG").text)
        assertEquals("RAG", active()?.topic)
        pass(10)
        assertEquals("15 minutes left", say("how much time is left").text)
        val unsplit = "Nothing productive yet today. 10 minutes not split yet"
        assertEquals(unsplit, say("how much did I study today").text)
        assertEquals("Session ended", say("stop").text)
        assertNull(active())
        assertEquals(unsplit, say("how much did I study today").text)
        val finished = database.sessions().observeHistory().first().single().session
        study.splitSession(finished, mapOf(TimeKind.PROJECT to 8, TimeKind.WASTED to 2))
        assertEquals("8 minutes productive today", say("how much did I study today").text)
    }

    @Test fun `strict waits for the caller and cannot be ended`() = runBlocking {
        val answer = say("start strict for 25 minutes topic RAG")
        assertEquals("Strict, 25 minutes, RAG", answer.text)
        assertNull("nothing starts before the time to cancel is over", active())
        assertEquals("Started", answer.start!!().text)
        assertEquals(strictApps, active()?.blockedPackages)
        pass(5)
        assertEquals("Strict runs to its end. 20 minutes left", say("stop").text)
        assertEquals(StudyMode.STRICT, active()?.mode)
        assertEquals("A session is already running. 20 minutes left", say("start stopwatch").text)
    }

    @Test fun `blocking needs the blocker and ticked apps`() = runBlocking {
        blockerReady = false
        assertNull(say("start discipline for 25 minutes").start)
        blockerReady = true
        strictApps = emptySet()
        assertNull(say("start strict for 25 minutes").start)
        assertNotNull(say("start discipline for 25 minutes").start)
        assertNull(say("start discipline for 9 hours").start)
        assertNull(say("start discipline for 0 minutes").start)
        assertNull(active())
    }

    @Test fun `pomodoro and stopwatch`() = runBlocking {
        assertEquals("Normal, 2 rounds of 50 minutes. Started", say("start pomodoro 50 minutes 2 rounds").text)
        pass(52)
        assertEquals("3 minutes left in break after round 1", say("time left").text)
        assertEquals("Nothing productive yet today. 50 minutes not split yet", say("how much did I study today").text)
        say("stop")
        assertEquals("Stopwatch started, DSA", say("start stopwatch for DSA").text)
        pass(61)
        assertEquals("The stopwatch is at 1 hour 1 minute", say("how long").text)
        assertEquals("Stopwatch stopped", say("stop the stopwatch").text)
    }

    @Test fun `uses the user's own topic`() = runBlocking {
        study.addTrack("GenAI")
        val track = study.tracks.first().single().track.id
        val topic = StudyRepository.newTopic(track).copy(name = "Hybrid retrieval")
        study.save(topic)
        say("start 25 minutes topic hybrid retrieval")
        assertEquals(topic.id, active()?.topicId)
    }

    @Test fun `switches routines by part of their name`() = runBlocking {
        suspend fun add(name: String, from: Int, mode: StudyMode) =
            routines.save(RoutineRow(name, name, RoutineRow.EVERY_DAY, from * 60, from * 60 + 120, mode, isOn = false))
        assertEquals("You have no routines yet", say("turn on my morning routine").text)
        add("Morning DSA", 6, StudyMode.STRICT)
        add("Evening DSA", 20, StudyMode.STRICT)
        add("Lunch reading", 11, StudyMode.STRICT)
        suspend fun on() = routines.routines.first().filter { it.isOn }.map { it.name }

        say("turn on my morning routine")
        assertEquals(listOf("Morning DSA"), on())
        assertEquals("Which one? Morning DSA, Evening DSA", say("turn on the DSA routine").text)
        assertEquals("Morning DSA is off", say("turn off the morning routine").text)
        assertEquals("No routine is on", say("next routine").text)

        val lunch = say("turn on lunch reading")
        assertNull("it would start and lock at once", active())
        lunch.start!!()
        assertEquals(StudyMode.STRICT, active()?.mode)
    }

    private object Silent : SessionSignals {
        override fun running(session: SessionRow, remainingMs: Long) = Unit
        override fun startedByRoutine(session: SessionRow, remainingMs: Long) = Unit
        override fun completed(session: SessionRow) = Unit
        override fun cleared() = Unit
    }
}
