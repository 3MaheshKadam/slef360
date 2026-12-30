package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
    isBreak: Boolean,
    onBackToStudy: () -> Unit,
    onDone: () -> Unit,
) {
    SessionTheme(isInSession = true) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
        ) {
            if (!isBreak && topic != null && remainingMs != null && remainingMs > 0) {
                Spacer(Modifier.weight(1f))
                Text("$blockedApp is blocked", style = MaterialTheme.typography.bodyLarge)
                Text(topic, style = MaterialTheme.typography.displaySmall)
                Text(countdown(remainingMs), Modifier.padding(top = 24.dp), style = TimerStyle)
                Text("until you can open it", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.weight(1f))
                MainButton("Back to Study", onClick = onBackToStudy)
            } else {
                Spacer(Modifier.weight(1f))
                Text(if (isBreak) "Break time" else "Session complete", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.weight(1f))
                MainButton("Close", onClick = onDone)
            }
        }
    } }
}

@Composable
fun DisciplineBlockScreen(
    blockedApp: String,
    reason: BlockReason,
    onGoHome: () -> Unit,
    onOpenFocusForge: () -> Unit,
) {
    SessionTheme(isInSession = true) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
        ) {
            Spacer(Modifier.weight(1f))
            val isLimit = reason == BlockReason.DAILY_LIMIT
            Text(
                if (isLimit) "$blockedApp has reached today's limit" else "$blockedApp is blocked",
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(8.dp))
            if (isLimit) Text("Opens again after midnight", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            MainButton("Go to home screen", onClick = onGoHome)
            TextButton(onOpenFocusForge, Modifier.fillMaxWidth()) { Text("Open FocusForge") }
        }
    } }
}
