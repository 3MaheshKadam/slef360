package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.R
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.TopicRow
import dev.focusforge.app.data.split
import dev.focusforge.core.TimeKind

val TimeKind.label: String
    get() = when (this) {
        TimeKind.STUDY -> "Study"
        TimeKind.PROJECT -> "Project"
        TimeKind.INTERVIEW -> "Interview prep"
        TimeKind.APPLICATIONS -> "Job applications"
        TimeKind.QUIET -> "Quiet time"
        TimeKind.WASTED -> "Wasted"
        TimeKind.OFFICE -> "Office"
    }

/** Asks where the time of a finished session went. Works for new and for old sessions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitSession(model: StudyViewModel, finished: FinishedSession, onClose: () -> Unit) {
    val tracks by model.tracks.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SplitForm(
            finished,
            topic = tracks.orEmpty().flatMap { it.topics }.find { it.id == finished.session.topicId },
        ) { minutes, confidence, recalled ->
            model.split(finished, minutes, confidence, recalled)
            onClose()
        }
    }
}

@Composable
fun SplitForm(
    finished: FinishedSession,
    topic: TopicRow?,
    onSave: (minutes: Map<TimeKind, Int>, confidence: Int, recalled: Boolean?) -> Unit,
) {
    val id = finished.session.id
    var split by remember(id) { mutableStateOf(finished.split) }
    var confidence by remember(id) { mutableIntStateOf(finished.review?.confidence ?: 0) }
    var recalled by remember(id) { mutableStateOf<Boolean?>(null) }
    val question = topic?.recallQuestion.orEmpty()
    // Small steps for a short session, larger ones for a long one.
    val step = if (split.totalMinutes <= 60) 5 else if (split.totalMinutes <= 120) 10 else 15

    Column(Modifier.padding(horizontal = Edge)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text("Where did ${minutes(split.totalMinutes)} go?", style = MaterialTheme.typography.headlineSmall)
            Muted("${finished.session.topic}, ${dayAndTime(finished.session.startedAtMs)}")
            Text(
                if (split.leftMinutes == 0) "All split" else "${minutes(split.leftMinutes)} left. Tap a name to give it the rest.",
                Modifier.padding(top = 12.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            TimeKind.entries.forEach { kind ->
                if (kind == TimeKind.QUIET) {
                    Muted("Doesn't count as productive", Modifier.padding(top = 16.dp))
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val spent = split.minutes[kind] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable(onClickLabel = "Give it the rest") { split = split.filled(kind) }
                            .heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            kind.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (spent > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton({ split = split.adjusted(kind, -step) }, enabled = spent > 0) {
                        Icon(painterResource(R.drawable.ic_remove), "Less ${kind.label}")
                    }
                    Text(
                        "$spent",
                        Modifier.width(40.dp),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    IconButton({ split = split.adjusted(kind, step) }, enabled = split.leftMinutes > 0) {
                        Icon(painterResource(R.drawable.ic_add), "More ${kind.label}")
                    }
                }
            }
            Column(Modifier.padding(top = 24.dp, bottom = 8.dp), Arrangement.spacedBy(12.dp)) {
                if (question.isNotBlank()) {
                    Text(question, style = MaterialTheme.typography.titleMedium)
                    Pills(listOf(true, false), { it == recalled }, { if (it) "I knew it" else "I did not" }) { recalled = it }
                }
                ConfidencePicker(confidence, hint = "Optional. 1 is weak, 5 is strong") { confidence = it }
            }
        }
        MainButton("Save", Modifier.padding(vertical = 12.dp), enabled = split.minutes.isNotEmpty()) {
            onSave(split.minutes, confidence, recalled)
        }
    }
}

private fun minutes(minutes: Int) = duration(minutes * 60_000L)
