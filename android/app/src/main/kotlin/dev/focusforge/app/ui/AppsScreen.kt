package dev.focusforge.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.data.InstalledApp
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.ShortVideos
import dev.focusforge.core.StudyMode

/** What each mode does with each app. Opens on the [mode] the user came from. */
@Composable
fun AppsScreen(model: MainViewModel, mode: StudyMode) {
    val loaded by model.apps.collectAsStateWithLifecycle()
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    var isStrict by rememberSaveable { mutableStateOf(mode != StudyMode.DISCIPLINE) }
    var search by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<InstalledApp?>(null) }
    // Apps that already have a rule come first. Fixed while the page is open, so that nothing jumps on a tap.
    val apps = remember(loaded, isStrict) {
        loaded.orEmpty().sortedByDescending {
            if (isStrict) it.packageName in settings.selected
            else settings.rule(it.packageName, it.isGame) != DisciplineRule.Allow
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Edge, vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
            Segments(listOf(false, true), isStrict, { if (it) "Strict" else "Discipline" }) { isStrict = it }
            Field("Search apps", search, singleLine = true) { search = it }
            Muted(if (isStrict) "Ticked apps are blocked" else "Tap an app to block or limit it")
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 16.dp)) {
            lines(apps.filter { it.label.contains(search.trim(), ignoreCase = true) }, key = { it.packageName }) { app ->
                val selected = app.packageName in settings.selected
                val rule = settings.rule(app.packageName, app.isGame)
                Row(
                    Modifier.fillMaxWidth().then(
                        if (isStrict) Modifier.toggleable(selected, role = Role.Checkbox) { model.setBlocked(app.packageName, it) }
                        else Modifier.clickable { editing = app },
                    ).heightIn(min = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(app.icon, contentDescription = null, Modifier.size(40.dp))
                    Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (isStrict) Checkbox(selected, onCheckedChange = null, Modifier.padding(end = 4.dp))
                    else Text(
                        rule.describe(app.packageName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (rule == DisciplineRule.Allow) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    )
                }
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
    DisciplineRule.Allow -> "Allowed"
    DisciplineRule.NoShortVideos -> "${ShortVideos.name(packageName)} blocked"
    is DisciplineRule.DailyLimit -> "$minutes min a day"
    DisciplineRule.Block -> "Blocked"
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
        title = { Text("${app.label} in Discipline") },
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
