package dev.focusforge.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.data.AppKinds
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.ModeStore
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionSignals
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.app.data.UsageDayRow
import dev.focusforge.app.data.UsageDiary
import dev.focusforge.app.data.UsageReader
import dev.focusforge.app.sync.Cloud
import dev.focusforge.app.sync.CloudAnswer
import dev.focusforge.app.sync.CloudStore
import dev.focusforge.app.sync.CloudSync
import dev.focusforge.app.sync.PhoneRecords
import dev.focusforge.app.sync.SyncProblem
import dev.focusforge.app.sync.SyncSchedule
import dev.focusforge.core.ClockReading
import dev.focusforge.core.StudyMode
import dev.focusforge.core.TimeKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId

private const val MINUTE = 60_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class SyncTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private val noon = LocalDateTime.parse("2026-12-28T12:00").atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private var now = ClockReading(noon, elapsedMs = 1_000_000, bootCount = 1)
    private val scope = CoroutineScope(Job())
    private val apps = InstalledApps(context)
    private val sessions = SessionRepository(database.sessions(), { now }, Silent, scope)
    private val routines = RoutineRunner(database.routines(), sessions, { setOf("instagram") }, { now }, {})
    private val settings = StudySettings(context)
    private val study = StudyRepository(database.study(), database.time(), settings, { now })
    private val usage = UsageReader(context, apps)
    private val store = CloudStore(context)
    private val web = PretendWeb()
    private val sync = CloudSync(
        store, database.synced(),
        PhoneRecords(
            sessions, study, settings, routines, UsageDiary(database.usage(), usage, { now }), usage,
            AppKinds(context, apps, ModeStore(context, scope)),
        ),
        web, { now },
    )

    private fun pass(minutes: Long) {
        now = now.copy(wallMs = now.wallMs + minutes * MINUTE, elapsedMs = now.elapsedMs + minutes * MINUTE)
    }

    private suspend fun connect() {
        val page = sync.startConnecting("https://Study.vercel.app/plan", "S24")!!
        assertTrue(page, page.startsWith("https://study.vercel.app/connect?challenge="))
        assertTrue(sync.finishConnecting("code"))
    }

    private suspend fun finishSession() {
        assertTrue(sessions.start("RAG", StudyMode.STRICT, 15 * MINUTE, setOf("instagram")))
        pass(15)
        sessions.settle()
    }

    @After fun tearDown() {
        scope.cancel()
        database.close()
    }

    @Test fun `sends nothing before the user connects, and everything once after`() = runBlocking {
        finishSession()
        assertTrue(sync.sync())
        assertFalse("nobody asked to connect", sync.finishConnecting("code"))
        assertEquals(0, web.calls.size)

        connect()
        assertTrue(sync.sync())
        assertEquals(1, web.last.getJSONArray("sessions").length())
        assertEquals(900, web.last.getJSONArray("sessions").getJSONObject(0).getInt("focusSeconds"))
        assertEquals(240, web.last.getJSONObject("settings").getInt("dailyMinutes"))
        assertEquals(now.wallMs, store.read().lastSyncMs)

        assertTrue(sync.sync())
        assertFalse("nothing changed, so nothing is sent again", web.last.has("sessions") || web.last.has("settings"))
    }

    @Test fun `sends again what may not have arrived, under the same id`() = runBlocking {
        connect()
        finishSession()
        web.isReachable = false
        assertFalse(sync.sync())
        assertEquals(SyncProblem.UNREACHABLE, store.read().problem)
        val first = web.last.getJSONArray("sessions").getJSONObject(0).getString("id")
        web.isReachable = true
        assertTrue(sync.sync())
        assertEquals(first, web.last.getJSONArray("sessions").getJSONObject(0).getString("id"))
        assertNull(store.read().problem)
    }

    @Test fun `sends where the time went and the applications`() = runBlocking {
        connect()
        finishSession()
        sync.sync()
        fun time() = web.last.getJSONArray("sessions").getJSONObject(0).getJSONObject("time")
        assertEquals("not split yet", 0, time().length())

        val session = sessions.history.first().single().session
        study.splitSession(session, mapOf(TimeKind.PROJECT to 10, TimeKind.WASTED to 5))
        study.addApplication()
        study.addApplication()
        sync.sync()
        assertEquals(600, time().getInt("PROJECT"))
        assertEquals(300, time().getInt("WASTED"))
        val sent = web.last.getJSONArray("applications").getJSONObject(0)
        assertEquals(study.today() to 2, sent.getLong("day") to sent.getInt("sent"))
    }

    @Test fun `the night sync comes at the next minute past midnight`() {
        val zone = ZoneId.of("Asia/Kolkata")
        fun next(now: String) = java.time.Instant.ofEpochMilli(
            SyncSchedule.nextNight(LocalDateTime.parse(now).atZone(zone).toInstant().toEpochMilli(), zone),
        ).atZone(zone).toLocalDateTime().toString()
        assertEquals("2027-01-01T00:01", next("2026-12-31T23:59"))
        assertEquals("2027-01-01T00:01", next("2027-01-01T00:00"))
        assertEquals("2027-01-02T00:01", next("2027-01-01T00:01"))
    }

    @Test fun `sends totals for a day, never the names of apps`() = runBlocking {
        val day = study.today() - 1
        database.usage().insert(
            listOf(UsageDayRow(day, "com.instagram.android", 20 * MINUTE), UsageDayRow(day, "com.whatsapp", 5 * MINUTE)),
        )
        connect()
        sync.sync()
        val sent = web.last.getJSONArray("days").getJSONObject(0)
        assertEquals(20, sent.getInt("distractingMinutes"))
        assertEquals(5, sent.getInt("otherMinutes"))
        assertFalse(web.last.toString().contains("whatsapp") || web.last.toString().contains("instagram"))
    }

    @Test fun `applies a web edit once and keeps its own value when both changed`() = runBlocking {
        study.addTrack("GenAI")
        val topic = StudyRepository.newTopic(study.tracks.first().single().track.id).copy(name = "RAG", notes = "old")
        study.save(topic)
        connect()
        sync.sync()

        study.save(topic.copy(notes = "phone"))
        web.edits += edit("e1", "topic", topic.id, "name", "RAG", "RAG 2")
        web.edits += edit("e2", "topic", topic.id, "notes", "old", "web")
        web.edits += edit("e3", "settings", "", "dailyMinutes", 240, 300)
        web.edits += edit("e4", "session", topic.id, "endedAt", 1, 0)
        assertTrue(sync.sync())

        val saved = study.tracks.first().single().topics.single()
        assertEquals("RAG 2", saved.name)
        assertEquals("phone", saved.notes)
        assertEquals(300, settings.current.first().dailyMinutes)
        assertEquals(mapOf("e1" to true, "e2" to false, "e3" to true, "e4" to false), web.results)
        assertEquals("the answer carries the new record", "RAG 2",
            web.last.getJSONArray("topics").getJSONObject(0).getString("name"))
        settings.save(settings.current.first().copy(dailyMinutes = 240))
    }

    @Test fun `no web edit can shorten a running strict session`() = runBlocking {
        val routine = RoutineRow("r", "Noon", RoutineRow.EVERY_DAY, 12 * 60, 14 * 60, StudyMode.STRICT)
        routines.save(routine)
        val before = database.sessions().active()!!
        connect()
        web.edits += edit("e1", "routine", "r", "isOn", true, false)
        web.edits += edit("e2", "routine", "r", "endMinute", 14 * 60, 12 * 60 + 1)
        web.edits += edit("e3", "session", before.id, "status", "ACTIVE", "ENDED_EARLY")
        assertTrue(sync.sync())
        assertEquals(mapOf("e1" to true, "e2" to false, "e3" to false), web.results)
        assertFalse(routines.routines.first().single().isOn)
        assertEquals(before, database.sessions().active())
        assertFalse("a running session is not sent", web.calls.any { it.has("sessions") })
    }

    @Test fun `reports deleted records, and stops when the web disconnects it`() = runBlocking {
        study.addTrack("GenAI")
        val id = study.tracks.first().single().track.id
        connect()
        sync.sync()
        study.deleteTrack(id)
        sync.sync()
        assertEquals(id, web.last.getJSONObject("deleted").getJSONArray("tracks").getString(0))
        sync.sync()
        assertFalse(web.last.getJSONObject("deleted").has("tracks"))

        web.status = 401
        assertTrue("no use in trying again", sync.sync())
        assertNull(store.read().token)
        assertEquals(SyncProblem.DISCONNECTED, store.read().problem)
    }

    @Test fun `sends a long history in parts`() = runBlocking {
        repeat(450) { finishSession() }
        connect()
        assertTrue(sync.sync())
        assertEquals(listOf(200, 200, 50), web.calls.mapNotNull { it.optJSONArray("sessions")?.length() })
    }

    @Test fun `accepts addresses as people type them`() {
        assertEquals("https://a.vercel.app", CloudSync.addressOf(" http://A.vercel.app/plan "))
        assertNull(CloudSync.addressOf("focus"))
        assertNull(CloudSync.addressOf("a b.com"))
    }

    private fun edit(id: String, target: String, targetId: String, field: String, before: Any, after: Any) =
        JSONObject().put("id", id).put("target", target).put("targetId", targetId).put("field", field)
            .put("before", before).put("after", after)

    private class PretendWeb : Cloud {
        val calls = mutableListOf<JSONObject>()
        val edits = mutableListOf<JSONObject>()
        val results = mutableMapOf<String, Boolean>()
        var isReachable = true
        var status = 200
        val last get() = calls.last()

        override suspend fun send(method: String, url: String, token: String?, body: JSONObject?): CloudAnswer {
            if (url.endsWith("/phone")) return CloudAnswer(200, JSONObject().put("token", "t"))
            // A copy, because that is what would arrive.
            calls += JSONObject(body.toString())
            if (!isReachable) throw IOException("The answer got lost")
            val answers = body!!.getJSONArray("editResults")
            for (i in 0..<answers.length()) {
                val answer = answers.getJSONObject(i)
                results[answer.getString("id")] = answer.getBoolean("applied")
                edits.removeAll { it.getString("id") == answer.getString("id") }
            }
            return CloudAnswer(status, JSONObject().put("edits", JSONArray(edits)))
        }
    }

    private object Silent : SessionSignals {
        override fun running(session: SessionRow, remainingMs: Long) = Unit
        override fun startedByRoutine(session: SessionRow, remainingMs: Long) = Unit
        override fun completed(session: SessionRow) = Unit
        override fun cleared() = Unit
    }
}
