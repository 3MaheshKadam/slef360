package dev.focusforge.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.TrackWithTopics
import dev.focusforge.core.Pomodoro
import dev.focusforge.core.StudyMode

/** Sessions that are not a single countdown. A running session shows here and on the Focus page. */
@Composable
fun TimersScreen(
    model: MainViewModel,
    tracks: List<TrackWithTopics>,
    mode: StudyMode,
    onChooseMode: (StudyMode) -> Unit,
    onChooseApps: () -> Unit,
) {
    val session by model.session.collectAsStateWithLifecycle()
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    var isStopwatch by rememberSaveable { mutableStateOf(false) }
    var focus by rememberSaveable { mutableIntStateOf(25) }
    var rest by rememberSaveable { mutableIntStateOf(5) }
    var rounds by rememberSaveable { mutableIntStateOf(4) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SetupPanel(permissions, shouldBlock = (session?.mode ?: StudyMode.NORMAL) != StudyMode.NORMAL)
        Crossfade(session, label = "timer") { running ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (running != null) {
                    SessionNow(model, running, tracks, onChooseApps)
                    return@Column
                }
                Choices(listOf(false, true), isStopwatch, { if (it) "Stopwatch" else "Pomodoro" }) { isStopwatch = it }
                Panel(Modifier.animateContentSize()) {
                    if (!isStopwatch) ModePicker(mode, onChooseMode)
                    val pomodoro = Pomodoro(focus * 60_000L, rest * 60_000L)
                    NewSession(
                        startLabel = if (isStopwatch) "Start stopwatch" else "Start ${mode.label} Pomodoro",
                        mode = if (isStopwatch) StudyMode.NORMAL else mode,
                        blockerReady = permissions.accessibilityOn && permissions.blockerRunning,
                        selectedCount = selected?.size,
                        tracks = tracks,
                        onChooseApps = onChooseApps,
                        onStart = { topic, topicId ->
                            if (isStopwatch) model.startStopwatch(topic, topicId)
                            else model.startPomodoro(mode, topic, topicId, pomodoro, rounds)
                        },
                    ) {
                        if (!isStopwatch) {
                            Labelled("Focus") { Choices(listOf(15, 25, 45, 60), focus, { "$it min" }) { focus = it } }
                            Labelled("Break") { Choices(listOf(5, 10, 15), rest, { "$it min" }) { rest = it } }
                            Labelled("Rounds") { Choices(listOf(2, 3, 4, 6), rounds, { "$it" }) { rounds = it } }
                            Muted("${duration(pomodoro.plannedMs(rounds))} in total")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Labelled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
