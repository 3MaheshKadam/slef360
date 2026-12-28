package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.TrackWithTopics
import dev.focusforge.core.StudyMode

@Composable
fun FocusScreen(model: MainViewModel, study: StudyViewModel, routines: RoutineViewModel, onChooseApps: () -> Unit) {
    val session by model.session.collectAsStateWithLifecycle()
    val remaining by model.remainingMs.collectAsStateWithLifecycle()
    val attempts by model.attempts.collectAsStateWithLifecycle()
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val modeSettings by model.modeSettings.collectAsStateWithLifecycle()
    val allRoutines by routines.routines.collectAsStateWithLifecycle()
    var strictChosen by rememberSaveable { mutableStateOf(false) }
    val mode = if (strictChosen) StudyMode.STRICT else modeSettings.everyday
    val tracks by study.tracks.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        val running = session
        PermissionCards(permissions, sessionRunning = running != null)
        if (running != null) {
            RunningSession(running, remaining ?: 0, attempts, onEnd = model::endEarly)
            tracks.orEmpty().flatMap { it.topics }.find { it.id == running.topicId }?.let { TopicDetails(it) }
        } else {
            ModePicker(mode) {
                strictChosen = it == StudyMode.STRICT
                if (it != StudyMode.STRICT) model.setEverydayMode(it)
            }
            if (mode == StudyMode.DISCIPLINE && !(permissions.accessibilityOn && permissions.blockerRunning)) {
                Text(
                    "Nothing is blocked yet, because the app blocker is off. Turn it on above.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (mode == StudyMode.DISCIPLINE && !permissions.usageAccess) {
                Text(
                    "Daily limits need Usage Access. Turn it on above.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            routines.nextLabel(allRoutines.orEmpty())?.let { Text("Next routine: $it") }
            TodayPanel(study)
            NewSession(
                mode = mode,
                blockerReady = permissions.accessibilityOn && permissions.blockerRunning,
                selectedCount = selected?.size,
                tracks = tracks.orEmpty(),
                onChooseApps = onChooseApps,
                onStart = { topic, topicId, minutes -> model.start(mode, topic, topicId, minutes) },
            )
        }
    }
}

@Composable
private fun RunningSession(session: SessionRow, remainingMs: Long, attempts: Int, onEnd: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(session.topic, style = MaterialTheme.typography.headlineMedium)
        if (session.routineId != null) Muted("Started by your routine")
        Text(countdown(remainingMs), style = TimerStyle)
        Text(
            "Ends at ${clockTime(System.currentTimeMillis() + remainingMs)}",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            when (session.mode) {
                StudyMode.NORMAL -> "Study timer only. It blocks nothing by itself."
                StudyMode.DISCIPLINE ->
                    "Discipline Mode. ${count(attempts, "distraction attempt")} so far."
                StudyMode.STRICT ->
                    "Strict Mode. ${count(session.blockedPackages.size, "app")} blocked, " +
                        "${count(attempts, "distraction attempt")} so far. There is no end button. " +
                        "Calls and phone settings still work."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (session.mode.canEndInApp) {
            OutlinedButton(onClick = onEnd) { Text("End session") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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

    Text("Start a session", style = MaterialTheme.typography.headlineMedium)
    OutlinedTextField(
        value = topic,
        onValueChange = {
            topic = it.take(80)
            topicId = null
        },
        label = { Text("What will you study?") },
        placeholder = { Text("Hybrid retrieval") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (tracks.any { it.topics.isNotEmpty() }) {
        TextButton(onClick = { choosing = true }) { Text("Choose from your topics") }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 15, 25, 60).forEach {
            FilterChip(
                selected = minutes == it,
                onClick = { minutes = it },
                label = { Text("$it min") },
            )
        }
    }
    if (mode != StudyMode.NORMAL) TextButton(onClick = onChooseApps) {
        Text(
            when (selectedCount) {
                null -> "Loading apps"
                0 -> if (mode == StudyMode.STRICT) "Choose apps to block" else "Choose apps and limits"
                else ->
                    if (mode == StudyMode.STRICT) "${count(selectedCount, "app")} will be blocked. Change"
                    else "Change apps and limits"
            },
        )
    }
    Button(
        onClick = { if (mode == StudyMode.STRICT) confirming = true else onStart(topic, topicId, minutes) },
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
            title = { Text("Block apps for $minutes minutes?") },
            text = { Text("You cannot end a Strict session from this app. Calls and phone settings still work.") },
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
