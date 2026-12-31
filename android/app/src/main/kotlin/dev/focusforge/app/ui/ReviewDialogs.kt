package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
                    topic.recallQuestion.ifBlank { "Explain this topic from memory" },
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
    hint: String = "1 is weak, 5 is strong",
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
