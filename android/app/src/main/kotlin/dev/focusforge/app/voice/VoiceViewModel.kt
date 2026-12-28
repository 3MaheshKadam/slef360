package dev.focusforge.app.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.focusforge.core.CommandParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface VoiceState {
    /** [heard] grows while the user speaks. */
    data class Listening(val heard: String = "") : VoiceState

    /** A session that cannot be ended is about to start. */
    data class StartingSoon(val text: String, val seconds: Int) : VoiceState
    data class Answered(val text: String) : VoiceState
    data class Failed(val text: String, val needsPermission: Boolean = false) : VoiceState
}

@HiltViewModel
class VoiceViewModel @Inject constructor(private val runner: CommandRunner) : ViewModel() {
    private val current = MutableStateFlow<VoiceState>(VoiceState.Listening())
    val state: StateFlow<VoiceState> = current

    private var work: Job? = null

    fun onListening() {
        work?.cancel()
        current.value = VoiceState.Listening()
    }

    fun onPartly(heard: String) {
        if (current.value is VoiceState.Listening) current.value = VoiceState.Listening(heard)
    }

    fun onFailed(text: String, needsPermission: Boolean = false) {
        current.value = VoiceState.Failed(text, needsPermission)
    }

    /** [guesses] are what the user may have said, the likeliest first. */
    fun onHeard(guesses: List<String>) {
        val command = CommandParser.parse(guesses)
        if (command == null) {
            val heard = guesses.firstOrNull { it.isNotBlank() }
            return onFailed(if (heard == null) "I did not hear anything" else "I heard \u201c$heard\u201d")
        }
        work?.cancel()
        work = viewModelScope.launch {
            var answer = runner.run(command)
            answer.start?.let { start ->
                for (seconds in SECONDS_TO_CANCEL downTo 1) {
                    current.value = VoiceState.StartingSoon(answer.text, seconds)
                    delay(1_000)
                }
                answer = start()
            }
            current.value = VoiceState.Answered(answer.text)
        }
    }

    /** Leaving before a session has started also means no. */
    fun cancel() {
        work?.cancel()
    }

    private companion object {
        const val SECONDS_TO_CANCEL = 5
    }
}
