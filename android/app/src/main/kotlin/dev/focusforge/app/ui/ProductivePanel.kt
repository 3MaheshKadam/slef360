package dev.focusforge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.focusforge.app.R
import dev.focusforge.core.Periods
import dev.focusforge.core.TimeKind
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class Span(val label: String) { TODAY("Today"), WEEK("Week"), MONTH("Month") }

/** The time that counts, against the goal, and what it went into. */
@Composable
fun ProductivePanel(focus: FocusTime, today: Long, onOpenSessions: () -> Unit) {
    var span by rememberSaveable { mutableStateOf(Span.TODAY) }
    val days = when (span) {
        Span.TODAY -> today..today
        Span.WEEK -> Periods.week(today)
        Span.MONTH -> Periods.month(today)
    }
    val log = focus.log
    val productive = log.productive(days)
    val goal = log.goalSoFar(days, focus.dailyTargetMs, today)
    Section(null) {
        Segments(Span.entries, span, { it.label }) { span = it }
        Column {
            Text(shortDuration(productive), style = MaterialTheme.typography.displayLarge)
            Muted(
                when (span) {
                    Span.TODAY -> "productive, of your ${duration(goal)} goal"
                    Span.WEEK -> "productive, of ${duration(goal)} so far this week"
                    Span.MONTH -> "productive, of ${duration(goal)} so far this month"
                },
            )
        }
        ShareBar(productive / goal.toFloat(), MaterialTheme.colorScheme.primary)
        TimeKind.entries.filter { it.isProductive && log.of(it, days) > 0 }.forEach { kind ->
            KindLine(kind, log.of(kind, days), productive)
        }
        Column {
            Line("Quiet time", shortDuration(log.of(TimeKind.QUIET, days)))
            listOf(TimeKind.WASTED, TimeKind.OFFICE).filter { log.of(it, days) > 0 }.forEach {
                Line("${it.label}, not counted", shortDuration(log.of(it, days)))
            }
            val unsplit = log.unsplit(days)
            if (unsplit >= 60_000) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OpenRow("${duration(unsplit)} not split yet", "Counts once you say where it went", onClick = onOpenSessions)
            }
        }
    }
}

@Composable
private fun KindLine(kind: TimeKind, ms: Long, ofMs: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(kind.label, Modifier.weight(1f))
            Text(shortDuration(ms), style = MaterialTheme.typography.titleSmall)
        }
        ShareBar(ms / ofMs.toFloat(), MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Line(name: String, value: String) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.padding(vertical = 14.dp)) {
        Text(name, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

/** Productive hours and applications for each of the last 26 weeks. Tapping a week shows its figures. */
@Composable
fun HalfYearPanel(focus: FocusTime, today: Long, modifier: Modifier) {
    val weeks = Periods.halfYear(today)
    var picked by rememberSaveable(today) { mutableIntStateOf(weeks.lastIndex) }
    val hours = weeks.map(focus.log::productive)
    val sent = weeks.map(focus::applications)
    Section("Last 6 months", modifier) {
        Column {
            Text(if (picked == weeks.lastIndex) "This week" else dayRange(weeks[picked]), style = MaterialTheme.typography.titleMedium)
            Muted("${shortDuration(hours[picked])} productive, ${count(sent[picked], "application")} sent")
        }
        val top = maxOf(hours.max(), 60_000L).toFloat()
        val topSent = maxOf(sent.max(), 1).toFloat()
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) {
            weeks.forEachIndexed { index, week ->
                val isPicked = index == picked
                Column(
                    Modifier.weight(1f).selectable(isPicked) { picked = index }.semantics {
                        contentDescription = "${dayRange(week)}, ${shortDuration(hours[index])} productive, " +
                            "${count(sent[index], "application")} sent"
                    },
                    Arrangement.spacedBy(8.dp),
                ) {
                    Bar(hours[index] / top, 120, if (isPicked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
                    Bar(sent[index] / topSent, 40, if (isPicked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
                }
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.SpaceBetween) {
            // One name for about every five weeks, below the week it stands for.
            weeks.filterIndexed { index, _ -> index % 5 == 0 }.forEach {
                Muted(DateTimeFormatter.ofPattern("MMM").format(LocalDate.ofEpochDay(it.first)))
            }
        }
        Muted("Top: productive time. Below: applications sent.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val all = weeks.first().first..today
            Figure(shortDuration(focus.log.productive(all)), "productive", Modifier.weight(1f))
            Figure("${focus.applications(all)}", "applications sent", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Bar(share: Float, heightDp: Int, color: Color) {
    Box(
        Modifier.fillMaxWidth().height(heightDp.dp).background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(3.dp)),
        Alignment.BottomCenter,
    ) {
        if (share > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(share).background(color, RoundedCornerShape(3.dp)))
    }
}

/** A count the user keeps by hand. It has nothing to do with the time spent on applying. */
@Composable
fun ApplicationsPanel(focus: FocusTime, today: Long, onAdd: () -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val now = focus.applications(today..today)
    Section("Applications sent", modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$now today", style = MaterialTheme.typography.headlineSmall)
                Muted("${focus.applications(Periods.week(today))} this week, ${focus.applications(Periods.month(today))} this month")
            }
            IconButton(onRemove, enabled = now > 0) { Icon(painterResource(R.drawable.ic_remove), "Remove one") }
            Choice("+1", selected = true, sidePadding = 24.dp, onClick = onAdd)
        }
    }
}
