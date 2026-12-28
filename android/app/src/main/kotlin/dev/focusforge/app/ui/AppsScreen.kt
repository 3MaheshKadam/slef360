package dev.focusforge.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.InstalledApp
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.ShortVideos
import dev.focusforge.core.StudyMode

@Composable
fun AppsScreen(model: MainViewModel, onGoToStrict: () -> Unit) {
    val apps by model.apps.collectAsStateWithLifecycle()
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    val session by model.session.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<InstalledApp?>(null) }

    val now = when {
        session?.mode == StudyMode.STRICT -> "A Strict session is running. Ticks you change apply to the next one."
        settings.everyday == StudyMode.DISCIPLINE -> "Discipline Mode is on. Tap an app's rule to change it."
        else -> "Normal Mode is on, so nothing here is blocked right now. Change the mode on the Focus tab."
    }
    ListScreen("Apps to block", now) {
        item {
            Panel(Modifier.padding(bottom = 16.dp), MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    if (settings.selected.isEmpty()) "Tick the apps you want blocked in a Strict session."
                    else "${count(settings.selected.size, "app")} ticked. Blocking begins when a Strict session starts.",
                )
                if (session == null && settings.selected.isNotEmpty()) {
                    Button(onClick = onGoToStrict) { Text("Set up a Strict session") }
                }
            }
        }
        // Reels and Shorts first, because Discipline treats them specially without a tick.
        groupedItems(
            apps.orEmpty().sortedByDescending { it.packageName in ShortVideos.PLAYER_VIEWS },
            key = { it.packageName },
        ) { app ->
            val selected = app.packageName in settings.selected
            val rule = settings.rule(app.packageName, app.isGame)
            Row(
                Modifier.fillMaxWidth().clickable { editing = app }.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(app.icon, contentDescription = null, Modifier.size(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge)
                    Muted("Discipline: ${rule.describe(app.packageName)}")
                }
                Checkbox(
                    selected,
                    { model.setBlocked(app.packageName, it) },
                    Modifier.semantics { contentDescription = "Block ${app.label} in Strict sessions" },
                )
            }
        }
    }

    editing?.let { app ->
        RuleDialog(
            app = app,
            current = settings.rule(app.packageName, app.isGame),
            onPick = { model.setRule(app.packageName, it); editing = null },
            onDismiss = { editing = null },
        )
    }
}

private fun DisciplineRule.describe(packageName: String): String = when (this) {
    DisciplineRule.Allow -> "allowed"
    DisciplineRule.NoShortVideos -> "${ShortVideos.name(packageName)} blocked"
    is DisciplineRule.DailyLimit -> "$minutes min a day"
    DisciplineRule.Block -> "blocked"
}

@Composable
private fun RuleDialog(
    app: InstalledApp,
    current: DisciplineRule,
    onPick: (DisciplineRule) -> Unit,
    onDismiss: () -> Unit,
) {
    val rules = buildList {
        if (app.packageName in ShortVideos.PLAYER_VIEWS) add(DisciplineRule.NoShortVideos)
        listOf(5, 15, 30, 45, 60, 90, 120).forEach { add(DisciplineRule.DailyLimit(it)) }
        add(DisciplineRule.Block)
        add(DisciplineRule.Allow)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${app.label} in Discipline Mode") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rules.forEach { rule ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(rule == current, role = Role.RadioButton) { onPick(rule) }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(rule == current, onClick = null)
                        Text(
                            when (rule) {
                                DisciplineRule.NoShortVideos ->
                                    "Block only ${ShortVideos.name(app.packageName)}"
                                is DisciplineRule.DailyLimit -> "Limit to ${rule.minutes} min a day"
                                DisciplineRule.Block -> "Block the whole app"
                                DisciplineRule.Allow -> "Allow"
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
