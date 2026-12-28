package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.TopicRow
import kotlin.math.roundToInt

@Composable
fun SessionReviewDialog(
    finished: FinishedSession,
    topic: TopicRow?,
    onSave: (theoryMinutes: Int, confidence: Int, recalled: Boolean?) -> Unit,
    onDismiss: () -> Unit,
) {
    val total = (finished.session.durationMs / 60_000).toInt()
    val before = finished.review
    val question = topic?.recallQuestion.orEmpty()
    var theory by rememberSaveable { mutableIntStateOf(before?.theoryMinutes ?: total) }
    var confidence by rememberSaveable { mutableIntStateOf(before?.confidence ?: 0) }
    var recalled by rememberSaveable { mutableStateOf<Boolean?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review ${finished.session.topic}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (total > 0) {
                    Text("Theory $theory min, practice ${total - theory} min")
                    Slider(theory.toFloat(), { theory = it.roundToInt() }, valueRange = 0f..total.toFloat())
                }
                if (question.isNotBlank()) {
                    Text(question, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(recalled == true, { recalled = true }, { Text("I could answer it") })
                        FilterChip(recalled == false, { recalled = false }, { Text("I could not") })
                    }
                }
                ConfidencePicker(confidence) { confidence = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(theory, confidence, recalled) }, enabled = confidence > 0) {
                Text("Save review")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

/** Asks first and shows the notes only when wanted, so that the answer comes from memory. */
@Composable
fun RevisionDialog(topic: TopicRow, onSave: (confidence: Int) -> Unit, onDismiss: () -> Unit) {
    var showNotes by rememberSaveable { mutableStateOf(false) }
    var confidence by rememberSaveable { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(topic.name) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    topic.recallQuestion.ifBlank { "Explain this topic from memory, out loud or on paper." },
                    style = MaterialTheme.typography.titleMedium,
                )
                if (showNotes) TopicDetails(topic, showQuestion = false)
                else InlineAction("Show my notes") { showNotes = true }
                ConfidencePicker(confidence) { confidence = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(confidence) }, enabled = confidence > 0) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

@Composable
fun ConfidencePicker(
    value: Int,
    hint: String = "1 or 2 brings the topic back tomorrow. 5 means you could teach it.",
    onChange: (Int) -> Unit,
) {
    Column {
        Text("How confident are you?")
        Muted(hint)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { Choice("$it", value == it, Modifier.weight(1f)) { onChange(it) } }
        }
    }
}
