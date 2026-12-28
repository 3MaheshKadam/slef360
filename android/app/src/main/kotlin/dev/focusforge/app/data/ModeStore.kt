package dev.focusforge.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

data class ModeSettings(
    /** The mode between Strict sessions. Never STRICT, which always has an end time. */
    val everyday: StudyMode = StudyMode.NORMAL,
    /** Since when Discipline has been followed. Null while it is off. */
    val disciplineSinceMs: Long? = null,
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
            everyday = if (it[EVERYDAY] == StudyMode.DISCIPLINE.name) StudyMode.DISCIPLINE else StudyMode.NORMAL,
            disciplineSinceMs = it[DISCIPLINE_SINCE],
            rules = it[RULES].orEmpty().mapNotNull(::readRule).toMap(),
            selected = it[SELECTED].orEmpty(),
        )
    }.stateIn(scope, SharingStarted.Eagerly, ModeSettings())

    /** Read from storage, because [settings] may not have loaded yet right after a restart. */
    suspend fun strictApps(): Set<String> = context.preferences.data.first()[SELECTED].orEmpty()

    suspend fun setEveryday(mode: StudyMode) {
        require(mode != StudyMode.STRICT) { "Strict needs a session with an end time" }
        context.preferences.edit {
            it[EVERYDAY] = mode.name
            if (mode != StudyMode.DISCIPLINE) it.remove(DISCIPLINE_SINCE)
            else if (it[DISCIPLINE_SINCE] == null) it[DISCIPLINE_SINCE] = System.currentTimeMillis()
        }
    }

    /** Versions before 0.5.0 switched Discipline on without noting when, so start counting now. */
    suspend fun startTracking() {
        if (context.preferences.data.first()[EVERYDAY] == StudyMode.DISCIPLINE.name) setEveryday(StudyMode.DISCIPLINE)
    }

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
        val EVERYDAY = stringPreferencesKey("everyday_mode")
        val DISCIPLINE_SINCE = longPreferencesKey("discipline_since")
        val RULES = stringSetPreferencesKey("discipline_rules")
        val SELECTED = stringSetPreferencesKey("blocked_packages")
    }
}
