package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.R
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.TopicRow
import dev.focusforge.app.data.TrackRow
import dev.focusforge.app.data.TrackWithTopics

@Composable
fun StudyScreen(model: StudyViewModel) {
    val loaded by model.tracks.collectAsStateWithLifecycle()
    val revisions by model.revisions.collectAsStateWithLifecycle()
    val dueDays = revisions.associate { it.revision.topicId to it.revision.state.dueDay }
    var editing by remember { mutableStateOf<TopicRow?>(null) }
    var namingNew by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<TrackRow?>(null) }

    editing?.let { topic ->
        val isNew = loaded.orEmpty().none { entry -> entry.topics.any { it.id == topic.id } }
        TopicEditor(
            topic = topic,
            isNew = isNew,
            onSave = { model.save(it); editing = null },
            onDelete = { model.delete(topic); editing = null },
            onClose = { editing = null },
        )
        return
    }

    val tracks = loaded ?: return
    if (tracks.isEmpty()) {
        Column(Modifier.padding(horizontal = Edge, vertical = 16.dp), Arrangement.spacedBy(12.dp)) {
            Text("What are you studying?", style = MaterialTheme.typography.headlineMedium)
            Muted("A track is a subject. Its topics come back for revision.")
            StudyRepository.PLANNED_TRACKS.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
            MainButton("Use the tracks from my plan", Modifier.padding(top = 12.dp), onClick = model::addPlannedTracks)
            InlineAction("Add a track of my own") { namingNew = true }
        }
    } else {
        ListScreen(null, null) {
            tracks.forEachIndexed { index, (track, topics) ->
                item(key = track.id) {
                    Row(
                        Modifier.padding(top = if (index == 0) 0.dp else 28.dp).animateItem(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            track.name,
                            Modifier.weight(1f).clickable(onClickLabel = "Edit track") { renaming = track }.padding(vertical = 8.dp),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        IconButton({ editing = StudyRepository.newTopic(track.id) }) {
                            Icon(painterResource(R.drawable.ic_add), "Add topic to ${track.name}", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (topics.isEmpty()) Muted("No topics yet")
                }
                lines(topics.sortedBy { it.name.lowercase() }, key = { it.id }) { topic ->
                    Row(
                        Modifier.fillMaxWidth().clickable { editing = topic }.heightIn(min = 56.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(topic.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (topic.isWeak) Text("Weak", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        dueDays[topic.id]?.let { Muted(day(it)) }
                    }
                }
            }
            item { Column(Modifier.padding(top = 20.dp)) { InlineAction("Add track") { namingNew = true } } }
        }
    }

    if (namingNew) {
        TrackDialog("New track", "", onDelete = null, onDismiss = { namingNew = false }) {
            model.addTrack(it)
            namingNew = false
        }
    }
    renaming?.let { track ->
        TrackDialog(
            title = "Edit track",
            initial = track.name,
            onDelete = { model.delete(track); renaming = null },
            onDismiss = { renaming = null },
        ) {
            model.rename(track, it)
            renaming = null
        }
    }
}

@Composable
private fun TrackDialog(
    title: String,
    initial: String,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Field("Name", name, singleLine = true) { name = it.take(60) }
                if (onDelete != null) DeleteButton("Delete track and its topics", onDelete)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Asks for a second tap, because a deleted topic cannot be brought back. */
@Composable
fun DeleteButton(label: String, onDelete: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    TextButton({ if (sure) onDelete() else sure = true }, contentPadding = PaddingValues(vertical = 8.dp)) {
        Text(if (sure) "Tap again to delete" else label, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun TopicEditor(
    topic: TopicRow,
    isNew: Boolean,
    onSave: (TopicRow) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var name by rememberSaveable(topic.id) { mutableStateOf(topic.name) }
    var notes by rememberSaveable(topic.id) { mutableStateOf(topic.notes) }
    var resources by rememberSaveable(topic.id) { mutableStateOf(topic.resources) }
    var exercise by rememberSaveable(topic.id) { mutableStateOf(topic.exercise) }
    var question by rememberSaveable(topic.id) { mutableStateOf(topic.recallQuestion) }

    EditorPage(
        title = if (isNew) "New topic" else "Edit topic",
        saveLabel = "Save topic",
        canSave = name.isNotBlank(),
        onSave = {
            onSave(
                topic.copy(
                    name = name,
                    notes = notes.trim(),
                    resources = resources.trim(),
                    exercise = exercise.trim(),
                    recallQuestion = question.trim(),
                ),
            )
        },
        onClose = onClose,
    ) {
        Field("Topic", name, singleLine = true) { name = it.take(80) }
        Field("Notes", notes) { notes = it }
        Field("Links and books, one per line", resources) { resources = it }
        Field("Practical exercise", exercise) { exercise = it }
        Field("Question to answer from memory", question) { question = it }
        if (!isNew) DeleteButton("Delete topic", onDelete)
    }
}

val TopicRow.hasDetails: Boolean
    get() = listOf(notes, resources, exercise, recallQuestion).any { it.isNotBlank() }

/** What was prepared for a topic. Empty parts are left out. */
@Composable
fun TopicDetails(topic: TopicRow, showQuestion: Boolean = true) {
    val parts = listOf(
        "Notes" to topic.notes,
        "Links and books" to topic.resources,
        "Practical exercise" to topic.exercise,
        "Answer from memory" to if (showQuestion) topic.recallQuestion else "",
    ).filter { it.second.isNotBlank() }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            parts.forEach { (label, text) ->
                Column {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
