package dev.focusforge.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

internal val Context.preferences by preferencesDataStore("focusforge")
private val SELECTED = stringSetPreferencesKey("blocked_packages")

@Singleton
class SelectedAppsStore @Inject constructor(@ApplicationContext private val context: Context) {
    val selected: Flow<Set<String>> = context.preferences.data.map { it[SELECTED].orEmpty() }

    suspend fun set(packageName: String, blocked: Boolean) {
        context.preferences.edit {
            val current = it[SELECTED].orEmpty()
            it[SELECTED] = if (blocked) current + packageName else current - packageName
        }
    }
}
