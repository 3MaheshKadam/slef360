package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.SessionStatus

@Composable
fun UsageScreen(model: MainViewModel) {
    val report by model.usage.collectAsStateWithLifecycle()
    val usage = report
    val note = when {
        usage == null -> "Adding up today's screen time"
        !usage.hasAccess -> "Allow screen time on the Focus tab to see it here."
        usage.apps.isEmpty() -> "Nothing recorded yet today."
        else -> "${duration(usage.apps.sumOf { it.durationMs })} since midnight"
    }
    ListScreen("Screen time today", note) {
        groupedItems(usage?.apps.orEmpty(), key = { it.packageName }) { app ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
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
        groupedItems(history, key = { it.session.id }) { finished ->
            val (session, attempts, review) = finished
            Column(Modifier.fillMaxWidth().clickable { reviewing = finished }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(session.topic, style = MaterialTheme.typography.bodyLarge)
                val length = duration(session.durationMs)
                val ending = when (session.status) {
                    SessionStatus.ENDED_EARLY -> ", ended early"
                    SessionStatus.REPLACED -> ", a stricter routine took over"
                    else -> ""
                }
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)) {
        item {
            Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Muted(note, Modifier.padding(top = 4.dp))
            }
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
