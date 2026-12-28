package dev.focusforge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.focusforge.core.AppKind
import dev.focusforge.core.DailyUsage
import dev.focusforge.core.UsageLog
import dev.focusforge.core.WeekReport
import kotlinx.coroutines.launch

/** One week as full-screen cards to swipe through. Cards without anything to show are left out. */
@Composable
fun WeekReportDialog(week: WeekReport, usage: ScreenTime, focus: FocusTime, onClose: () -> Unit) {
    val before = week.before
    val cards = buildList<@Composable () -> Unit> {
        add { SummaryCard(week, focus) }
        listOf(AppKind.DISTRACTING, AppKind.PRODUCTIVE)
            .filter { week.usage.of(it) >= 60_000 }
            .forEach { kind -> add { KindCard(week, kind, usage) } }
        if (before != null) add { SavedCard(before, week.usage) }
        if (focus.during(week.days) > 0) add { FocusCard(week, focus) }
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        MatchSystemBars()
        WeekReportCards(dayRange(week.days), cards, onClose)
    }
}

/** A dialog has its own window, which would otherwise keep white icons on a light page. */
@Composable
private fun MatchSystemBars() {
    val view = LocalView.current
    val isLight = !isSystemInDarkTheme()
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }
}

@Composable
private fun WeekReportCards(title: String, cards: List<@Composable () -> Unit>, onClose: () -> Unit) {
    val pages = rememberPagerState { cards.size }
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().padding(vertical = 16.dp)) {
            Row(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(6.dp)) {
                repeat(cards.size) {
                    val color = if (it <= pages.currentPage) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                    Box(Modifier.weight(1f).height(4.dp).background(color, CircleShape))
                }
            }
            Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onClose) { Text("Close") }
            }
            HorizontalPager(pages, Modifier.weight(1f)) { page ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { cards[page]() }
            }
            val isLast = pages.currentPage == cards.lastIndex
            Button(
                onClick = { if (isLast) onClose() else scope.launch { pages.animateScrollToPage(pages.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp),
            ) { Text(if (isLast) "Done" else "Next") }
        }
    }
}

@Composable
private fun CardTitle(text: String) =
    Text(text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)

@Composable
private fun SummaryCard(week: WeekReport, focus: FocusTime) {
    CardTitle("Week in summary")
    Panel {
        UsageRing(week.usage, caption = "a day")
        if (week.usage.recordedDays < 7) Muted("From the ${count(week.usage.recordedDays, "day")} your phone still knew.")
    }
    Panel {
        Row {
            Figure(shortDuration(focus.during(week.days) / 7), "focus a day", Modifier.weight(1f))
            Figure("${focus.stoppedByDay.filterKeys { it in week.days }.values.sum()}", "distractions stopped", Modifier.weight(1f))
        }
    }
}

@Composable
private fun KindCard(week: WeekReport, kind: AppKind, usage: ScreenTime) {
    val previous = week.previous
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("You spent", style = MaterialTheme.typography.headlineSmall)
        Text(duration(week.usage.of(kind)), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
        Text("a day on ${kind.label.lowercase()} apps", style = MaterialTheme.typography.headlineSmall)
    }
    val change = previous?.let { UsageLog.changePercent(week.usage.of(kind), it.of(kind)) }
    if (change != null) Change(change, kind, " from the week before")
    Panel {
        val apps = week.usage.top(kind, usage)
        val longest = apps.first().second
        apps.forEach { (name, ms) ->
            Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val look = usage.looks.getValue(name)
                AppIcon(look)
                Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(look.label, Modifier.weight(1f), maxLines = 1)
                        Text(shortDuration(ms), style = MaterialTheme.typography.titleSmall)
                        previous?.let { UsageLog.changePercent(ms, it.perApp[name] ?: 0L) }?.let {
                            Box(Modifier.width(64.dp), Alignment.CenterEnd) { Change(it, kind) }
                        }
                    }
                    ShareBar(ms / longest.toFloat(), kind.color)
                }
            }
        }
    }
}

private fun DailyUsage.top(kind: AppKind, usage: ScreenTime): List<Pair<String, Long>> =
    perApp.toList().filter { usage.kindOf(it.first) == kind }.sortedByDescending { it.second }.take(4)

/** Less distraction and more productive time are good news; the sign says which way it went. */
@Composable
private fun Change(percent: Int, kind: AppKind, after: String = "") {
    val isGood = if (kind == AppKind.DISTRACTING) percent <= 0 else percent >= 0
    Text(
        (if (percent > 0) "+$percent%" else "$percent%") + after,
        style = MaterialTheme.typography.labelLarge,
        color = if (isGood) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun SavedCard(before: DailyUsage, after: DailyUsage) {
    CardTitle(savedText(before, after))
    Panel { BeforeAfterBars(before, after, "This week") }
}

@Composable
private fun FocusCard(week: WeekReport, focus: FocusTime) {
    CardTitle("You focused for\n${shortDuration(focus.during(week.days))}")
    Panel { FocusBars(focus, week.days) }
}
