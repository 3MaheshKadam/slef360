package dev.focusforge.app.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.app.block.FocusAccessibilityService
import dev.focusforge.app.data.Appearance
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.InstalledApp
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.ModeSettings
import dev.focusforge.app.data.ModeStore
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.ThemeChoice
import dev.focusforge.app.data.UsageReader
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class Permissions(
    val accessibilityOn: Boolean = false,
    /** Switched on, and Android has the blocker connected. */
    val blockerRunning: Boolean = false,
    val usageAccess: Boolean = false,
    val notifications: Boolean = false,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessions: SessionRepository,
    private val routines: RoutineRunner,
    private val modes: ModeStore,
    private val installedApps: InstalledApps,
    private val usageReader: UsageReader,
    private val appearance: Appearance,
) : ViewModel() {
    val session: StateFlow<SessionRow?> = sessions.active
    val remainingMs: StateFlow<Long?> = sessions.remainingMs.whileVisible(null)
    val history: StateFlow<List<FinishedSession>> = sessions.history.whileVisible(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val attempts: StateFlow<Int> = sessions.active
        .flatMapLatest { if (it == null) flowOf(0) else sessions.attempts(it.id) }
        .whileVisible(0)

    private val granted = MutableStateFlow(readPermissions())
    val permissions: StateFlow<Permissions> =
        combine(granted, FocusAccessibilityService.running) { granted, running ->
            granted.copy(blockerRunning = running)
        }.whileVisible(granted.value.copy(blockerRunning = FocusAccessibilityService.running.value))

    val modeSettings: StateFlow<ModeSettings> = modes.settings

    val theme: StateFlow<ThemeChoice?> = appearance.theme.whileVisible(null)

    /** Today's screen time by app. Null while loading. */
    val todayUsage: StateFlow<Map<String, Long>?> = usageReader.todayLive.whileVisible(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val stoppedToday: StateFlow<Int> = granted
        .flatMapLatest { sessions.stoppedSince(startOfToday()) }
        .map { it.size }
        .whileVisible(0)

    /** Null while loading. */
    val apps = MutableStateFlow<List<InstalledApp>?>(null)

    /** Selected apps that are still installed and can be blocked. Null while loading. */
    val selected: StateFlow<Set<String>?> = combine(modes.settings, apps) { settings, apps ->
        apps?.let { list -> settings.selected intersect list.map { it.packageName }.toSet() }
    }.whileVisible(null)

    /** Permissions and apps change outside this app, so read them on every return to it. */
    fun refresh() {
        granted.value = readPermissions()
        viewModelScope.launch { routines.sync() }
        viewModelScope.launch { modes.startTracking() }
        viewModelScope.launch { apps.value = installedApps.blockable() }
    }

    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch { appearance.set(theme) }
    }

    fun setBlocked(packageName: String, blocked: Boolean) {
        viewModelScope.launch { modes.setSelected(packageName, blocked) }
    }

    fun setRule(packageName: String, rule: DisciplineRule) {
        viewModelScope.launch { modes.setRule(packageName, rule) }
    }

    /** Normal and Discipline take effect at once. Strict only begins with a session. */
    fun setEverydayMode(mode: StudyMode) {
        viewModelScope.launch { modes.setEveryday(mode) }
    }

    fun start(mode: StudyMode, topic: String, topicId: String?, minutes: Int) {
        val blocked = if (mode == StudyMode.STRICT) selected.value.orEmpty() else emptySet()
        if (mode == StudyMode.STRICT && blocked.isEmpty()) return
        viewModelScope.launch { sessions.start(topic, mode, minutes * 60_000L, blocked, topicId) }
    }

    fun endEarly() {
        viewModelScope.launch { sessions.endEarly() }
    }

    private fun startOfToday(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun readPermissions() = Permissions(
        accessibilityOn = accessibilityOn(),
        usageAccess = usageReader.hasAccess(),
        notifications = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
    )

    private fun accessibilityOn(): Boolean =
        context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == context.packageName }

    private fun <T> Flow<T>.whileVisible(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
