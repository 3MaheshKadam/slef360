package dev.focusforge.app.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.ui.FocusTheme
import kotlinx.coroutines.delay

/** A small panel over whatever is open. It listens once, acts, answers and closes. */
@AndroidEntryPoint
class VoiceActivity : ComponentActivity() {
    private val model: VoiceViewModel by viewModels()
    private lateinit var ear: Ear
    private lateinit var speaker: Speaker

    private var isAsking = false
    private val askForMicrophone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        isAsking = false
        if (granted) ear.listen() else model.onFailed("Allow the microphone to use voice", needsPermission = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ear = Ear(this, model)
        speaker = Speaker(this)
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val answer = (state as? VoiceState.Answered)?.text
            val soon = (state as? VoiceState.StartingSoon)?.text
            LaunchedEffect(answer, soon) {
                (answer ?: soon)?.let(speaker::say)
                if (answer != null) {
                    // Long enough to hear it and to read it.
                    delay(2_500L + 60 * answer.length)
                    finish()
                }
            }
            FocusTheme {
                VoicePanel(state, onAgain = ::listen, onAllow = ::openAppSettings, onClose = ::finish)
            }
        }
        if (savedInstanceState == null) listen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        listen()
    }

    override fun onStop() {
        super.onStop()
        if (isAsking) return
        // The microphone must never stay on behind another app.
        model.cancel()
        finish()
    }

    override fun onDestroy() {
        ear.close()
        speaker.close()
        super.onDestroy()
    }

    private fun listen() {
        speaker.stop()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            ear.listen()
        } else {
            isAsking = true
            askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun openAppSettings() = startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, VoiceActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
