package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.focusforge.core.BlockReason

@Composable
fun BlockScreen(
    blockedApp: String,
    topic: String?,
    remainingMs: Long?,
    onBackToStudy: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            if (topic != null && remainingMs != null && remainingMs > 0) {
                Text("$blockedApp is blocked while you study", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(24.dp))
                Text(topic, style = MaterialTheme.typography.headlineMedium)
                Text(countdown(remainingMs), style = TimerStyle)
                Spacer(Modifier.height(32.dp))
                Button(onClick = onBackToStudy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Back to Study")
                }
            } else {
                Text("Session complete", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text("Your apps are open again.", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(32.dp))
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
fun DisciplineBlockScreen(
    blockedApp: String,
    reason: BlockReason,
    onGoHome: () -> Unit,
    onOpenFocusForge: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            val isLimit = reason == BlockReason.DAILY_LIMIT
            Text(
                if (isLimit) "$blockedApp has reached today's limit" else "$blockedApp is blocked",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (isLimit) "It opens again after midnight." else "You chose to block it in Discipline Mode.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onGoHome, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Go to home screen")
            }
            TextButton(onOpenFocusForge, Modifier.fillMaxWidth()) { Text("Open FocusForge") }
        }
    }
}
