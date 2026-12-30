package dev.focusforge.app.data

import dev.focusforge.core.Occurrence
import dev.focusforge.core.Pomodoro
import dev.focusforge.core.SessionTimer
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** The alarm and notification that go with a session. */
interface SessionSignals {
    fun running(session: SessionRow, remainingMs: Long)

    /** Like [running], but tells the user, because they did not start it themselves. */
    fun startedByRoutine(session: SessionRow, remainingMs: Long)
    fun completed(session: SessionRow)
    fun cleared()
}

@Singleton
class SessionRepository @Inject constructor(
    private val dao: SessionDao,
    private val clock: PhoneClock,
    private val signals: SessionSignals,
    scope: CoroutineScope,
) {
    private val lock = Mutex()

    /**
     * One change at a time, and each one to its end. Saving a session cancels whoever was watching the
     * old one, often the caller itself, and that must not lose the alarm or the notification.
     */
    private suspend fun <T> exclusively(change: suspend () -> T): T =
        withContext(NonCancellable) { lock.withLock { change() } }

    val active: StateFlow<SessionRow?> =
        dao.observeActive().stateIn(scope, SharingStarted.Eagerly, null)

    val history: Flow<List<FinishedSession>> = dao.observeHistory()

    /** Time left, updated every second. Null when no session is running. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val remainingMs: Flow<Long?> = active.flatMapLatest { session ->
        if (session == null) flowOf(null)
        else flow {
            emitAll(ticks(session))
            settle()
        }
    }

    /** True during a Pomodoro break. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val onBreak: Flow<Boolean> = active.flatMapLatest { session ->
        if (session?.pomodoro == null) flowOf(false) else ticks(session).map(session::isOnBreak)
    }.distinctUntilChanged()

    private fun ticks(session: SessionRow): Flow<Long> = flow {
        while (true) {
            val left = remaining(session)
            emit(left)
            if (left == 0L) break
            delay(left % 1_000 + 1)
        }
    }

    /** Read from storage, because [active] may not have loaded yet right after the app starts. */
    suspend fun current(): SessionRow? = dao.active()

    fun remaining(session: SessionRow): Long = session.timer.remainingMs(clock.read())

    fun attempts(sessionId: String): Flow<Int> = dao.observeAttempts(sessionId)

    /** Returns false when a session is already running. */
    suspend fun start(
        topic: String,
        mode: StudyMode,
        plannedMs: Long,
        blocked: Set<String>,
        topicId: String? = null,
        pomodoro: Pomodoro? = null,
        isStopwatch: Boolean = false,
    ): Boolean =
        exclusively {
            val now = clock.read()
            val session = SessionRow(
                id = UUID.randomUUID().toString(),
                topic = topic.trim().ifEmpty { NO_TOPIC },
                mode = mode,
                status = SessionStatus.ACTIVE,
                startedAtMs = now.wallMs,
                endedAtMs = null,
                timer = SessionTimer.start(plannedMs, now),
                blockedPackages = blocked,
                topicId = topicId,
                pomodoro = pomodoro,
                isStopwatch = isStopwatch,
            )
            dao.startIfNoneActive(session).also { started ->
                if (started) signals.running(session, plannedMs)
            }
        }

    suspend fun startPomodoro(
        topic: String,
        mode: StudyMode,
        pomodoro: Pomodoro,
        rounds: Int,
        blocked: Set<String>,
        topicId: String? = null,
    ): Boolean = start(topic, mode, pomodoro.plannedMs(rounds), blocked, topicId, pomodoro)

    suspend fun startStopwatch(topic: String, topicId: String? = null): Boolean =
        start(topic, StudyMode.NORMAL, STOPWATCH_LIMIT_MS, emptySet(), topicId, isStopwatch = true)

    suspend fun isDone(run: Occurrence): Boolean = dao.isRoutineRunDone(run.routineId, run.startMs)

    /** Starts a routine's session for the time left, unless one at least as strict is running. */
    suspend fun startRoutine(routine: RoutineRow, run: Occurrence, strictApps: Set<String>) = exclusively {
        // Asked again under the lock: the user may have ended this run since the caller checked.
        if (isDone(run)) return@exclusively
        val now = clock.read()
        val current = dao.active()
        if (current != null) {
            if (current.mode >= routine.mode) return@exclusively
            dao.finish(current.id, SessionStatus.REPLACED, now.wallMs)
        }
        val leftMs = run.endMs - now.wallMs
        if (leftMs <= 0) return@exclusively
        val session = SessionRow(
            id = UUID.randomUUID().toString(),
            topic = routine.name,
            mode = routine.mode,
            status = SessionStatus.ACTIVE,
            startedAtMs = now.wallMs,
            endedAtMs = null,
            timer = SessionTimer.start(leftMs, now),
            blockedPackages = if (routine.mode == StudyMode.STRICT) strictApps else emptySet(),
            topicId = routine.topicId,
            routineId = run.routineId,
            routineStartMs = run.startMs,
        )
        if (dao.startIfNoneActive(session)) signals.startedByRoutine(session, leftMs)
    }

    /** Refused in Discipline and Strict Mode. Stopping is how a stopwatch ends, so that is not early. */
    suspend fun endEarly(): Boolean = exclusively {
        val session = dao.active() ?: return@exclusively false
        if (!session.canEndInApp) return@exclusively false
        val status = if (session.isStopwatch) SessionStatus.COMPLETED else SessionStatus.ENDED_EARLY
        dao.finish(session.id, status, session.startedAtMs + session.elapsedMs(remaining(session)))
        signals.cleared()
        true
    }

    /**
     * Brings the saved session in line with the clock: finishes it when time is up, otherwise
     * restores its alarm and notification. Safe to call at any time and any number of times.
     */
    suspend fun settle() = exclusively {
        val session = dao.active() ?: return@exclusively
        val now = clock.read()
        if (session.timer.isExpired(now)) {
            val endedAt = session.startedAtMs + session.timer.plannedMs
            if (dao.finish(session.id, SessionStatus.COMPLETED, endedAt) == 1) signals.completed(session)
        } else {
            val timer = session.timer.reanchored(now)
            if (timer != session.timer) {
                dao.updateTimer(session.id, timer.endsAtWallMs, timer.endsAtElapsedMs, timer.bootCount)
            }
            signals.running(session, timer.remainingMs(now))
        }
    }

    suspend fun recordAttempt(sessionId: String, packageName: String) =
        dao.insertAttempt(AttemptRow(sessionId = sessionId, packageName = packageName, atMs = clock.read().wallMs))

    /** When each distraction since [fromMs] was stopped. */
    fun stoppedSince(fromMs: Long): Flow<List<Long>> = dao.observeStopped(fromMs)

    companion object {
        /** The name of a session without a topic. */
        const val NO_TOPIC = "Study session"

        /** A forgotten stopwatch stops here, so that it cannot fill the history with a whole night. */
        private const val STOPWATCH_LIMIT_MS = 6 * 3_600_000L
    }
}
