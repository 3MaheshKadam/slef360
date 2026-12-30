package dev.focusforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
                lines(ProfileSection.entries, key = { it.name }) {
                    OpenRow(
                        it.label,
                        when (it) {
                            ProfileSection.TIMERS -> "Pomodoro and stopwatch"
                            ProfileSection.STUDY -> count(trackCount, "track")
                            ProfileSection.APPS -> "${count(blockedCount, "app")} blocked in Strict"
                            ProfileSection.SYNC -> syncNote
                        },
                        it.icon,
                    ) { onOpen(it) }
                }
                item { ThemePicker(theme, onTheme) }
            }
        } else {
            SubPage(section.label, "Back to Profile", onBack = { onOpen(null) }) { content(section) }
        }
    }
}

@Composable
private fun ThemePicker(theme: ThemeChoice?, onChange: (ThemeChoice) -> Unit) {
    Section("Theme", Modifier.padding(top = 32.dp)) {
        Segments(
            ThemeChoice.entries, theme,
            {
                when (it) {
                    ThemeChoice.PHONE -> "Phone"
                    ThemeChoice.LIGHT -> "Light"
                    ThemeChoice.DARK -> "Dark"
                    null -> ""
                }
            },
        ) { it?.let(onChange) }
    }
}

/** A page opened from another one, with a way back at the top. */
@Composable
fun SubPage(title: String, backLabel: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    // Declared before the content, so that an open editor is the first to answer Back.
    BackHandler(onBack = onBack)
    Column {
        if (!LocalIsFullPage.current.value) BackBar(title, backLabel, onBack)
        content()
    }
}
