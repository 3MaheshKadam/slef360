package dev.focusforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.focusforge.app.R
import dev.focusforge.app.data.ThemeChoice

enum class ProfileSection(val label: String, @param:DrawableRes val icon: Int) {
    TIMERS("Timers", R.drawable.ic_tab_timer),
    STUDY("Study", R.drawable.ic_tab_study),
    APPS("Apps", R.drawable.ic_tab_apps),
    SYNC("Sync", R.drawable.ic_tab_sync),
}

/** What is set up once and then used by the other pages. [open] is null on the list itself. */
@Composable
fun ProfileScreen(
    open: ProfileSection?,
    careerGoal: String,
    trackCount: Int,
    blockedCount: Int,
    syncNote: String,
    theme: ThemeChoice?,
    onTheme: (ThemeChoice) -> Unit,
    onOpen: (ProfileSection?) -> Unit,
    content: @Composable (ProfileSection) -> Unit,
) {
    Crossfade(open, label = "profile") { section ->
        if (section == null) {
            ListScreen("Profile", careerGoal.ifBlank { null }) {
                groupedItems(ProfileSection.entries, key = { it.name }) {
                    OpenRow(
                        it.label,
                        when (it) {
                            ProfileSection.TIMERS -> "Pomodoro and stopwatch"
                            ProfileSection.STUDY -> count(trackCount, "track")
                            ProfileSection.APPS -> "${count(blockedCount, "app")} ticked"
                            ProfileSection.SYNC -> syncNote
                        },
                        it.icon,
                    ) { onOpen(it) }
                }
                item { ThemePicker(theme, onTheme) }
            }
        } else {
            SubPage("Profile", "Back to Profile", onBack = { onOpen(null) }) { content(section) }
        }
    }
}

@Composable
private fun ThemePicker(theme: ThemeChoice?, onChange: (ThemeChoice) -> Unit) {
    Panel(Modifier.padding(top = 16.dp)) {
        Text("Theme", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeChoice.entries.forEach {
                val label = when (it) {
                    ThemeChoice.PHONE -> "Same as phone"
                    ThemeChoice.LIGHT -> "Light"
                    ThemeChoice.DARK -> "Dark"
                }
                Choice(label, it == theme, Modifier.weight(if (it == ThemeChoice.PHONE) 1.6f else 1f)) { onChange(it) }
            }
        }
    }
}

/** A page opened from another one, with a way back at the top. */
@Composable
fun SubPage(title: String, backLabel: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    // Declared before the content, so that an open editor is the first to answer Back.
    BackHandler(onBack = onBack)
    Column {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = backLabel)
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        content()
    }
}
