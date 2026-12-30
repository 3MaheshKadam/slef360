package dev.focusforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.TrackWithTopics
import dev.focusforge.core.StudyMode
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RoutineScreen(model: RoutineViewModel, tracks: List<TrackWithTopics>, hasStrictApps: Boolean) {
    val loaded by model.routines.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<RoutineRow?>(null) }
    val routines = loaded ?: return

    fun save(routine: RoutineRow) {
        model.save(routine)
        editing = null
    }

    val open = editing
    if (open != null) {
        RoutineEditor(
            routine = open,
            isNew = routines.none { it.id == open.id },
            tracks = tracks,
            onSave = ::save,
            onDelete = { model.delete(open); editing = null },
            onClose = { editing = null },
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        val note = if (routines.isEmpty()) "Sessions that start by themselves"
        else model.nextLabel(routines)?.let { "Next: $it" } ?: "All switched off"
        ListScreen("Routines", note, Modifier.weight(1f)) {
            if (!hasStrictApps && routines.any { it.isOn && it.mode == StudyMode.STRICT }) {
                item {
                    Panel(Modifier.padding(bottom = 20.dp), MaterialTheme.colorScheme.errorContainer) {
                        Text("Strict has no apps to block. Choose some under Profile, Apps.")
                    }
                }
            }
            item { DayStrip(routines.ifEmpty { RoutineViewModel.PLANNED_DAY }, Modifier.padding(bottom = 12.dp)) }
            if (routines.isEmpty()) {
                item { Text("The day from your plan", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.titleLarge) }
                lines(RoutineViewModel.PLANNED_DAY, key = { it.name }) { RoutineLine(it) }
                item { InlineAction("Add a routine of my own") { editing = RoutineViewModel.newRoutine() } }
            }
            lines(routines, key = { it.id }) { routine ->
                RoutineLine(routine, Modifier.clickable { editing = routine }) {
                    Switch(
                        routine.isOn,
                        { save(routine.copy(isOn = it)) },
                        Modifier.semantics { contentDescription = "${routine.name} switched on" },
                    )
                }
            }
        }
        val button = Modifier.padding(horizontal = Edge, vertical = 12.dp)
        if (routines.isEmpty()) MainButton("Use this day", button, onClick = model::addPlannedDay)
        else MainButton("Add routine", button) { editing = RoutineViewModel.newRoutine() }
    }
}

@Composable
private fun RoutineLine(routine: RoutineRow, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(76.dp)) {
            Text(
                timeOfDay(routine.startMinute),
                style = MaterialTheme.typography.titleMedium,
                color = if (routine.isOn) colors.onSurface else colors.onSurfaceVariant,
            )
            Muted(timeOfDay(routine.endMinute))
        }
        Column(Modifier.weight(1f)) {
            Text(
                routine.name,
                style = MaterialTheme.typography.titleMedium,
                color = if (routine.isOn) colors.onSurface else colors.onSurfaceVariant,
            )
            Muted("${routine.mode.label}, ${describe(routine.days)}")
        }
        end()
    }
}

@Composable
private fun RoutineEditor(
    routine: RoutineRow,
    isNew: Boolean,
    tracks: List<TrackWithTopics>,
    onSave: (RoutineRow) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var draft by remember(routine.id) { mutableStateOf(routine) }
    var choosingTopic by remember { mutableStateOf(false) }

    EditorPage(
        title = if (isNew) "New routine" else "Edit routine",
        saveLabel = "Save routine",
        canSave = draft.name.isNotBlank() && draft.dayBits != 0 && draft.startMinute != draft.endMinute,
        onSave = { onSave(draft) },
        onClose = onClose,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeButton("Starts", draft.startMinute) { draft = draft.copy(startMinute = it) }
            if (draft.endMinute != draft.startMinute) {
                Muted(duration((draft.endMinute - draft.startMinute).mod(24 * 60) * 60_000L))
            }
            TimeButton(if (draft.endMinute < draft.startMinute) "Ends next day" else "Ends", draft.endMinute) {
                draft = draft.copy(endMinute = it)
            }
        }
        if (draft.endMinute == draft.startMinute) {
            Text("Choose an end that differs from the start", color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DayOfWeek.entries.forEach { day ->
                val included = day in draft.days
                Choice(
                    day.initial(), included,
                    Modifier.weight(1f).semantics { contentDescription = day.short() },
                ) { draft = draft.withDay(day, !included) }
            }
        }
        Section("What you study", Modifier.padding(top = 12.dp)) {
            Field("Name", draft.name, singleLine = true) { draft = draft.copy(name = it.take(80), topicId = null) }
            if (tracks.isNotEmpty()) {
                Pills(tracks.map { it.track.name }, { it == draft.name }, { it }) { draft = draft.copy(name = it, topicId = null) }
            }
            if (tracks.any { it.topics.isNotEmpty() }) {
                InlineAction("Choose from your topics") { choosingTopic = true }
            }
        }
        Section("Mode", Modifier.padding(top = 12.dp)) {
            ModeTabs(draft.mode) { draft = draft.copy(mode = it) }
            Muted(draft.mode.summary)
        }
        if (!isNew) DeleteButton("Delete routine", onDelete)
    }

    if (choosingTopic) {
        TopicSheet(
            current = "",
            recent = emptyList(),
            tracks = tracks,
            onPick = { draft = draft.copy(name = it.name, topicId = it.id); choosingTopic = false },
            onDismiss = { choosingTopic = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(label: String, minute: Int, onChange: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { picking = true }.padding(vertical = 8.dp)) {
        Muted(label)
        Text(timeOfDay(minute), style = FigureStyle, maxLines = 1)
    }
    if (!picking) return
    val state = rememberTimePickerState(minute / 60, minute % 60)
    AlertDialog(
        onDismissRequest = { picking = false },
        title = { Text(label) },
        text = { TimePicker(state, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = { onChange(state.hour * 60 + state.minute); picking = false }) { Text("Set") }
        },
        dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
    )
}

private fun DayOfWeek.short() = getDisplayName(TextStyle.SHORT, Locale.getDefault())

private fun describe(days: Set<DayOfWeek>): String {
    val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    return when {
        days.size == 7 -> "every day"
        days == weekend -> "weekends"
        days.size == 5 && days.none { it in weekend } -> "weekdays"
        else -> days.sorted().joinToString { it.short() }
    }
}

private fun DayOfWeek.initial() = getDisplayName(TextStyle.NARROW, Locale.getDefault())
