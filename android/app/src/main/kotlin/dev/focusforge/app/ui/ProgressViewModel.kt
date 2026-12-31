package dev.focusforge.app.ui

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.app.data.AppKinds
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionStatus
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.app.data.UsageDiary
import dev.focusforge.app.data.UsageReader
import dev.focusforge.app.data.timeLog
import dev.focusforge.core.AppKind
import dev.focusforge.core.Badge
import dev.focusforge.core.Badges
import dev.focusforge.core.DailyUsage
import dev.focusforge.core.StudyGoal
import dev.focusforge.core.TimeLog
import dev.focusforge.core.UsageLog
import dev.focusforge.core.WeekReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class AppLook(val label: String, val icon: ImageBitmap?)

data class ScreenTime(
    val hasAccess: Boolean,
    val today: Long,
    val log: UsageLog,
    val kindOf: (String) -> AppKind,
    val looks: Map<String, AppLook>,
    /** The days before FocusForge was installed, and the finished days since. Null when too few are known. */
    val before: DailyUsage?,
    val since: DailyUsage?,
    val weeks: List<WeekReport>,
)

data class FocusTime(
    val log: TimeLog,
    val dailyTargetMs: Long,
    val streak: Int,
    val badges: List<Badge>,
    val stoppedByDay: Map<Long, Int>,
    val applicationsByDay: Map<Long, Int>,
) {
    fun applications(days: LongRange): Int = applicationsByDay.filterKeys { it in days }.values.sum()
}

@HiltViewModel
class ProgressViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val diary: UsageDiary,
    private val reader: UsageReader,
    private val kinds: AppKinds,
    private val apps: InstalledApps,
    private val study: StudyRepository,
    sessions: SessionRepository,
    settings: StudySettings,
) : ViewModel() {
    private val installDay = StudyRepository.dayOf(
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime,
    )
    private val today = MutableStateFlow(study.today())
    private val looks = ConcurrentHashMap<String, AppLook>()

    /** Null while loading. */
    val screenTime: StateFlow<ScreenTime?> =
        combine(diary.days, reader.todayLive, kinds.current, today) { finished, now, kindOf, today ->
            val days = if (now.isEmpty()) finished else finished + (today to now)
            val log = UsageLog(days, kindOf)
            ScreenTime(
                hasAccess = reader.hasAccess(),
                today = today,
                log = log,
                kindOf = kindOf,
                looks = days.values.flatMap { it.keys }.distinct().associateWith(::look),
                before = log.comparable(0..<installDay),
                since = log.comparable(installDay..<today),
                weeks = log.weeks(today, installDay),
            )
        }.flowOn(Dispatchers.Default).whileVisible(null)

    /** Null while loading. */
    val focus: StateFlow<FocusTime?> =
        combine(
            sessions.history, settings.current, sessions.stoppedSince(0), study.applications, today,
        ) { history, targets, stopped, applications, today ->
            val log = history.timeLog()
            val byDay = log.productiveByDay
            val targetMs = targets.dailyMinutes * 60_000L
            FocusTime(
                log = log,
                dailyTargetMs = targetMs,
                streak = StudyGoal.streak(byDay, targetMs, today),
                badges = Badges.all(
                    focusMs = byDay.values.sum(),
                    longestStreak = StudyGoal.longestStreak(byDay, targetMs),
                    completedSessions = history.count { it.session.status == SessionStatus.COMPLETED },
                ),
                stoppedByDay = stopped.groupingBy(StudyRepository::dayOf).eachCount(),
                applicationsByDay = applications,
            )
        }.flowOn(Dispatchers.Default).whileVisible(null)

    fun refresh() {
        today.value = study.today()
        viewModelScope.launch { diary.sync() }
    }

    fun addApplication() {
        viewModelScope.launch { study.addApplication() }
    }

    fun removeApplication() {
        viewModelScope.launch { study.removeApplication() }
    }

    fun setKind(packageName: String, kind: AppKind) {
        viewModelScope.launch { kinds.set(packageName, kind) }
    }

    private fun look(packageName: String): AppLook =
        looks.getOrPut(packageName) { AppLook(apps.label(packageName), apps.icon(packageName)) }

    private fun <T> Flow<T>.whileVisible(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
