package dev.focusforge.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.SessionStatus

@Composable
fun AppsScreen(model: MainViewModel) {
    val apps by model.apps.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val session by model.session.collectAsStateWithLifecycle()
    val note = if (session == null) "Calls, settings and the home screen can never be blocked, so they are not listed."
    else "A session is running. Changes apply to the next one."

    ListScreen("Apps to block", note) {
        items(apps.orEmpty(), key = { it.packageName }) { app ->
            val checked = app.packageName in selected.orEmpty()
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(checked, role = Role.Checkbox) { model.setBlocked(app.packageName, it) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(app.icon, contentDescription = null, Modifier.size(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge)
                    if (app.isGame) Muted("Game")
                }
                Checkbox(checked, onCheckedChange = null)
            }
        }
    }
}

@Composable
fun UsageScreen(model: MainViewModel) {
    val report by model.usage.collectAsStateWithLifecycle()
    val usage = report
    val note = when {
        usage == null -> "Adding up today's screen time"
        !usage.hasAccess -> "Turn on Usage Access from the Focus tab to see screen time."
        usage.apps.isEmpty() -> "Nothing recorded yet today."
        else -> "${duration(usage.apps.sumOf { it.durationMs })} since midnight"
    }
    ListScreen("Screen time today", note) {
        items(usage?.apps.orEmpty(), key = { it.packageName }) { app ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(duration(app.durationMs))
            }
        }
    }
}

@Composable
fun HistoryScreen(model: MainViewModel, study: StudyViewModel) {
    val history by model.history.collectAsStateWithLifecycle()
    var reviewing by remember { mutableStateOf<FinishedSession?>(null) }
    val note = if (history.isEmpty()) "Finished sessions will appear here."
    else "${count(history.size, "session")}. Tap one to review it."
    ListScreen("History", note) {
        items(history, key = { it.session.id }) { finished ->
            val (session, attempts, review) = finished
            Column(Modifier.fillMaxWidth().clickable { reviewing = finished }.padding(vertical = 12.dp)) {
                Text(session.topic, style = MaterialTheme.typography.bodyLarge)
                val length = duration(session.durationMs)
                val ending = if (session.status == SessionStatus.ENDED_EARLY) ", ended early" else ""
                Muted("${dayAndTime(session.startedAtMs)}, $length$ending")
                Muted(count(attempts, "distraction attempt"))
                if (review != null) {
                    Muted(
                        "Theory ${review.theoryMinutes} min, practice ${review.practiceMinutes} min, " +
                            "confidence ${review.confidence} of 5",
                    )
                }
            }
        }
    }
    reviewing?.let { finished -> ReviewSession(study, finished) { reviewing = null } }
}

@Composable
fun ListScreen(title: String, note: String, content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp)) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Muted(note, Modifier.padding(top = 4.dp, bottom = 12.dp))
        }
        content()
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}
