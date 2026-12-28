package dev.focusforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.QuestionRow
import dev.focusforge.app.data.TrackRow
import java.util.UUID

private const val INTERVIEW_LENGTH = 5

@Composable
fun InterviewScreen(model: InterviewViewModel, tracks: List<TrackRow>) {
    val questions by model.questions.collectAsStateWithLifecycle()
    val interviews by model.interviews.collectAsStateWithLifecycle()
    val running by model.running.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<QuestionRow?>(null) }
    var trackId by rememberSaveable { mutableStateOf<String?>(null) }

    running?.let {
        MockInterview(it, onRate = model::rate, onClose = model::close)
        return
    }
    editing?.let { question ->
        QuestionEditor(
            question = question,
            tracks = tracks,
            isNew = questions.none { it.id == question.id },
            onSave = { model.save(it); editing = null },
            onDelete = { model.delete(question); editing = null },
            onClose = { editing = null },
        )
        return
    }

    val shown = questions.filter { trackId == null || it.trackId == trackId }
    val note = when {
        tracks.isEmpty() -> "Add a study track first. Questions belong to a track."
        questions.isEmpty() -> "Write down questions you expect in interviews, with your own answers."
        else -> "${count(questions.size, "question")}, ${questions.count { it.isWeak }} weak"
    }
    ListScreen("Interview questions", note) {
        if (tracks.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(trackId == null, { trackId = null }, { Text("All") })
                    tracks.forEach { track ->
                        FilterChip(trackId == track.id, { trackId = track.id }, { Text(track.name) })
                    }
                }
                Button(
                    onClick = { model.start(shown, INTERVIEW_LENGTH) },
                    enabled = shown.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(56.dp),
                ) { Text("Start mock interview") }
                InlineAction("Add question") {
                    editing = QuestionRow(UUID.randomUUID().toString(), trackId ?: tracks.first().id, "")
                }
            }
        }
        groupedItems(shown, key = { it.id }) { question ->
            Column(Modifier.fillMaxWidth().clickable { editing = question }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(question.text, style = MaterialTheme.typography.bodyLarge)
                if (question.isWeak) Text("Weak", color = MaterialTheme.colorScheme.error)
            }
        }
        if (interviews.isNotEmpty()) {
            item {
                Text(
                    "Past mock interviews",
                    Modifier.padding(top = 24.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            groupedItems(interviews, key = { "interview-${it.id}" }) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text("Confident on ${it.confident} of ${it.asked}")
                    Muted("${dayAndTime(it.startedAtMs)}, ${duration(it.durationMs)}")
                }
            }
        }
    }
}

@Composable
private fun MockInterview(interview: RunningInterview, onRate: (Int) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val question = interview.current
        if (question == null) {
            Text("Interview finished", style = MaterialTheme.typography.headlineMedium)
            Text("Confident on ${interview.confident} of ${interview.questions.size}. Weak questions come up first next time.")
            Button(onClick = onClose) { Text("Close") }
            return@Column
        }
        var showAnswer by rememberSaveable(question.id) { mutableStateOf(false) }
        Muted("Question ${interview.ratings.size + 1} of ${interview.questions.size}")
        Text(question.text, style = MaterialTheme.typography.headlineMedium)
        Text("Answer out loud, as you would to an interviewer.")
        if (!showAnswer) {
            Button(
                onClick = { showAnswer = true },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Compare with my answer") }
        } else {
            Panel {
                Text(question.answer.ifBlank { "You have not written an answer yet." })
                ConfidencePicker(value = 0, hint = "1 or 2 marks the question as weak.", onChange = onRate)
            }
        }
        TextButton(onClick = onClose) { Text("Stop interview") }
    }
}

@Composable
private fun QuestionEditor(
    question: QuestionRow,
    tracks: List<TrackRow>,
    isNew: Boolean,
    onSave: (QuestionRow) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var text by rememberSaveable(question.id) { mutableStateOf(question.text) }
    var answer by rememberSaveable(question.id) { mutableStateOf(question.answer) }
    var trackId by rememberSaveable(question.id) { mutableStateOf(question.trackId) }
    BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            if (isNew) "New question" else "Edit question",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.headlineMedium,
        )
        Panel {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tracks.forEach { FilterChip(trackId == it.id, { trackId = it.id }, { Text(it.name) }) }
            }
            Field("Question", text) { text = it }
            Field("Your answer", answer) { answer = it }
        }
        Button(
            onClick = { onSave(question.copy(text = text.trim(), answer = answer.trim(), trackId = trackId)) },
            enabled = text.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Save question") }
        Row {
            TextButton(onClick = onClose) { Text("Cancel") }
            if (!isNew) DeleteButton("Delete question", onDelete)
        }
    }
}
