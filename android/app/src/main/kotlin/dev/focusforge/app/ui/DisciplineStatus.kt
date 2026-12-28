package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.core.DisciplineRule
import kotlinx.coroutines.delay

/** What Discipline Mode is doing right now, when no timer is running. */
@Composable
fun DisciplineStatus(model: MainViewModel, onChooseApps: () -> Unit) {
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    val stopped by model.stoppedToday.collectAsStateWithLifecycle()
    Panel {
        Text("Discipline Mode is on", style = MaterialTheme.typography.titleLarge)
        settings.disciplineSinceMs?.let { since ->
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(since) {
                while (true) {
                    now = System.currentTimeMillis()
                    delay(1_000 - now % 1_000)
                }
            }
            Column {
                Text(countUp(now - since), style = LongTimerStyle, maxLines = 1)
                Muted("Tracked since ${dayAndTime(since)}")
            }
        }
        Text(if (stopped == 0) "No distractions stopped today." else "${count(stopped, "distraction")} stopped today.")
        DailyLimits(model, onChooseApps)
    }
}

/** How much of each daily limit is used. */
@Composable
fun DailyLimits(model: MainViewModel, onChooseApps: () -> Unit) {
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    val apps by model.apps.collectAsStateWithLifecycle()
    val usage by model.todayUsage.collectAsStateWithLifecycle()
    val used = usage ?: return
    val limited = apps.orEmpty().mapNotNull { app ->
        (settings.rule(app.packageName, app.isGame) as? DisciplineRule.DailyLimit)?.let { app to it.minutes }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        limited.forEach { (app, minutes) ->
            val ms = used[app.packageName] ?: 0L
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(app.label, Modifier.weight(1f))
                    Muted("${shortDuration(ms)} of ${duration(minutes * 60_000L)}")
                }
                ShareBar(ms / (minutes * 60_000f), MaterialTheme.colorScheme.primary)
            }
        }
        if (limited.isEmpty()) {
            InlineAction("Set a daily limit for an app", onChooseApps)
        }
    }
}
