package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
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
        tracks.isEmpty() -> "Add a study track first"
        questions.isEmpty() -> null
        else -> "${count(questions.size, "question")}, ${questions.count { it.isWeak }} weak"
    }
    Column(Modifier.fillMaxSize()) {
    ListScreen(null, note, Modifier.weight(1f)) {
        if (tracks.isNotEmpty()) {
            item {
                Pills(listOf(null) + tracks, { it?.id == trackId }, { it?.name ?: "All" }) { trackId = it?.id }
                InlineAction("Add question") {
                    editing = QuestionRow(UUID.randomUUID().toString(), trackId ?: tracks.first().id, "")
                }
            }
        }
        lines(shown, key = { it.id }) { question ->
            Row(
                Modifier.fillMaxWidth().clickable { editing = question }.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(question.text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (question.isWeak) Text("Weak", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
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
            lines(interviews, key = { "interview-${it.id}" }) {
                Column(Modifier.padding(vertical = 14.dp)) {
                    Text("Confident on ${it.confident} of ${it.asked}", style = MaterialTheme.typography.titleMedium)
                    Muted("${dayAndTime(it.startedAtMs)}, ${duration(it.durationMs)}")
                }
            }
        }
    }
        if (shown.isNotEmpty()) {
            MainButton("Start mock interview", Modifier.padding(horizontal = Edge, vertical = 12.dp)) {
                model.start(shown, INTERVIEW_LENGTH)
            }
        }
    }
}

@Composable
private fun MockInterview(interview: RunningInterview, onRate: (Int) -> Unit, onClose: () -> Unit) {
    val question = interview.current
    var showAnswer by rememberSaveable(question?.id) { mutableStateOf(false) }
    FullPage(onClose) {
        BackBar(
            if (question == null) "Interview finished" else "Question ${interview.ratings.size + 1} of ${interview.questions.size}",
            "Stop interview",
            onClose,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (question == null) {
                Text("${interview.confident} of ${interview.questions.size}", style = TimerStyle)
                Text("answered with confidence")
            } else {
                Text(question.text, style = MaterialTheme.typography.displaySmall)
                if (showAnswer) {
                    Text(question.answer.ifBlank { "No answer written yet" })
                    ConfidencePicker(value = 0, hint = "1 is weak, 5 is strong", onChange = onRate)
                } else {
                    Muted("Answer out loud")
                }
            }
        }
        val button = Modifier.padding(horizontal = Edge, vertical = 12.dp)
        if (question == null) MainButton("Close", button, onClick = onClose)
        else if (!showAnswer) MainButton("Compare with my answer", button) { showAnswer = true }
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
    EditorPage(
        title = if (isNew) "New question" else "Edit question",
        saveLabel = "Save question",
        canSave = text.isNotBlank(),
        onSave = { onSave(question.copy(text = text.trim(), answer = answer.trim(), trackId = trackId)) },
        onClose = onClose,
    ) {
        Pills(tracks, { it.id == trackId }, { it.name }) { trackId = it.id }
        Field("Question", text) { text = it }
        Field("Your answer", answer) { answer = it }
        if (!isNew) DeleteButton("Delete question", onDelete)
    }
}
