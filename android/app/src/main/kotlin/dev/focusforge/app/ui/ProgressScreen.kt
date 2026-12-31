package dev.focusforge.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.R
import dev.focusforge.core.AppKind
import dev.focusforge.core.Badge
import dev.focusforge.core.BadgeKind
import dev.focusforge.core.Badges
import dev.focusforge.core.DailyUsage
import dev.focusforge.core.WeekReport

private const val TOP_APPS = 5

@Composable
fun ProgressScreen(model: ProgressViewModel, onOpenSessions: () -> Unit) {
    val screenTime by model.screenTime.collectAsStateWithLifecycle()
    val focus by model.focus.collectAsStateWithLifecycle()
    var report by remember { mutableStateOf<WeekReport?>(null) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val usage = screenTime ?: return
    val studied = focus ?: return
    val space = Modifier.padding(top = 40.dp)

    ListScreen("Progress", null) {
        item { ProductivePanel(studied, usage.today, onOpenSessions) }
        item { FocusPanel(studied, usage.today, space) }
        item { ApplicationsPanel(studied, usage.today, model::addApplication, model::removeApplication, space) }
        item { HalfYearPanel(studied, usage.today, space) }
        item {
            Column(Modifier.padding(top = 24.dp)) {
                OpenRow("Past sessions", "Split or correct them", onClick = onOpenSessions)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OpenRow("Share a report", "PDF of a week or month") { sharing = true }
            }
        }
        item {
            Column(space) { if (usage.hasAccess) ScreenTimePanel(usage, model::setKind) else NoAccessPanel() }
        }
        item { BeforeAndSince(usage, space) }
        item { BadgePanel(studied.badges, space) }
        if (usage.weeks.isNotEmpty()) {
            item { Text("Weekly reports", space, style = MaterialTheme.typography.titleLarge) }
            lines(usage.weeks, key = { it.days.first }) { week ->
                OpenRow(dayRange(week.days), "${shortDuration(week.usage.totalMs)} a day") { report = week }
            }
        }
    }
    if (sharing) ReportSheet(studied, usage.today) { sharing = false }
    report?.let { WeekReportDialog(it, usage, studied) { report = null } }
}

@Composable
private fun NoAccessPanel() {
    Section("Screen time is off") {
        Text("Allow it on the Focus tab.")
    }
}

@Composable
private fun ScreenTimePanel(usage: ScreenTime, onSetKind: (String, AppKind) -> Unit) {
    var picked by rememberSaveable(usage.today) { mutableStateOf(usage.today) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = usage.log.on(picked)
    Section(if (picked == usage.today) "Screen time today" else day(picked), Modifier.animateContentSize()) {
        UsageRing(shown, caption = "screen time")
        val bars = (usage.today - 6..usage.today).map { day ->
            val on = usage.log.on(day)
            DayBar(
                day,
                AppKind.entries.map { it.color to (on?.of(it) ?: 0L) },
                if (on == null) "not recorded" else "${shortDuration(on.totalMs)} of screen time",
            )
        }
        DayBars(bars, picked, onSelect = { picked = it })
        if (shown != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Top apps", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Muted("Tap to change group")
            }
            val apps = shown.perApp.entries.filter { it.value >= 60_000 }.sortedByDescending { it.value }
            val longest = apps.firstOrNull()?.value ?: 1L
            (if (showAll) apps else apps.take(TOP_APPS)).forEach { (name, ms) ->
                AppBar(usage.looks.getValue(name), ms, longest, usage.kindOf(name)) { sorting = name }
            }
            if (apps.size > TOP_APPS) {
                InlineAction(if (showAll) "Show fewer" else "Show all ${apps.size} apps") { showAll = !showAll }
            }
        }
    }
    sorting?.let { name ->
        KindDialog(
            usage.looks.getValue(name).label,
            usage.kindOf(name),
            onPick = { onSetKind(name, it); sorting = null },
            onDismiss = { sorting = null },
        )
    }
}

@Composable
private fun AppBar(look: AppLook, ms: Long, longestMs: Long, kind: AppKind, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(look)
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Row {
                Text(look.label, Modifier.weight(1f), maxLines = 1)
                Text(duration(ms), style = MaterialTheme.typography.titleSmall)
            }
            ShareBar(ms / longestMs.toFloat(), kind.color, Modifier.semantics { contentDescription = kind.label })
        }
    }
}

@Composable
fun AppIcon(look: AppLook) {
    Box(Modifier.size(36.dp)) { look.icon?.let { Image(it, contentDescription = null, Modifier.fillMaxSize()) } }
}

