package dev.focusforge.app.data

import android.app.UiModeManager
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeChoice(val nightMode: Int) {
    /** For one app, Android reads "auto" as "the same as the phone". */
    PHONE(UiModeManager.MODE_NIGHT_AUTO),
    LIGHT(UiModeManager.MODE_NIGHT_NO),
    DARK(UiModeManager.MODE_NIGHT_YES),
}

/** Android remembers the choice and applies it to every screen, from the first frame. */
@Singleton
class Appearance @Inject constructor(@ApplicationContext private val context: Context) {
    val theme: Flow<ThemeChoice> = context.preferences.data.map { saved ->
        ThemeChoice.entries.find { it.name == saved[THEME] } ?: ThemeChoice.PHONE
    }

    suspend fun set(theme: ThemeChoice) {
        context.preferences.edit { it[THEME] = theme.name }
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(theme.nightMode)
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
    }
}
