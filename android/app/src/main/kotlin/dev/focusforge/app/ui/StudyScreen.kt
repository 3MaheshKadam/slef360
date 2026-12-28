package dev.focusforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    val note = if (tracks.isEmpty()) "A track is a subject, such as RAG implementation. Topics go inside it."
    else "Choose a topic when you start a session."
    ListScreen("Study tracks", note) {
        if (tracks.isEmpty()) {
            item {
                Button(onClick = model::addPlannedTracks) { Text("Add the tracks from my plan") }
                Muted(StudyRepository.PLANNED_TRACKS.joinToString(), Modifier.padding(vertical = 8.dp))
            }
        }
        tracks.forEach { (track, topics) ->
            item(key = track.id) {
                Panel(Modifier.padding(bottom = 16.dp).animateItem()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(track.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { renaming = track }) { Text("Edit") }
                    }
                    topics.sortedBy { it.name.lowercase() }.forEach { topic ->
                        Column(Modifier.fillMaxWidth().clickable { editing = topic }.padding(vertical = 8.dp)) {
                            Text(topic.name, style = MaterialTheme.typography.bodyLarge)
                            dueDays[topic.id]?.let { Muted("Next revision ${day(it)}") }
                            if (topic.isWeak) Text("Weak question", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    InlineAction("Add topic") { editing = StudyRepository.newTopic(track.id) }
                }
            }
        }
        item {
            FilledTonalButton(onClick = { namingNew = true }) { Text("Add track") }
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
                OutlinedTextField(name, { name = it.take(60) }, label = { Text("Name") }, singleLine = true)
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
    TextButton(onClick = { if (sure) onDelete() else sure = true }) {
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
    BackHandler(onBack = onClose)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            if (isNew) "New topic" else "Edit topic",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.headlineMedium,
        )
        Panel {
            Field("Topic", name, singleLine = true) { name = it.take(80) }
            Field("Notes", notes) { notes = it }
            Field("Links and books, one per line", resources) { resources = it }
            Field("Practical exercise", exercise) { exercise = it }
            Field("Question to answer from memory", question) { question = it }
        }
        Button(
            onClick = {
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
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Save topic") }
        Row {
            TextButton(onClick = onClose) { Text("Cancel") }
            if (!isNew) DeleteButton("Delete topic", onDelete)
        }
    }
}

@Composable
fun Field(label: String, value: String, singleLine: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine,
        shape = MaterialTheme.shapes.medium,
    )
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

@Composable
fun TopicPicker(tracks: List<TrackWithTopics>, onPick: (TopicRow) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a topic") },
        text = {
            LazyColumn {
                tracks.filter { it.topics.isNotEmpty() }.forEach { (track, topics) ->
                    item { Muted(track.name, Modifier.padding(top = 12.dp)) }
                    items(topics.sortedBy { it.name.lowercase() }) { topic ->
                        Text(
                            topic.name,
                            Modifier.fillMaxWidth().clickable { onPick(topic) }.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
