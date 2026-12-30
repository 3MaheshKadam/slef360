package dev.focusforge.app.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.focusforge.app.R
import dev.focusforge.app.ui.Muted
import dev.focusforge.app.ui.Panel

@Composable
fun VoicePanel(state: VoiceState, onAgain: () -> Unit, onAllow: () -> Unit, onClose: () -> Unit) {
    // Tapping beside the panel closes it, like any sheet.
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
        Alignment.BottomCenter,
    ) {
        Panel(
            Modifier.safeDrawingPadding().padding(16.dp)
                .clickable(remember { MutableInteractionSource() }, null) {},
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            when (state) {
                is VoiceState.Listening -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_mic), null, tint = MaterialTheme.colorScheme.primary)
                        Said(state.heard.ifEmpty { "Listening" })
                    }
                    if (state.heard.isEmpty()) Muted(EXAMPLES)
                }
                is VoiceState.StartingSoon -> {
                    Said(state.text)
                    Button(onClose, Modifier.fillMaxWidth()) { Text("Cancel, starts in ${state.seconds}") }
                }
                is VoiceState.Answered -> Said(state.text)
                is VoiceState.Failed -> {
                    Said(state.text)
                    if (!state.needsPermission) Muted(EXAMPLES)
                    Column(Modifier.fillMaxWidth()) {
                        if (state.needsPermission) Button(onAllow, Modifier.fillMaxWidth()) { Text("Open settings") }
                        else Button(onAgain, Modifier.fillMaxWidth()) { Text("Try again") }
                        TextButton(onClose, Modifier.fillMaxWidth()) { Text("Close") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Said(text: String) = Text(
    text,
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    style = MaterialTheme.typography.titleLarge,
)

private const val EXAMPLES = "\u201cStart Strict for 25 minutes, topic RAG\u201d\n\u201cHow much time is left?\u201d"
