package dev.focusforge.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.core.RevisionPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class StudyTargets(
    val dailyMinutes: Int = 240,
    val careerGoal: String = "GenAI engineering role",
    val revisionDays: List<Int> = RevisionPlan.DEFAULT_DAYS,
)

@Singleton
class StudySettings @Inject constructor(@ApplicationContext private val context: Context) {
    val current: Flow<StudyTargets> = context.preferences.data.map {
        val defaults = StudyTargets()
        StudyTargets(
            dailyMinutes = it[DAILY_MINUTES] ?: defaults.dailyMinutes,
            careerGoal = it[CAREER_GOAL] ?: defaults.careerGoal,
            revisionDays = it[REVISION_DAYS]?.let(RevisionPlan::parse) ?: defaults.revisionDays,
        )
    }

    suspend fun save(targets: StudyTargets) {
        context.preferences.edit {
            it[DAILY_MINUTES] = targets.dailyMinutes
            it[CAREER_GOAL] = targets.careerGoal
            it[REVISION_DAYS] = targets.revisionDays.joinToString()
        }
    }

    private companion object {
        val DAILY_MINUTES = intPreferencesKey("daily_minutes")
        val CAREER_GOAL = stringPreferencesKey("career_goal")
        val REVISION_DAYS = stringPreferencesKey("revision_days")
    }
}