@Composable
private fun KindDialog(app: String, current: AppKind, onPick: (AppKind) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What is $app for you?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppKind.entries.forEach { kind ->
                    Choice(
                        if (kind == AppKind.OTHER) "Neither" else kind.label,
                        kind == current,
                        Modifier.fillMaxWidth(),
                    ) { onPick(kind) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FocusPanel(focus: FocusTime, today: Long, modifier: Modifier) {
    val week = today - 6..today
    Section("Last 7 days", modifier) {
        FocusBars(focus, week)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(shortDuration(focus.log.productive(week)), "productive", Modifier.weight(1.9f))
            Figure(count(focus.streak, "day"), "goal streak", Modifier.weight(1f))
            Figure("${focus.stoppedByDay.filterKeys { it in week }.values.sum()}", "blocked", Modifier.weight(1f))
        }
    }
}

@Composable
fun FocusBars(focus: FocusTime, days: LongRange) {
    val color = MaterialTheme.colorScheme.primary
    DayBars(
        days.map { DayBar(it, listOf(color to focus.log.productive(it..it)), "${shortDuration(focus.log.productive(it..it))} productive") },
        selected = null,
        goal = focus.dailyTargetMs,
    )
    Muted("Dashed line: your goal, ${duration(focus.dailyTargetMs)} a day")
}

@Composable
fun Figure(value: String, name: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Muted(name)
    }
}

@Composable
private fun BeforeAndSince(usage: ScreenTime, modifier: Modifier) {
    val before = usage.before ?: return
    val since = usage.since
    if (since == null) {
        Section("Before FocusForge", modifier) {
            Figure(shortDuration(before.of(AppKind.DISTRACTING)), "a day on distracting apps, comparison after 3 full days")
        }
    } else {
        Section(savedText(before, since), modifier) { BeforeAfterBars(before, since, "Since then") }
    }
}

@Composable
fun BeforeAfterBars(before: DailyUsage, after: DailyUsage, afterName: String) = CompareBars(
    "Before FocusForge" to before.of(AppKind.DISTRACTING),
    afterName to after.of(AppKind.DISTRACTING),
    AppKind.DISTRACTING.color,
)

fun savedText(before: DailyUsage, after: DailyUsage): String {
    val saved = before.of(AppKind.DISTRACTING) - after.of(AppKind.DISTRACTING)
    return when {
        saved >= 60_000 -> "You save ${duration(saved)} a day on distracting apps"
        saved <= -60_000 -> "${duration(-saved)} more a day on distracting apps than before"
        else -> "About the same time on distracting apps as before"
    }
}

@Composable
private fun BadgePanel(badges: List<Badge>, modifier: Modifier) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    Section(null, modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Badges", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show next" else "View all") }
        }
        (if (showAll) badges else Badges.next(badges)).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { BadgeMedal(it, Modifier.weight(1f)) }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** A ring that fills up on the way to the goal, and a solid medal once it is earned. */
@Composable
private fun BadgeMedal(badge: Badge, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val name = when (badge.kind) {
        BadgeKind.FOCUS_HOURS -> if (badge.goal == 1) "productive hour" else "productive hours"
        BadgeKind.STREAK_DAYS -> "days in a row"
        BadgeKind.SESSIONS -> "full sessions"
    }
    val state = if (badge.isEarned) "Earned" else "${(badge.share * 100).toInt()}% there"
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(76.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val width = 6.dp.toPx()
                val topLeft = Offset(width / 2, width / 2)
                val arc = Size(size.width - width, size.height - width)
                if (badge.isEarned) drawCircle(colors.primary)
                else {
                    drawArc(colors.surfaceContainer, 0f, 360f, false, topLeft, arc, style = Stroke(width))
                    if (badge.share > 0f) {
                        drawArc(colors.primary, -90f, badge.share * 360f, false, topLeft, arc, style = Stroke(width, cap = StrokeCap.Round))
                    }
                }
            }
            Text(
                "${badge.goal}",
                style = MaterialTheme.typography.headlineSmall,
                color = if (badge.isEarned) colors.onPrimary else colors.onSurface,
            )
        }
        Text(name, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        Muted(state)
    }
}

/** A row in a grouped list that opens something. */
@Composable
fun OpenRow(title: String, note: String, icon: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Muted(note)
        }
        OpenIcon()
    }
}

@Composable
private fun OpenIcon() = Icon(
    painterResource(R.drawable.ic_open), contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline,
)
