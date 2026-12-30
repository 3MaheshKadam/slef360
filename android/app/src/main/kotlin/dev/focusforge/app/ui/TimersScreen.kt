package dev.focusforge.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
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
    var isStopwatch by rememberSaveable { mutableStateOf(false) }
    var focus by rememberSaveable { mutableIntStateOf(25) }
    var rest by rememberSaveable { mutableIntStateOf(5) }
    var rounds by rememberSaveable { mutableIntStateOf(4) }
    var topic by rememberSaveable(stateSaver = ChosenTopic.Saver) { mutableStateOf(ChosenTopic()) }
    val pomodoro = Pomodoro(focus * 60_000L, rest * 60_000L)

    Crossfade(session, label = "timer") { running ->
        if (running != null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 12.dp)) {
                SetupPanel(permissions, shouldBlock = running.mode != StudyMode.NORMAL)
                SessionNow(model, running, tracks, onChooseApps)
            }
            return@Crossfade
        }
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SetupPanel(permissions, shouldBlock = false)
                Segments(listOf(false, true), isStopwatch, { if (it) "Stopwatch" else "Pomodoro" }) { isStopwatch = it }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (isStopwatch) {
                        Text("00:00", style = TimerStyle)
                    } else {
                        Text("$rounds × $focus", Modifier.alignByBaseline(), style = TimerStyle)
                        Text("min", Modifier.alignByBaseline().padding(start = 6.dp), style = MaterialTheme.typography.titleLarge)
                    }
                }
                if (!isStopwatch) {
                    Labelled("Focus") { Choices(listOf(15, 25, 45, 60), focus, { "$it" }) { focus = it } }
                    Labelled("Break") { Choices(listOf(5, 10, 15), rest, { "$it" }) { rest = it } }
                    Labelled("Rounds") { Choices(listOf(2, 3, 4, 6), rounds, { "$it" }) { rounds = it } }
                }
                Column {
                    if (!isStopwatch) {
                        ModeTabs(mode, onChange = onChooseMode)
                        BlockedApps(model, mode, onChooseApps)
                    }
                    TopicLine(model, topic, tracks) { topic = it }
                }
            }
            if (isStopwatch) {
                MainButton("Start stopwatch", Modifier.padding(horizontal = Edge, vertical = 12.dp)) {
                    model.startStopwatch(topic.name, topic.id)
                }
            } else {
                StartButton(model, mode, "Start, ends ${clockTime(System.currentTimeMillis() + pomodoro.plannedMs(rounds))}") {
                    model.startPomodoro(mode, topic.name, topic.id, pomodoro, rounds)
                }
            }
        }
    }
}

@Composable
private fun Labelled(label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.3f), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.weight(0.7f)) { content() }
    }
}
