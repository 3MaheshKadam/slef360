package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.TrackWithTopics

/** Type a topic, or tap a recent or planned one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicSheet(
    current: String,
    recent: List<SessionRow>,
    tracks: List<TrackWithTopics>,
    onPick: (ChosenTopic) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        TopicChoices(current, recent, tracks, onPick)
    }
}

@Composable
fun TopicChoices(
    current: String,
    recent: List<SessionRow>,
    tracks: List<TrackWithTopics>,
    onPick: (ChosenTopic) -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    LazyColumn(Modifier.imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
        item {
            TextField(
                value = typed,
                onValueChange = { typed = it.take(80) },
                label = { Text("New topic") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = plainField(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) onPick(ChosenTopic(typed.trim())) }),
                trailingIcon = if (typed.isBlank()) null else ({ TextButton({ onPick(ChosenTopic(typed.trim())) }) { Text("Use") } }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (recent.isNotEmpty()) heading("Recent")
        items(recent) { Choice(it.topic, it.topic == current) { onPick(ChosenTopic(it.topic, it.topicId)) } }
        tracks.filter { it.topics.isNotEmpty() }.forEach { (track, topics) ->
            heading(track.name)
            items(topics.sortedBy { it.name.lowercase() }) { Choice(it.name, it.name == current) { onPick(ChosenTopic(it.name, it.id)) } }
        }
        if (current.isNotBlank()) item { InlineAction("Study without a topic") { onPick(ChosenTopic()) } }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.heading(text: String) =
    item { Text(text, Modifier.padding(top = 24.dp, bottom = 4.dp), style = MaterialTheme.typography.titleLarge) }

@Composable
private fun Choice(name: String, isCurrent: Boolean, onClick: () -> Unit) {
    Text(
        name,
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
}
