package dev.focusforge.app

import android.Manifest
import android.os.Bundle
import android.speech.SpeechRecognizer
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.block.FocusAccessibilityService
import dev.focusforge.app.voice.VoiceActivity
import dev.focusforge.app.voice.VoiceState
import dev.focusforge.app.voice.VoiceViewModel
import dev.focusforge.core.StudyMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.util.concurrent.TimeUnit

/** The voice screen as it is installed, with a pretend speech recognition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VoiceTest {
    private val app = ApplicationProvider.getApplicationContext<FocusForgeApp>()

    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(250) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    private fun hear(vararg guesses: String) =
        shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer()).triggerOnResults(
            Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(*guesses)) },
        )

    @Test fun `a spoken command starts a session, and leaving in time stops it`() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        val service = Robolectric.buildService(FocusAccessibilityService::class.java).create().get()
        android.accessibilityservice.AccessibilityService::class.java.getDeclaredMethod("onServiceConnected")
            .apply { isAccessible = true }.invoke(service)

        val left = Robolectric.buildActivity(VoiceActivity::class.java).setup()
        val model = ViewModelProvider(left.get())[VoiceViewModel::class.java]
        ShadowLooper.idleMainLooper()
        hear("good morning")
        assertTrue(model.state.value is VoiceState.Failed)
        hear("start this blend", "start discipline for 25 minutes")
        waitFor("the countdown") { model.state.value is VoiceState.StartingSoon }
        left.pause().stop()
        assertTrue(left.get().isFinishing)
        ShadowLooper.idleMainLooper(10, TimeUnit.SECONDS)
        assertNull(service.sessions.active.value)

        val stayed = Robolectric.buildActivity(VoiceActivity::class.java).setup()
        ShadowLooper.idleMainLooper()
        hear("start discipline for 25 minutes topic RAG")
        val second = ViewModelProvider(stayed.get())[VoiceViewModel::class.java]
        waitFor("the countdown") { second.state.value is VoiceState.StartingSoon }
        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS)
        waitFor("the session") { service.sessions.active.value != null }
        assertEquals("RAG", service.sessions.active.value?.topic)
        assertEquals(StudyMode.DISCIPLINE, service.sessions.active.value?.mode)
        waitFor("the answer") { second.state.value == VoiceState.Answered("Started") }
        waitFor("it to close by itself") {
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
            stayed.get().isFinishing
        }
    }
}
