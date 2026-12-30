package dev.focusforge.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.TrackWithTopics
import dev.focusforge.core.StudyMode

@Composable
fun FocusScreen(
    model: MainViewModel,
    study: StudyViewModel,
    routines: RoutineViewModel,
    mode: StudyMode,
    onChooseMode: (StudyMode) -> Unit,
    onChooseApps: () -> Unit,
) {
    val session by model.session.collectAsStateWithLifecycle()
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val allRoutines by routines.routines.collectAsStateWithLifecycle()
    val tracks by study.tracks.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableIntStateOf(15) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            // Room below for the mic button.
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SetupPanel(
            permissions,
            shouldBlock = (session?.mode ?: StudyMode.NORMAL) != StudyMode.NORMAL,
        )
        Crossfade(session, label = "session") { running ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (running != null) {
                    SessionNow(model, running, tracks.orEmpty(), onChooseApps)
                } else {
                    Panel(Modifier.animateContentSize()) {
                        ModePicker(mode, onChooseMode)
                        NewSession(
                            startLabel = "Start ${mode.label} session",
                            mode = mode,
                            blockerReady = permissions.accessibilityOn && permissions.blockerRunning,
                            selectedCount = selected?.size,
                            tracks = tracks.orEmpty(),
                            onChooseApps = onChooseApps,
                            onStart = { topic, topicId -> model.start(mode, topic, topicId, minutes) },
                        ) {
                            Choices(listOf(2, 15, 25, 60), minutes, { "$it min" }) { minutes = it }
                        }
                    }
                    Panel {
                        TodayPanel(study)
                        routines.nextLabel(allRoutines.orEmpty())?.let { Text("Next routine: $it") }
                    }
                }
            }
        }
        PayAction(permissions, model::pauseForPayment)
    }
}

/** The running session, on whichever page the user looks for it. */
@Composable
fun SessionNow(
    model: MainViewModel,
    session: SessionRow,
    tracks: List<TrackWithTopics>,
    onChooseApps: () -> Unit,
) {
    val remaining by model.remainingMs.collectAsStateWithLifecycle()
    val attempts by model.attempts.collectAsStateWithLifecycle()
    RunningSession(session, remaining ?: 0, attempts, onEnd = model::endEarly)
    if (session.mode == StudyMode.DISCIPLINE) Panel { DailyLimits(model, onChooseApps) }
    tracks.flatMap { it.topics }.find { it.id == session.topicId }?.let {
        if (it.hasDetails) Panel { TopicDetails(it) }
    }
}

@Composable
private fun RunningSession(session: SessionRow, remainingMs: Long, attempts: Int, onEnd: () -> Unit) {
    val phase = session.phase(remainingMs)
    val elapsed = session.elapsedMs(remainingMs)
    val shown = if (session.isStopwatch) elapsed else phase?.leftMs ?: remainingMs
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(session.topic, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Muted(
            when {
                session.isStopwatch -> "Stopwatch"
                phase != null -> "${session.mode.label} Mode, round ${phase.round} of " +
                    "${session.pomodoro?.rounds(session.timer.plannedMs)}"
                session.routineId != null -> "${session.mode.label} Mode, from your routine"
                else -> "${session.mode.label} Mode"
            },
        )
        Box(
            Modifier.padding(vertical = 12.dp).widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = {
                    when {
                        // Goes round once an hour.
                        session.isStopwatch -> elapsed % HOUR_MS / HOUR_MS.toFloat()
                        phase != null -> phase.leftMs / phase.lengthMs.toFloat()
                        else -> remainingMs / session.timer.plannedMs.toFloat()
                    }
                },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 8.dp,
                trackColor = MaterialTheme.colorScheme.secondaryContainer,
                gapSize = 0.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (phase != null) {
                    Text(if (phase.isBreak) "Break" else "Focus", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    if (session.isStopwatch) stopwatch(elapsed) else countdown(shown),
                    style = if (shown > HOUR_MS - 1_000) LongTimerStyle else TimerStyle,
                    maxLines = 1,
                )
                Text(
                    when {
                        session.isStopwatch -> "Started at ${clockTime(session.startedAtMs)}"
                        // Not the end of this round, which is what the countdown shows.
                        phase != null -> "All rounds end ${clockTime(System.currentTimeMillis() + remainingMs)}"
                        else -> "Ends at ${clockTime(System.currentTimeMillis() + remainingMs)}"
                    },
                )
            }
        }
        val stopped = "${count(attempts, "distraction")} stopped"
        when (session.mode) {
            StudyMode.NORMAL -> Unit
            StudyMode.DISCIPLINE -> Text(stopped)
            StudyMode.STRICT -> Text("${count(session.blockedPackages.size, "app")} blocked, $stopped")
        }
        if (session.canEndInApp) {
            FilledTonalButton(onClick = onEnd) { Text(if (session.isStopwatch) "Stop" else "End session") }
        }
    }
}

/** Asks for the topic and, through [length], for the time. */
@Composable
fun NewSession(
    startLabel: String,
    mode: StudyMode,
    blockerReady: Boolean,
    selectedCount: Int?,
    tracks: List<TrackWithTopics>,
    onChooseApps: () -> Unit,
    onStart: (topic: String, topicId: String?) -> Unit,
    length: @Composable () -> Unit,
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var topicId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }

    if (mode != StudyMode.NORMAL) {
        InlineAction(
            when {
                mode == StudyMode.DISCIPLINE -> "Change apps and limits"
                selectedCount == null -> "Loading apps"
                selectedCount == 0 -> "Choose apps to block"
                else -> "Blocks ${count(selectedCount, "app")}. Change"
            },
            onChooseApps,
        )
    }
    OutlinedTextField(
        value = topic,
        onValueChange = {
            topic = it.take(80)
            topicId = null
        },
        label = { Text("What will you study?") },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
    if (tracks.any { it.topics.isNotEmpty() }) {
        InlineAction("Choose from your topics") { choosing = true }
    }
    length()
    Button(
        onClick = { onStart(topic, topicId) },
        enabled = when (mode) {
            StudyMode.NORMAL -> true
            StudyMode.DISCIPLINE -> blockerReady
            StudyMode.STRICT -> blockerReady && (selectedCount ?: 0) > 0
        },
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Text(startLabel)
    }

    if (choosing) {
        TopicPicker(
            tracks = tracks,
            onPick = {
                topic = it.name
                topicId = it.id
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

private const val HOUR_MS = 3_600_000L
