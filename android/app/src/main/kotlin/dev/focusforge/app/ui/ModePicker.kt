package dev.focusforge.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.focusforge.core.StudyMode

val StudyMode.label: String
    get() = when (this) {
        StudyMode.NORMAL -> "Normal"
        StudyMode.DISCIPLINE -> "Discipline"
        StudyMode.STRICT -> "Strict"
    }

@Composable
fun ModePicker(mode: StudyMode, onChange: (StudyMode) -> Unit) {
    Column(Modifier.animateContentSize(), Arrangement.spacedBy(8.dp)) {
        Text("Mode", style = MaterialTheme.typography.titleLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            StudyMode.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == mode,
                    onClick = { onChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, StudyMode.entries.size),
                    icon = {},
                ) { Text(option.label, maxLines = 1) }
            }
        }
        Muted(
            when (mode) {
                StudyMode.NORMAL -> "On now. Every app opens, and screen time is still counted."
                StudyMode.DISCIPLINE ->
                    "On now, until you change it. Reels and Shorts are blocked, and ticked games have a daily " +
                        "limit. Messages and normal videos stay open."
                StudyMode.STRICT ->
                    "Starts when you press Start. Every ticked app is blocked until the timer ends, " +
                        "and you cannot stop it from this app."
            },
        )
    }
}
