package dev.focusforge.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.app.data.isUnsplit
import dev.focusforge.app.data.split
import dev.focusforge.app.data.timeLog
import dev.focusforge.app.report.ReportPdf
import dev.focusforge.app.ui.FocusTime
import dev.focusforge.core.ClockReading
import dev.focusforge.core.Periods
import dev.focusforge.core.SessionTimer
import dev.focusforge.core.StudyGoal
import dev.focusforge.core.StudyMode
import dev.focusforge.core.TimeKind
import dev.focusforge.core.TimeLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOUR = 3_600_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimeSplitTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private val now = ClockReading(wallMs = 1_800_000_000_000, elapsedMs = 0, bootCount = 1)
    private val study = StudyRepository(database.study(), database.time(), StudySettings(context), { now })

    @After fun tearDown() = database.close()

    private suspend fun history() = database.sessions().observeHistory().first()

    private suspend fun session(status: SessionStatus = SessionStatus.COMPLETED) = SessionRow(
        id = "s", topic = "RAG", mode = StudyMode.STRICT, status = status, startedAtMs = now.wallMs - HOUR,
        endedAtMs = if (status == SessionStatus.ACTIVE) null else now.wallMs,
        timer = SessionTimer.start(HOUR, now), blockedPackages = setOf("game"),
    ).also { database.sessions().insert(it) }

    @Test fun `time counts once it is split, and the split can be corrected later`() = runBlocking {
        val session = session()
        val today = study.today()
        assertTrue(history().single().isUnsplit)
        assertEquals(0L, history().timeLog().productive(today..today))
        assertEquals(HOUR, history().timeLog().unsplit(today..today))

        study.splitSession(session, mapOf(TimeKind.STUDY to 40, TimeKind.WASTED to 20))
        assertFalse(history().single().isUnsplit)
        assertEquals(40 * 60_000L, history().timeLog().productive(today..today))

        study.splitSession(session, mapOf(TimeKind.PROJECT to 50))
        val log = history().timeLog()
        assertEquals(mapOf(TimeKind.PROJECT to 50), history().single().split.minutes)
        assertEquals(50 * 60_000L, log.productive(today..today))
        assertEquals("the rest does not count", 10 * 60_000L, log.unsplit(today..today))
        assertEquals("the session itself stays as it was", session, history().single().session)
    }

    @Test fun `a split cannot exceed the session or touch a running one`() = runBlocking {
        val session = session()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { study.splitSession(session, mapOf(TimeKind.STUDY to 50, TimeKind.QUIET to 11)) }
        }
        assertTrue(history().single().parts.isEmpty())
    }

    @Test fun `a running strict session cannot be split`() = runBlocking {
        val session = session(SessionStatus.ACTIVE)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { study.splitSession(session, mapOf(TimeKind.WASTED to 1)) }
        }
        assertEquals(session, database.sessions().active())
    }

    @Test fun `applications are counted for each day and never below zero`() = runBlocking {
        repeat(3) { study.addApplication() }
        study.removeApplication()
        assertEquals(mapOf(study.today() to 2), study.applications.first())
        repeat(5) { study.removeApplication() }
        assertEquals(mapOf(study.today() to 0), study.applications.first())
    }

    @Test fun `quiet, wasted and office time do not keep the streak`() = runBlocking {
        val session = session()
        val today = study.today()
        suspend fun streak() = StudyGoal.streak(history().timeLog().productiveByDay, HOUR, today)
        study.splitSession(session, mapOf(TimeKind.QUIET to 20, TimeKind.OFFICE to 20, TimeKind.WASTED to 20))
        assertEquals(0, streak())
        study.splitSession(session, mapOf(TimeKind.INTERVIEW to 30, TimeKind.APPLICATIONS to 30))
        assertEquals(1, streak())
    }

    /** The simulated Android has no PDF writer, so this covers what is drawn, not the file. */
    @Test fun `a report draws for a week and a month, also without any time`() {
        val today = study.today()
        val full = TimeLog(mapOf(today to mapOf(TimeKind.STUDY to HOUR)), emptyMap())
        val page = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
        listOf(full, TimeLog(emptyMap(), emptyMap())).forEach { log ->
            val report = ReportPdf(context, FocusTime(log, HOUR, 1, emptyList(), emptyMap(), mapOf(today to 2)), today)
            listOf(Periods.week(today), Periods.month(today)).forEach { days -> report.draw(Canvas(page), days) }
        }
    }
}
