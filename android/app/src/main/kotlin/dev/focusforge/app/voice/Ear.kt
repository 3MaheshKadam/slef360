package dev.focusforge.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Listens to one sentence with the phone's own speech recognition. It prefers the kind that works on the
 * phone itself, and falls back to the phone's usual service, which may use the internet.
 */
class Ear(private val context: Context, private val model: VoiceViewModel) {
    private var recognizer: SpeechRecognizer? = null

    fun listen(onDevice: Boolean = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
        close()
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(context)) {
            return model.onFailed("This phone has no speech recognition")
        }
        model.onListening()
        recognizer = (
            if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
            ).apply {
            setRecognitionListener(Listener(onDevice))
            startListening(request())
        }
    }

    fun close() {
        recognizer?.destroy()
        recognizer = null
    }

    private fun request() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, spokenLocale().toLanguageTag())
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        .putStringArrayListExtra(
            RecognizerIntent.EXTRA_BIASING_STRINGS,
            arrayListOf("Strict", "Discipline", "Normal", "Pomodoro", "stopwatch", "routine", "topic"),
        )

    private inner class Listener(private val onDevice: Boolean) : RecognitionListener {
        override fun onPartialResults(partial: Bundle) {
            guesses(partial).firstOrNull()?.takeIf { it.isNotBlank() }?.let(model::onPartly)
        }

        override fun onResults(results: Bundle) = model.onHeard(guesses(results))

        override fun onError(error: Int) = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                model.onFailed("I did not hear anything")
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                model.onFailed("Allow the microphone to use voice", needsPermission = true)
            // Usually the language is not downloaded.
            else -> when {
                onDevice -> listen(onDevice = false)
                error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    model.onFailed("Speech recognition needs the internet on this phone")
                else -> model.onFailed("Speech recognition did not work")
            }
        }

        private fun guesses(results: Bundle) =
            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}

/** Commands are in English, whatever language the phone is in. */
fun spokenLocale(): Locale =
    Locale.getDefault().takeIf { it.language == "en" } ?: Locale.forLanguageTag("en-IN")
