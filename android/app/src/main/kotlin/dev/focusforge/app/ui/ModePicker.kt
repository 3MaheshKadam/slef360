package dev.focusforge.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.focusforge.core.StudyMode

val StudyMode.label: String
    get() = when (this) {
        StudyMode.NORMAL -> "Normal"
        StudyMode.DISCIPLINE -> "Discipline"
        StudyMode.STRICT -> "Strict"
    }

val StudyMode.summary: String
    get() = when (this) {
        StudyMode.NORMAL -> "Blocks nothing"
        StudyMode.DISCIPLINE -> "Blocks Reels and Shorts, limits games"
        StudyMode.STRICT -> "Blocks every ticked app"
    }

/** Only a choice. Nothing is blocked before a session starts. */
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
        Muted(mode.summary)
    }
}

/** The mode in one row. What it does shows right below, as the apps it acts on. */
@Composable
fun ModeTabs(mode: StudyMode, modifier: Modifier = Modifier, onChange: (StudyMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().background(colors.surfaceContainer, CircleShape).padding(4.dp).selectableGroup()) {
        StudyMode.entries.forEach { option ->
            val isChosen = option == mode
            val ground by animateColorAsState(if (isChosen) colors.onSurface else Color.Transparent, label = "mode")
            Box(
                Modifier.weight(1f).height(44.dp).clip(CircleShape).background(ground)
                    .selectable(isChosen, role = Role.Tab) { onChange(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isChosen) colors.surface else colors.onSurfaceVariant,
                )
            }
        }
    }
}
