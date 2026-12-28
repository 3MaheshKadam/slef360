package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.SessionRow

@Composable
fun FocusScreen(model: MainViewModel, onChooseApps: () -> Unit) {
    val session by model.session.collectAsStateWithLifecycle()
    val remaining by model.remainingMs.collectAsStateWithLifecycle()
    val attempts by model.attempts.collectAsStateWithLifecycle()
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        val running = session
        PermissionCards(permissions, sessionRunning = running != null)
        if (running != null) {
            RunningSession(running, remaining ?: 0, attempts)
        } else {
            NewSession(
                blockerReady = permissions.accessibilityOn && permissions.blockerRunning,
                selectedCount = selected?.size,
                onChooseApps = onChooseApps,
                onStart = model::startStrict,
            )
        }
    }
}

@Composable
private fun RunningSession(session: SessionRow, remainingMs: Long, attempts: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(session.topic, style = MaterialTheme.typography.headlineMedium)
        Text(countdown(remainingMs), style = TimerStyle)
        Text(
            "Ends at ${clockTime(System.currentTimeMillis() + remainingMs)}",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "${count(session.blockedPackages.size, "app")} blocked. " +
                "Opened ${count(attempts, "time")} so far.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Strict Mode has no end button. Calls and phone settings still work.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewSession(
    blockerReady: Boolean,
    selectedCount: Int?,
    onChooseApps: () -> Unit,
    onStart: (topic: String, minutes: Int) -> Unit,
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableIntStateOf(15) }
    var confirming by rememberSaveable { mutableStateOf(false) }

    Text("Start a session", style = MaterialTheme.typography.headlineMedium)
    OutlinedTextField(
        value = topic,
        onValueChange = { topic = it.take(80) },
        label = { Text("What will you study?") },
        placeholder = { Text("Hybrid retrieval") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 15, 25, 60).forEach {
            FilterChip(
                selected = minutes == it,
                onClick = { minutes = it },
                label = { Text(if (it == 2) "2 min test" else "$it min") },
            )
        }
    }
    TextButton(onClick = onChooseApps) {
        Text(
            when (selectedCount) {
                null -> "Loading apps"
                0 -> "Choose apps to block"
                else -> "${count(selectedCount, "app")} will be blocked. Change"
            },
        )
    }
    Button(
        onClick = { confirming = true },
        enabled = blockerReady && (selectedCount ?: 0) > 0,
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Text("Start Strict session")
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Block apps for $minutes minutes?") },
            text = { Text("You cannot end a Strict session from this app. Calls and phone settings still work.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onStart(topic, minutes)
                }) { Text("Start session") }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Not now") }
            },
        )
    }
}
