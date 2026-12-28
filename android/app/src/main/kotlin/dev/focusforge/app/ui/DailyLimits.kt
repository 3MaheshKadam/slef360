package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.core.DisciplineRule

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
            InlineAction("Set a daily limit", onChooseApps)
        }
    }
}
