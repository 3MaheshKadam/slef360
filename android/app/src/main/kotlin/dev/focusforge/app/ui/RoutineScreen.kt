package dev.focusforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
    var confirming by remember { mutableStateOf<RoutineRow?>(null) }
    val routines = loaded ?: return

    /** Asks first when saving would lock the phone's apps this minute. */
    fun save(routine: RoutineRow) {
        if (routine.isOn && routine.mode == StudyMode.STRICT && model.wouldStartNow(routine)) confirming = routine
        else {
            model.save(routine)
            editing = null
        }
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
    } else {
        val note = when {
            routines.isEmpty() -> "A routine starts by itself at its time and puts your phone in its mode."
            else -> model.nextLabel(routines)?.let { "Next: $it" } ?: "Every routine is switched off."
        }
        ListScreen("Routines", note) {
            if (!hasStrictApps && routines.any { it.isOn && it.mode == StudyMode.STRICT }) {
                item {
                    Text(
                        "No apps are ticked in the Apps tab, so Strict routines will not block anything.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            items(routines, key = { it.id }) { routine ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = routine }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(routine.name, style = MaterialTheme.typography.titleMedium)
                        Text("${timeOfDay(routine.startMinute)} to ${timeOfDay(routine.endMinute)}")
                        Muted("${routine.mode.label}, ${describe(routine.days)}")
                    }
                    Switch(
                        routine.isOn,
                        { save(routine.copy(isOn = it)) },
                        Modifier.semantics { contentDescription = "${routine.name} switched on" },
                    )
                }
            }
            item {
                Button(onClick = { editing = RoutineViewModel.newRoutine() }, Modifier.padding(top = 12.dp)) {
                    Text("Add routine")
                }
            }
            if (routines.isEmpty()) {
                item {
                    TextButton(onClick = model::addPlannedDay) { Text("Add the study day from my plan") }
                    RoutineViewModel.PLANNED_DAY.forEach {
                        Muted("${timeOfDay(it.startMinute)} to ${timeOfDay(it.endMinute)}, ${it.name}, Strict")
                    }
                }
            }
        }
    }

    confirming?.let { routine ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text("Start now?") },
            text = {
                Text(
                    "It is already time for ${routine.name}. Strict Mode starts now and runs until " +
                        "${timeOfDay(routine.endMinute)}. You cannot end it from this app.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    model.save(routine)
                    confirming = null
                    editing = null
                }) { Text("Start now") }
            },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text("Not now") } },
        )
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
    BackHandler(onBack = onClose)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (isNew) "New routine" else "Edit routine", style = MaterialTheme.typography.headlineMedium)
        Field("Name", draft.name, singleLine = true) { draft = draft.copy(name = it.take(80), topicId = null) }
        if (tracks.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tracks.forEach { (track, _) ->
                    FilterChip(
                        draft.name == track.name,
                        { draft = draft.copy(name = track.name, topicId = null) },
                        { Text(track.name) },
                    )
                }
            }
        }
        if (tracks.any { it.topics.isNotEmpty() }) {
            TextButton(onClick = { choosingTopic = true }) { Text("Choose from your topics") }
        }

        Text("Days", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { day ->
                val included = day in draft.days
                FilterChip(included, { draft = draft.withDay(day, !included) }, { Text(day.short()) })
            }
        }

        Text("Time", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TimeButton("Starts", draft.startMinute) { draft = draft.copy(startMinute = it) }
            TimeButton("Ends", draft.endMinute) { draft = draft.copy(endMinute = it) }
        }
        if (draft.endMinute == draft.startMinute) {
            Text("Choose an end that differs from the start.", color = MaterialTheme.colorScheme.error)
        } else {
            val minutes = (draft.endMinute - draft.startMinute).mod(24 * 60)
            val nextDay = if (draft.endMinute < draft.startMinute) ", ending the next day" else ""
            Muted(duration(minutes * 60_000L) + nextDay)
        }

        Text("Mode", style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            StudyMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = draft.mode == mode,
                    onClick = { draft = draft.copy(mode = mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, StudyMode.entries.size),
                    icon = {},
                ) { Text(mode.label, maxLines = 1) }
            }
        }
        Muted(
            when (draft.mode) {
                StudyMode.NORMAL -> "Times your study and blocks nothing."
                StudyMode.DISCIPLINE -> "Uses each app's Discipline rule. You can end it early."
                StudyMode.STRICT -> "Blocks every ticked app until the end. You cannot end it early."
            },
        )

        Button(
            onClick = { onSave(draft) },
            enabled = draft.name.isNotBlank() && draft.dayBits != 0 && draft.startMinute != draft.endMinute,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Save routine") }
        Row {
            TextButton(onClick = onClose) { Text("Cancel") }
            if (!isNew) DeleteButton("Delete routine", onDelete)
        }
    }

    if (choosingTopic) {
        TopicPicker(
            tracks,
            onPick = { draft = draft.copy(name = it.name, topicId = it.id); choosingTopic = false },
            onDismiss = { choosingTopic = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(label: String, minute: Int, onChange: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { picking = true }) { Text("$label ${timeOfDay(minute)}") }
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
