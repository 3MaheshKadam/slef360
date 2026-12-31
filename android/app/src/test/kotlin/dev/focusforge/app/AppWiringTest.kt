package dev.focusforge.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.block.BlockActivity
import dev.focusforge.app.block.FocusAccessibilityService
import dev.focusforge.app.block.PaymentPause
import dev.focusforge.app.block.SettleReceiver
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.app.sync.SyncSchedule
import dev.focusforge.core.BlockReason
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.Pomodoro
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.time.LocalTime

/** The app as it is installed: real injection, manifest, service, receiver and alarm. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppWiringTest {
    private val app = ApplicationProvider.getApplicationContext<FocusForgeApp>()

    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(250) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    private fun AccessibilityService.open(packageName: String) = onAccessibilityEvent(
        AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).also { it.packageName = packageName },
    )

    @Test fun `opening a blocked app shows the blocking screen until the alarm ends the session`() {
        val service = Robolectric.buildService(FocusAccessibilityService::class.java).create().get()
        val sessions = service.sessions
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected")
            .apply { isAccessible = true }.invoke(service)
        assertTrue(FocusAccessibilityService.running.value)

        // Not runBlocking: the service settles on this same main thread, which has to stay free.
        service.appScope.launch { sessions.start("RAG", StudyMode.STRICT, 900_000, setOf("com.instagram.android")) }
        waitFor("the session") { sessions.active.value != null }

        service.open("com.example.reader")
        assertNull(shadowOf(app).nextStartedActivity)
        service.open("com.instagram.android")
        val shown = shadowOf(app).nextStartedActivity
        assertEquals(BlockActivity::class.java.name, shown.component?.className)
        assertTrue(shown.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)

        val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager)
        assertEquals(1, alarms.scheduledAlarms.size)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(15))
        app.sendBroadcast(Intent(app, SettleReceiver::class.java))
        waitFor("the session to end") { sessions.active.value == null }
        service.open("com.instagram.android")
        assertNull(shadowOf(app).nextStartedActivity)

        val history = runBlocking { sessions.history.first() }
        assertEquals(1, history.size)
        assertEquals(SessionStatus.COMPLETED, history.single().session.status)
        assertEquals(1, history.single().attempts)

        service.appScope.launch {
            // Starts a minute ago, so it runs now and is due again tomorrow.
            val minute = LocalTime.now().toSecondOfDay() / 60
            val start = (minute + 24 * 60 - 1) % (24 * 60)
            service.routines.save(
                RoutineRow("r", "Night", RoutineRow.EVERY_DAY, start, (start + 60) % (24 * 60), StudyMode.NORMAL),
            )
        }
        waitFor("the routine") { sessions.active.value?.routineId == "r" }
        waitFor("both alarms") { alarms.scheduledAlarms.size == 2 }
        val notifications = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        waitFor("the notification") { notifications.allNotifications.any { it.extras.getString("android.title") == "Night" } }
        service.appScope.launch { sessions.endEarly() }
        waitFor("the routine to end") { sessions.active.value == null }

        service.appScope.launch {
            service.modes.setRule("com.instagram.android", DisciplineRule.Block)
            sessions.start("RAG", StudyMode.DISCIPLINE, 900_000, emptySet())
        }
        waitFor("Discipline Mode") { sessions.active.value?.mode == StudyMode.DISCIPLINE }
        service.open("com.instagram.android")
        val blocked = shadowOf(app).nextStartedActivity
        assertEquals(BlockReason.DISCIPLINE.name, blocked.getStringExtra(BlockActivity.EXTRA_REASON))
    }

    @Test fun `the night alarm syncs a connected phone and sets the next one`() {
        val config = androidx.work.Configuration.Builder().build()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(app, config)
        val work = androidx.work.WorkManager.getInstance(app)
        fun nights() = work.getWorkInfosForUniqueWork("night_sync").get().size
        val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager)
        val store = dev.focusforge.app.sync.CloudStore(app)
        val ring = Intent(app, SettleReceiver::class.java).setAction(SyncSchedule.ACTION_NIGHT)

        app.sendBroadcast(ring)
        repeat(20) { ShadowLooper.idleMainLooper(); Thread.sleep(20) }
        assertEquals("not connected", 0, alarms.scheduledAlarms.size)
        assertEquals(0, nights())

        runBlocking { store.update { it.copy(address = "https://localhost", token = "t") } }
        app.sendBroadcast(ring)
        waitFor("the sync") { nights() == 1 }
        assertEquals(1, alarms.scheduledAlarms.size)
        runBlocking { store.update { dev.focusforge.app.sync.CloudState() } }
    }

    @Test fun `each pomodoro round and break sets the next alarm and shows one notification`() {
        val service = Robolectric.buildService(FocusAccessibilityService::class.java).create().get()
        val sessions = service.sessions
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected")
            .apply { isAccessible = true }.invoke(service)
        val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager)
        val notifications = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        fun titles() = notifications.allNotifications.map { it.extras.getString("android.title") }

        service.appScope.launch {
            sessions.startPomodoro(
                "RAG", StudyMode.STRICT, Pomodoro(25 * 60_000L, 5 * 60_000L), 2, setOf("com.instagram.android"),
            )
        }
        waitFor("round 1") { sessions.active.value != null && titles() == listOf("RAG") }
        assertEquals(1, alarms.scheduledAlarms.size)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(25))
        app.sendBroadcast(Intent(app, SettleReceiver::class.java))
        waitFor("the break") { titles() == listOf("Break") }
        assertEquals(1, alarms.scheduledAlarms.size)
        service.open("com.instagram.android")
        assertNull(shadowOf(app).nextStartedActivity)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
        app.sendBroadcast(Intent(app, SettleReceiver::class.java))
        waitFor("round 2") { titles() == listOf("RAG") }
        service.open("com.instagram.android")
        assertEquals(BlockActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(25))
        app.sendBroadcast(Intent(app, SettleReceiver::class.java))
        waitFor("the end") { titles() == listOf("Session complete") }
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test fun `a payment pause switches the blocker off, reminds, and shows in the history`() {
        val service = Robolectric.buildService(FocusAccessibilityService::class.java).create().get()
        val sessions = service.sessions
        fun connect() = AccessibilityService::class.java.getDeclaredMethod("onServiceConnected")
            .apply { isAccessible = true }.invoke(service)
        connect()
        val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager)
        val notifications = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        fun off() = notifications.allNotifications.find { it.extras.getString("android.title") == "Blocker is off" }

        service.appScope.launch { sessions.start("RAG", StudyMode.STRICT, 900_000, setOf("com.instagram.android")) }
        waitFor("the session") { sessions.active.value != null && alarms.scheduledAlarms.size == 1 }
        service.appScope.launch { service.pause.start() }
        waitFor("the notification") { off() != null && alarms.scheduledAlarms.size == 2 }
        assertFalse(FocusAccessibilityService.running.value)
        assertEquals("the session goes on", StudyMode.STRICT, sessions.active.value?.mode)
        assertEquals("paused", off()!!.channelId)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
        app.sendBroadcast(Intent(app, SettleReceiver::class.java).setAction(PaymentPause.ACTION_REMIND))
        waitFor("the reminder") { off()?.channelId == "pause_reminder" }

        connect()
        waitFor("the pause to end") { off() == null }
        assertTrue(FocusAccessibilityService.running.value)
        assertEquals("only the end of the session", 1, alarms.scheduledAlarms.size)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        app.sendBroadcast(Intent(app, SettleReceiver::class.java))
        waitFor("the session to end") { sessions.active.value == null }
        assertEquals(SessionStatus.COMPLETED, runBlocking { sessions.history.first() }.single().session.status)
    }
}
