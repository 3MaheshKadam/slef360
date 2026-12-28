package dev.focusforge.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech

/** Reads answers aloud. When the phone has no voice, the text on screen has to do. */
class Speaker(context: Context) {
    private var isReady = false
    private var waiting: String? = null
    private val voice: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        isReady = status == TextToSpeech.SUCCESS
        waiting?.let(::say)
    }

    fun say(text: String) {
        if (!isReady) {
            waiting = text
            return
        }
        waiting = null
        voice.language = spokenLocale()
        voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "answer")
    }

    fun stop() {
        waiting = null
        voice.stop()
    }

    fun close() = voice.shutdown()
}
