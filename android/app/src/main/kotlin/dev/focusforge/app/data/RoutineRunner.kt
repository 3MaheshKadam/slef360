package dev.focusforge.app.data

import dev.focusforge.core.Occurrence
import dev.focusforge.core.RoutinePlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Wakes the app when the next routine begins. */
fun interface RoutineAlarm {
    /** Null cancels the alarm. */
    fun set(atWallMs: Long?)
}

/**
 * Turns routines into sessions. A routine is only a start signal: once its session runs, the session
 * has its own end time, so editing or deleting the routine cannot shorten it.
 */
@Singleton
class RoutineRunner(
    private val dao: RoutineDao,
    private val sessions: SessionRepository,
    private val strictApps: suspend () -> Set<String>,
    private val clock: PhoneClock,
    private val alarm: RoutineAlarm,
) {
    @Inject constructor(
        dao: RoutineDao,
        sessions: SessionRepository,
        modes: ModeStore,
        clock: PhoneClock,
        alarm: RoutineAlarm,
    ) : this(dao, sessions, modes::strictApps, clock, alarm)

    private val lock = Mutex()

    val routines: Flow<List<RoutineRow>> = dao.observe()

    /**
     * Ends what is over, starts the routine that applies now and sets the alarm for the next one.
     * Safe to call at any time. Returns when the next routine begins.
     */
    suspend fun sync(): Long? = lock.withLock {
        sessions.settle()
        val routines = dao.switchedOn()
        val times = routines.map { it.times() }
        val zone = ZoneId.systemDefault()
        val now = clock.read().wallMs

        // A run the user ended, or one that is about to end, must not start again.
        val current = RoutinePlan.activeAt(times, now, zone)
            .firstOrNull { it.endMs - now >= SHORTEST_MS && !sessions.isDone(it) }
        if (current != null) {
            sessions.startRoutine(routines.first { it.id == current.routineId }, current, strictApps())
        }
        RoutinePlan.next(times, now, zone)?.startMs.also(alarm::set)
    }

    /** True when switching this routine on would start it right away. */
    fun wouldStartNow(routine: RoutineRow): Boolean {
        val now = clock.read().wallMs
        return RoutinePlan.activeAt(listOf(routine.times()), now, ZoneId.systemDefault())
            .any { it.endMs - now >= SHORTEST_MS }
    }

    suspend fun save(routine: RoutineRow) {
        dao.save(routine.copy(name = routine.name.trim()))
        sync()
    }

    suspend fun delete(id: String) {
        dao.delete(id)
        sync()
    }

    fun next(routines: List<RoutineRow>): Occurrence? =
        RoutinePlan.next(routines.filter { it.isOn }.map { it.times() }, clock.read().wallMs, ZoneId.systemDefault())

    private companion object {
        const val SHORTEST_MS = 60_000L
    }
}
