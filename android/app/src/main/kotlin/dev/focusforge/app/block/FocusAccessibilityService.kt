package dev.focusforge.app.block

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.UsageReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Notices when an app comes to the front and covers it if it is blocked. Android keeps this service
 * running after FocusForge is removed from recent apps and starts it again after a restart.
 */
@AndroidEntryPoint
class FocusAccessibilityService : AccessibilityService() {
    @Inject lateinit var guard: AppGuard
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var usage: UsageReader
    @Inject lateinit var appScope: CoroutineScope

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null

    override fun onServiceConnected() {
        _running.value = true
        watcher?.cancel()
        watcher = scope.launch {
            launch { sessions.settle() }
            // Finishes the session on time while the phone is awake. The alarm covers sleep.
            launch { sessions.remainingMs.collect {} }
            // A blocked app may already be open when the service starts in the middle of a session.
            sessions.active.filterNotNull().distinctUntilChangedBy { it.id }.collect {
                usage.currentApp()?.let(::check)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        event.packageName?.toString()?.let(::check)
    }

    private fun check(app: String) {
        if (app == packageName) return
        val verdict = guard.onAppInFront(app) ?: return
        startActivity(
            Intent(this, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(BlockActivity.EXTRA_PACKAGE, app),
        )
        if (verdict.isNewAttempt) {
            appScope.launch { sessions.recordAttempt(verdict.sessionId, app) }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        _running.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _running.value = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _running = MutableStateFlow(false)

        /** Whether Android has the service connected right now, not only switched on in settings. */
        val running: StateFlow<Boolean> = _running.asStateFlow()
    }
}
