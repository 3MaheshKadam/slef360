package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import dev.focusforge.app.data.isUnsplit
import dev.focusforge.app.data.split
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.core.StudyMode

@Composable
fun HistoryScreen(model: MainViewModel, study: StudyViewModel) {
    val history by model.history.collectAsStateWithLifecycle()
    var reviewing by remember { mutableStateOf<FinishedSession?>(null) }
    val note = if (history.isEmpty()) "None yet"
    else count(history.size, "session")
    ListScreen(null, note) {
        lines(history, key = { it.session.id }) { finished ->
            val (session, attempts, _, review) = finished
            Column(Modifier.fillMaxWidth().clickable { reviewing = finished }.padding(vertical = 14.dp)) {
                Text(session.topic, style = MaterialTheme.typography.titleMedium)
                val length = duration(session.durationMs)
                val ending = when (session.status) {
                    SessionStatus.ENDED_EARLY -> ", ended early"
                    SessionStatus.REPLACED -> ", replaced by a stricter routine"
                    else -> ""
                }
                Muted("${dayAndTime(session.startedAtMs)}, $length$ending")
                if (attempts > 0) Muted(count(attempts, "distraction attempt"))
                if (session.mode != StudyMode.NORMAL && finished.pausedMs > 0) {
                    Muted("Blocker off for ${duration(finished.pausedMs)}")
                }
                val split = finished.split
                if (finished.isUnsplit) {
                    Text("Not split yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                } else if (split.minutes.isNotEmpty()) {
                    val left = if (split.leftMinutes > 0) ", ${duration(split.leftMinutes * 60_000L)} not split" else ""
                    Muted(split.minutes.entries.sortedBy { it.key }.joinToString { (kind, spent) -> "${kind.label} ${duration(spent * 60_000L)}" } + left)
                }
                if (review != null) {
                    val older = if (review.theoryMinutes + review.practiceMinutes == 0) ""
                    else "Theory ${review.theoryMinutes} min, practice ${review.practiceMinutes} min, "
                    Muted("${older}confidence ${review.confidence} of 5".replaceFirstChar { it.uppercase() })
                }
            }
        }
    }
    reviewing?.let { finished -> SplitSession(study, finished) { reviewing = null } }
}

/** Pages below another one have their title in the [BackBar]. */
@Composable
fun ListScreen(title: String?, note: String?, modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Edge, vertical = 16.dp)) {
        if (title != null || note != null) {
            item {
                Column(Modifier.padding(bottom = 20.dp)) {
                    title?.let { Text(it, style = MaterialTheme.typography.displaySmall) }
                    note?.let { Muted(it, Modifier.padding(top = 2.dp)) }
                }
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
