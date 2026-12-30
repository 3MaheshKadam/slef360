package dev.focusforge.app.block

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.data.ModeStore
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.UsageDiary
import dev.focusforge.app.data.UsageReader
import dev.focusforge.core.BlockReason
import dev.focusforge.core.Decision
import dev.focusforge.core.ShortVideoExit
import dev.focusforge.core.ShortVideos
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Notices when an app comes to the front and covers it if it is blocked. Android keeps this service
 * running after FocusForge is removed from recent apps and starts it again after a restart.
 */
@AndroidEntryPoint
class FocusAccessibilityService : AccessibilityService() {
    @Inject lateinit var guard: AppGuard
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var routines: RoutineRunner
    @Inject lateinit var modes: ModeStore
    @Inject lateinit var usage: UsageReader
    @Inject lateinit var diary: UsageDiary
    @Inject lateinit var pause: PaymentPause
    @Inject lateinit var appScope: CoroutineScope

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private var limitWatch: Job? = null
    private val shortVideoExit = ShortVideoExit()

    override fun onServiceConnected() {
        connected = this
        _running.value = true
        appScope.launch { pause.end() }
        watcher?.cancel()
        watcher = scope.launch {
            launch { followRoutines() }
            // Finishes the session on time while the phone is awake. The alarm covers sleep.
            launch { sessions.remainingMs.collect {} }
            launch { keepDiary() }
            combine(sessions.active, modes.settings, sessions.onBreak) { session, settings, onBreak ->
                Triple(session?.id, settings, onBreak)
            }
                .distinctUntilChanged()
                .collect {
                    listenInsideApps(guard.mode() == StudyMode.DISCIPLINE)
                    // An app that is now blocked may already be open.
                    usage.currentApp()?.let(::onAppInFront)
                }
        }
    }

    /** Several times a day, so that no day is lost when the app itself is not opened for a while. */
    private suspend fun keepDiary() {
        while (true) {
            diary.sync()
            delay(DIARY_EVERY_MS)
        }
    }

    /** Checks when the routines or the session change, and when the next routine is due. */
    private suspend fun followRoutines() {
        combine(routines.routines, sessions.active) { all, session -> all to session?.id }
            .distinctUntilChanged()
            .collectLatest {
                while (true) {
                    // Waiting stands still while the phone sleeps. The alarm covers that.
                    val next = routines.sync() ?: break
                    delay((next - System.currentTimeMillis()).coerceAtLeast(1_000))
                }
            }
    }

    /** Changes inside an app matter only for finding Reels and Shorts, so stay deaf to them otherwise. */
    private fun listenInsideApps(listen: Boolean) {
        val inside = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED
        val info = serviceInfo ?: return
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or if (listen) inside else 0
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val app = event.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            onAppInFront(app)
        } else if (app in ShortVideos.PLAYER_VIEWS && guard.decide(app, isOpening = false) == Decision.WatchShortVideos) {
            leaveShortVideos(app)
        }
    }

    private fun onAppInFront(app: String) {
        if (app == packageName) return
        when (val decision = guard.decide(app)) {
            Decision.Allow -> Unit
            is Decision.Block -> cover(app, decision.reason)
            is Decision.AllowUntilLimit -> watchLimit(app)
            Decision.WatchShortVideos -> leaveShortVideos(app)
        }
    }

    private fun cover(app: String, reason: BlockReason) {
        startActivity(
            Intent(this, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(BlockActivity.EXTRA_PACKAGE, app)
                .putExtra(BlockActivity.EXTRA_REASON, reason.name),
        )
        recordAttempt(app)
    }

    private fun recordAttempt(app: String) {
        val sessionId = guard.newAttempt(app) ?: return
        appScope.launch { sessions.recordAttempt(sessionId, app) }
    }

    /** Covers the app once today's use reaches its limit, and stops looking when the app is left. */
    private fun watchLimit(app: String) {
        limitWatch?.cancel()
        limitWatch = scope.launch {
            var isInFront = true
            while (isInFront) {
                val limit = guard.decide(app, isOpening = false) as? Decision.AllowUntilLimit ?: return@launch
                val left = limit.limitMs - usage.todayMs(app)
                if (left <= 0) {
                    cover(app, BlockReason.DAILY_LIMIT)
                    return@launch
                }
                delay(left.coerceIn(1_000, 60_000))
                isInFront = usage.currentApp() == app
            }
        }
    }

    private fun leaveShortVideos(app: String) {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != app) return
        val isPlaying = ShortVideos.PLAYER_VIEWS.getValue(app).any { name ->
            root.findAccessibilityNodeInfosByViewId("$app:id/$name").orEmpty().any(::isOnScreen)
        }
        if (!isPlaying) return
        when (shortVideoExit.onPlayerSeen(SystemClock.elapsedRealtime())) {
            ShortVideoExit.Action.WAIT -> return
            ShortVideoExit.Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            ShortVideoExit.Action.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
        }
        Toast.makeText(this, "${ShortVideos.name(app)} are blocked", Toast.LENGTH_SHORT).show()
        recordAttempt(app)
    }

    /** These apps keep hidden pages loaded, so finding the player is not enough. */
    private fun isOnScreen(node: AccessibilityNodeInfo): Boolean {
        if (!node.isVisibleToUser) return false
        val bounds = Rect().also(node::getBoundsInScreen)
        val screen = resources.displayMetrics
        return bounds.width() > screen.widthPixels / 2 && bounds.height() > screen.heightPixels / 2
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        disconnected()
        return super.onUnbind(intent)
    }

    private fun disconnected() {
        if (connected !== this) return
        connected = null
        _running.value = false
    }

    override fun onDestroy() {
        disconnected()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val DIARY_EVERY_MS = 6 * 60 * 60 * 1_000L

        private var connected: FocusAccessibilityService? = null
        private val _running = MutableStateFlow(false)

        /** Whether Android has the service connected right now, not only switched on in settings. */
        val running: StateFlow<Boolean> = _running.asStateFlow()

        /** Takes the permission away in Android's settings too. Returns false when it was not running. */
        suspend fun switchOff(): Boolean = withContext(Dispatchers.Main) {
            val service = connected ?: return@withContext false
            service.disableSelf()
            service.disconnected()
            true
        }
    }
}
