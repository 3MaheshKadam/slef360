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
import androidx.compose.ui.text.font.FontWeight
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
    val usage = screenTime ?: return
    val studied = focus ?: return
    val space = Modifier.padding(bottom = 16.dp)

    ListScreen("Progress", "${shortDuration(studied.byDay[usage.today] ?: 0L)} of focus today") {
        item { if (usage.hasAccess) ScreenTimePanel(usage, model::setKind) else NoAccessPanel() }
        item { FocusPanel(studied, usage.today, Modifier.padding(top = 16.dp)) }
        item { BeforeAndSince(usage, Modifier.padding(top = 16.dp)) }
        item { BadgePanel(studied.badges, Modifier.padding(vertical = 16.dp)) }
        if (usage.weeks.isNotEmpty()) {
            item { Text("Weekly reports", space.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.titleLarge) }
            groupedItems(usage.weeks, key = { it.days.first }) { week ->
                OpenRow(dayRange(week.days), "${shortDuration(week.usage.totalMs)} a day") { report = week }
            }
        }
        item {
            Panel(Modifier.padding(top = 16.dp).clickable(onClick = onOpenSessions)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Past sessions", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    OpenIcon()
                }
            }
        }
    }
    report?.let { WeekReportDialog(it, usage, studied) { report = null } }
}

@Composable
private fun NoAccessPanel() {
    Panel {
        Text("Screen time is off", style = MaterialTheme.typography.titleLarge)
        Text("Allow it on the Focus tab. Your last few days appear here straight away.")
    }
}

@Composable
private fun ScreenTimePanel(usage: ScreenTime, onSetKind: (String, AppKind) -> Unit) {
    var picked by rememberSaveable(usage.today) { mutableStateOf(usage.today) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = usage.log.on(picked)
    Panel(Modifier.animateContentSize()) {
        Text(if (picked == usage.today) "Screen time today" else day(picked), style = MaterialTheme.typography.titleLarge)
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
            Text("Top apps", style = MaterialTheme.typography.titleMedium)
            val apps = shown.perApp.entries.filter { it.value >= 60_000 }.sortedByDescending { it.value }
            val longest = apps.firstOrNull()?.value ?: 1L
            (if (showAll) apps else apps.take(TOP_APPS)).forEach { (name, ms) ->
                AppBar(usage.looks.getValue(name), ms, longest, usage.kindOf(name)) { sorting = name }
            }
            if (apps.size > TOP_APPS) {
                InlineAction(if (showAll) "Show fewer" else "Show all ${apps.size} apps") { showAll = !showAll }
            }
            Muted("Tap an app to call it productive or distracting.")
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
    Panel(modifier) {
        Text("Focus time", style = MaterialTheme.typography.titleLarge)
        FocusBars(focus, week)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(shortDuration(focus.during(week)), "last 7 days", Modifier.weight(1f))
            Figure(count(focus.streak, "day"), "goal streak", Modifier.weight(1f))
            Figure("${focus.stoppedByDay.filterKeys { it in week }.values.sum()}", "distractions stopped", Modifier.weight(1f))
        }
    }
}

@Composable
fun FocusBars(focus: FocusTime, days: LongRange) {
    val color = MaterialTheme.colorScheme.primary
    DayBars(
        days.map { DayBar(it, listOf(color to (focus.byDay[it] ?: 0L)), "${shortDuration(focus.byDay[it] ?: 0L)} of focus") },
        selected = null,
        goal = focus.dailyTargetMs,
    )
    Muted("The dashed line is your goal of ${duration(focus.dailyTargetMs)} a day.")
}

@Composable
fun Figure(value: String, name: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Muted(name)
    }
}

@Composable
private fun BeforeAndSince(usage: ScreenTime, modifier: Modifier) {
    val before = usage.before ?: return
    Panel(modifier) {
        val since = usage.since
        if (since == null) {
            Text("Before FocusForge", style = MaterialTheme.typography.titleLarge)
            Text("${shortDuration(before.of(AppKind.DISTRACTING))} a day on distracting apps. The comparison starts after 3 full days.")
        } else {
            Text(savedText(before, since), style = MaterialTheme.typography.titleLarge)
            BeforeAfterBars(before, since, "Since then")
        }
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
    Panel(modifier.animateContentSize()) {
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
        BadgeKind.FOCUS_HOURS -> if (badge.goal == 1) "hour of focus" else "hours of focus"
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
                fontWeight = FontWeight.SemiBold,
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
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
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
    painterResource(R.drawable.ic_open), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
)
