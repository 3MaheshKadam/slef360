package dev.focusforge.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.core.DisciplineRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

data class ModeSettings(
    /** Only the rules the user changed. */
    val rules: Map<String, DisciplineRule> = emptyMap(),
    val selected: Set<String> = emptySet(),
) {
    fun rule(packageName: String, isGame: Boolean): DisciplineRule =
        rules[packageName] ?: DisciplineRule.default(packageName, packageName in selected, isGame)
}

@Singleton
class ModeStore @Inject constructor(
    @ApplicationContext private val context: Context,
    scope: CoroutineScope,
) {
    val settings: StateFlow<ModeSettings> = context.preferences.data.map {
        ModeSettings(
            rules = it[RULES].orEmpty().mapNotNull(::readRule).toMap(),
            selected = it[SELECTED].orEmpty(),
        )
    }.stateIn(scope, SharingStarted.Eagerly, ModeSettings())

    /** Read from storage, because [settings] may not have loaded yet right after a restart. */
    suspend fun strictApps(): Set<String> = context.preferences.data.first()[SELECTED].orEmpty()

    suspend fun setSelected(packageName: String, selected: Boolean) {
        context.preferences.edit {
            val current = it[SELECTED].orEmpty()
            it[SELECTED] = if (selected) current + packageName else current - packageName
        }
    }

    suspend fun setRule(packageName: String, rule: DisciplineRule) {
        context.preferences.edit {
            val others = it[RULES].orEmpty().filterNot { saved -> saved.substringBefore('=') == packageName }
            it[RULES] = (others + "$packageName=${rule.encode()}").toSet()
        }
    }

    private fun readRule(saved: String): Pair<String, DisciplineRule>? =
        DisciplineRule.decode(saved.substringAfter('='))?.let { saved.substringBefore('=') to it }

    private companion object {
        val RULES = stringSetPreferencesKey("discipline_rules")
        val SELECTED = stringSetPreferencesKey("blocked_packages")
    }
}
