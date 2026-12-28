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
import dev.focusforge.app.data.AppUsage
import dev.focusforge.app.data.InstalledApp
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.SelectedAppsStore
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionWithAttempts
import dev.focusforge.app.data.UsageReader
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class Permissions(
    val accessibilityOn: Boolean = false,
    /** Switched on, and Android has the blocker connected. */
    val blockerRunning: Boolean = false,
    val usageAccess: Boolean = false,
    val notifications: Boolean = false,
)

data class UsageReport(val hasAccess: Boolean, val apps: List<AppUsage>)

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessions: SessionRepository,
    private val selectedApps: SelectedAppsStore,
    private val installedApps: InstalledApps,
    private val usageReader: UsageReader,
) : ViewModel() {
    val session: StateFlow<SessionRow?> = sessions.active
    val remainingMs: StateFlow<Long?> = sessions.remainingMs.whileVisible(null)
    val history: StateFlow<List<SessionWithAttempts>> = sessions.history.whileVisible(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val attempts: StateFlow<Int> = sessions.active
        .flatMapLatest { if (it == null) flowOf(0) else sessions.attempts(it.id) }
        .whileVisible(0)

    private val granted = MutableStateFlow(Permissions())
    val permissions: StateFlow<Permissions> =
        combine(granted, FocusAccessibilityService.running) { granted, running ->
            granted.copy(blockerRunning = running)
        }.whileVisible(Permissions())

    /** Null while loading. */
    val apps = MutableStateFlow<List<InstalledApp>?>(null)
    val usage = MutableStateFlow<UsageReport?>(null)

    /** Selected apps that are still installed and can be blocked. Null while loading. */
    val selected: StateFlow<Set<String>?> = combine(selectedApps.selected, apps) { selected, apps ->
        apps?.let { list -> selected intersect list.map { it.packageName }.toSet() }
    }.whileVisible(null)

    /** Permissions, apps and usage all change outside this app, so read them on every return to it. */
    fun refresh() {
        granted.value = Permissions(
            accessibilityOn = accessibilityOn(),
            usageAccess = usageReader.hasAccess(),
            notifications = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
        )
        viewModelScope.launch { sessions.settle() }
        viewModelScope.launch { apps.value = installedApps.blockable() }
        viewModelScope.launch { usage.value = UsageReport(usageReader.hasAccess(), usageReader.today()) }
    }

    fun setBlocked(packageName: String, blocked: Boolean) {
        viewModelScope.launch { selectedApps.set(packageName, blocked) }
    }

    fun startStrict(topic: String, topicId: String?, minutes: Int) {
        val blocked = selected.value.orEmpty()
        if (blocked.isEmpty()) return
        viewModelScope.launch { sessions.start(topic, StudyMode.STRICT, minutes * 60_000L, blocked, topicId) }
    }

    private fun accessibilityOn(): Boolean =
        context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == context.packageName }

    private fun <T> Flow<T>.whileVisible(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
