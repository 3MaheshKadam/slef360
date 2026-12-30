package dev.focusforge.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.focusforge.core.StudyMode

val StudyMode.label: String
    get() = when (this) {
        StudyMode.NORMAL -> "Normal"
        StudyMode.DISCIPLINE -> "Discipline"
        StudyMode.STRICT -> "Strict"
    }

val StudyMode.summary: String
    get() = when (this) {
        StudyMode.NORMAL -> "Only a timer, all apps stay open"
        StudyMode.DISCIPLINE -> "Reels, Shorts and games limited"
        StudyMode.STRICT -> "Blocks the apps you chose"
    }

/** Only a choice. Nothing is blocked before a session starts. */
@Composable
fun ModeTabs(mode: StudyMode, modifier: Modifier = Modifier, onChange: (StudyMode) -> Unit) =
    Segments(StudyMode.entries, mode, { it.label }, modifier, onChange)
