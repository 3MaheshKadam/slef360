package dev.focusforge.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.StudyTargets
import dev.focusforge.app.data.TopicRow
import dev.focusforge.core.RevisionPlan

/** Today's study time against the goal. Opens the goals. */
@Composable
fun TodayFigure(model: StudyViewModel) {
    val today by model.progress.collectAsStateWithLifecycle()
    val progress = today ?: return
    var editing by rememberSaveable { mutableStateOf(false) }
    val goalMs = progress.targets.dailyMinutes * 60_000L
    Column(
        Modifier.clickable(onClickLabel = "Edit goals") { editing = true }.padding(top = 4.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(shortDuration(progress.studiedMs), style = MaterialTheme.typography.displaySmall)
        Muted(
            "of ${duration(goalMs)} today" +
                if (progress.streak > 0) ", ${count(progress.streak, "day")} in a row" else "",
        )
        val share by animateFloatAsState((progress.studiedMs / goalMs.toFloat()).coerceAtMost(1f), label = "goal")
        LinearProgressIndicator(
            progress = { share },
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp),
            trackColor = MaterialTheme.colorScheme.surfaceContainer,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
    if (editing) {
        GoalsDialog(progress.targets, onDismiss = { editing = false }) {
            model.save(it)
            editing = false
        }
    }
}

/** The session waiting for a review, the revisions that are due and the next routine. */
@Composable
fun NextUp(model: StudyViewModel, routine: String?) {
    val today by model.progress.collectAsStateWithLifecycle()
    var reviewing by remember { mutableStateOf<FinishedSession?>(null) }
    var revising by remember { mutableStateOf<TopicRow?>(null) }
    val progress = today ?: return

    @Composable
    fun Line(kind: String, name: String, onClick: (() -> Unit)?) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SettingRow(onClick) {
            Column(Modifier.weight(1f)) {
                Muted(kind)
                Text(name, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    progress.toReview?.let { finished -> Line("Review last session", finished.session.topic) { reviewing = finished } }
    progress.due.forEach { topic -> Line("Revise today", topic.name) { revising = topic } }
    routine?.let { Line("Next routine", it, onClick = null) }

    reviewing?.let { finished -> ReviewSession(model, finished) { reviewing = null } }
    revising?.let { topic ->
        RevisionDialog(
            topic,
            onSave = { model.revise(topic, it); revising = null },
            onDismiss = { revising = null },
        )
    }
}

@Composable
fun ReviewSession(model: StudyViewModel, finished: FinishedSession, onClose: () -> Unit) {
    val tracks by model.tracks.collectAsStateWithLifecycle()
    SessionReviewDialog(
        finished = finished,
        topic = tracks.orEmpty().flatMap { it.topics }.find { it.id == finished.session.topicId },
        onSave = { theory, confidence, recalled ->
            model.review(finished.session, theory, confidence, recalled)
            onClose()
        },
        onDismiss = onClose,
    )
}

@Composable
private fun GoalsDialog(targets: StudyTargets, onDismiss: () -> Unit, onSave: (StudyTargets) -> Unit) {
    var minutes by rememberSaveable { mutableStateOf(targets.dailyMinutes.toString()) }
    var career by rememberSaveable { mutableStateOf(targets.careerGoal) }
    var days by rememberSaveable { mutableStateOf(targets.revisionDays.joinToString()) }
    val goodMinutes = minutes.toIntOrNull()?.takeIf { it in 1..1_440 }
    val goodDays = RevisionPlan.parse(days)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Goals") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    minutes,
                    { minutes = it },
                    label = { Text("Study minutes a day") },
                    isError = goodMinutes == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(career, { career = it.take(80) }, label = { Text("Career goal") })
                OutlinedTextField(
                    days,
                    { days = it },
                    label = { Text("Revise after this many days") },
                    supportingText = { Text("Rising numbers with commas, such as 1, 3, 7") },
                    isError = goodDays == null,
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(StudyTargets(goodMinutes!!, career.trim(), goodDays!!)) },
                enabled = goodMinutes != null && goodDays != null,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
