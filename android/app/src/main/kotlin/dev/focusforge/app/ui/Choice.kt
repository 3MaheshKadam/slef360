package dev.focusforge.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One of a few options. The chosen one is filled with ink, here and in [Segments]. */
@Composable
fun Choice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    ground: Color = MaterialTheme.colorScheme.surfaceContainer,
    sidePadding: Dp = 0.dp,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) colors.onSurface else ground, label = "choice")
    Box(
        modifier.clip(CircleShape).background(fill).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = sidePadding),
        Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.surface else colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** A row of [Choice]s of equal width. */
@Composable
fun <T> Choices(options: List<T>, chosen: T, label: (T) -> String, onChoose: (T) -> Unit) {
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        options.forEach { Choice(label(it), it == chosen, Modifier.weight(1f)) { onChoose(it) } }
    }
}

/** Choices whose names differ in length. They wrap to the next line. */
@Composable
fun <T> Pills(options: List<T>, isChosen: (T) -> Boolean, label: (T) -> String, onChoose: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { Choice(label(it), isChosen(it), sidePadding = 16.dp) { onChoose(it) } }
    }
}

/** Switches between views of one thing. */
@Composable
fun <T> Segments(options: List<T>, chosen: T, label: (T) -> String, modifier: Modifier = Modifier, onChoose: (T) -> Unit) {
    Row(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, CircleShape).padding(4.dp).selectableGroup(),
    ) {
        options.forEach { Choice(label(it), it == chosen, Modifier.weight(1f), Color.Transparent) { onChoose(it) } }
    }
}
