package dev.focusforge.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    strictChosen: Boolean,
    onChooseStrict: (Boolean) -> Unit,
    onChooseApps: () -> Unit,
) {
    val session by model.session.collectAsStateWithLifecycle()
    val remaining by model.remainingMs.collectAsStateWithLifecycle()
    val attempts by model.attempts.collectAsStateWithLifecycle()
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val modeSettings by model.modeSettings.collectAsStateWithLifecycle()
    val allRoutines by routines.routines.collectAsStateWithLifecycle()
    val tracks by study.tracks.collectAsStateWithLifecycle()
    val mode = if (strictChosen) StudyMode.STRICT else modeSettings.everyday

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SetupPanel(
            permissions,
            shouldBlock = session != null || modeSettings.everyday == StudyMode.DISCIPLINE,
        )
        Crossfade(session, label = "session") { running ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (running != null) {
                    RunningSession(running, remaining ?: 0, attempts, onEnd = model::endEarly)
                    if (running.mode == StudyMode.DISCIPLINE) Panel { DailyLimits(model, onChooseApps) }
                    tracks.orEmpty().flatMap { it.topics }.find { it.id == running.topicId }?.let {
                        if (it.hasDetails) Panel { TopicDetails(it) }
                    }
                } else {
                    if (modeSettings.everyday == StudyMode.DISCIPLINE) DisciplineStatus(model, onChooseApps)
                    Panel(Modifier.animateContentSize()) {
                        ModePicker(mode) {
                            onChooseStrict(it == StudyMode.STRICT)
                            if (it != StudyMode.STRICT) model.setEverydayMode(it)
                        }
                        NewSession(
                            mode = mode,
                            blockerReady = permissions.accessibilityOn && permissions.blockerRunning,
                            selectedCount = selected?.size,
                            tracks = tracks.orEmpty(),
                            onChooseApps = onChooseApps,
                            onStart = { topic, topicId, minutes -> model.start(mode, topic, topicId, minutes) },
                        )
                    }
                    Panel {
                        TodayPanel(study)
                        routines.nextLabel(allRoutines.orEmpty())?.let { Text("Next routine: $it") }
                    }
                }
            }
        }
    }
}

@Composable
private fun RunningSession(session: SessionRow, remainingMs: Long, attempts: Int, onEnd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(session.topic, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Muted("${session.mode.label} Mode" + if (session.routineId != null) ", started by your routine" else "")
        Box(
            Modifier.padding(vertical = 12.dp).widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = { remainingMs / session.timer.plannedMs.toFloat() },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 8.dp,
                trackColor = MaterialTheme.colorScheme.secondaryContainer,
                gapSize = 0.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    countdown(remainingMs),
                    style = if (remainingMs > 3_599_000) LongTimerStyle else TimerStyle,
                    maxLines = 1,
                )
                Text("Ends at ${clockTime(System.currentTimeMillis() + remainingMs)}")
            }
        }
        Text(
            when (session.mode) {
                StudyMode.NORMAL -> "Study timer only. It blocks nothing by itself."
                StudyMode.DISCIPLINE -> "${count(attempts, "distraction attempt")} so far."
                StudyMode.STRICT ->
                    "${count(session.blockedPackages.size, "app")} blocked, " +
                        "${count(attempts, "distraction attempt")} so far.\n" +
                        "Calls and phone settings still work."
            },
            textAlign = TextAlign.Center,
        )
        if (session.mode.canEndInApp) FilledTonalButton(onClick = onEnd) { Text("End session") }
    }
}

@Composable
private fun NewSession(
    mode: StudyMode,
    blockerReady: Boolean,
    selectedCount: Int?,
    tracks: List<TrackWithTopics>,
    onChooseApps: () -> Unit,
    onStart: (topic: String, topicId: String?, minutes: Int) -> Unit,
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var topicId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var minutes by rememberSaveable { mutableIntStateOf(15) }
    var confirming by rememberSaveable { mutableStateOf(false) }

    if (mode != StudyMode.NORMAL) {
        InlineAction(
            when {
                mode == StudyMode.DISCIPLINE -> "Change apps and limits"
                selectedCount == null -> "Loading apps"
                selectedCount == 0 -> "Choose apps to block"
                else -> "${count(selectedCount, "app")} will be blocked. Change"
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
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 15, 25, 60).forEach {
            Choice("$it min", minutes == it, Modifier.weight(1f)) { minutes = it }
        }
    }
    Button(
        onClick = { if (!mode.canEndInApp) confirming = true else onStart(topic, topicId, minutes) },
        enabled = when (mode) {
            StudyMode.NORMAL -> true
            StudyMode.DISCIPLINE -> blockerReady
            StudyMode.STRICT -> blockerReady && (selectedCount ?: 0) > 0
        },
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Text("Start ${mode.label} session")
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
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Start $minutes minutes of ${mode.label}?") },
            text = { Text("It runs until the timer ends and you cannot stop it here. Calls and phone settings still work.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onStart(topic, topicId, minutes)
                }) { Text("Start session") }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Not now") }
            },
        )
    }
}
