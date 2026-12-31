package dev.focusforge.app.voice

import dev.focusforge.app.block.FocusAccessibilityService
import dev.focusforge.app.data.ModeStore
import dev.focusforge.app.data.PhoneClock
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.timeLog
import dev.focusforge.app.ui.dayAndTime
import dev.focusforge.app.ui.label
import dev.focusforge.core.Command
import dev.focusforge.core.Pomodoro
import dev.focusforge.core.RoutinePlan
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import javax.inject.Inject

/** What to say back. */
data class Answer(
    val text: String,
    /**
     * Set for a session that cannot be ended once it runs. The caller shows [text] first and leaves time
     * to cancel, because a misheard number would otherwise lock the user in.
     */
    val start: (suspend () -> Answer)? = null,
)

/** Carries out a [Command]. It can do no more than the buttons, so it cannot end a Strict session either. */
class CommandRunner(
    private val sessions: SessionRepository,
    private val routines: RoutineRunner,
    private val study: StudyRepository,
    private val clock: PhoneClock,
    private val strictApps: suspend () -> Set<String>,
    private val blockerReady: () -> Boolean,
) {
    @Inject constructor(
        sessions: SessionRepository,
        routines: RoutineRunner,
        study: StudyRepository,
        clock: PhoneClock,
        modes: ModeStore,
    ) : this(sessions, routines, study, clock, modes::strictApps, { FocusAccessibilityService.running.value })

    suspend fun run(command: Command): Answer = when (command) {
        is Command.Start -> {
            val minutes = command.minutes ?: DEFAULT_MINUTES
            start(command.mode ?: StudyMode.NORMAL, command.topic, minutes, spoken(minutes * MINUTE_MS)) { mode, blocked ->
                val topic = topicOf(command.topic)
                sessions.start(topic.first, mode, minutes * MINUTE_MS, blocked, topic.second)
            }
        }
        is Command.StartPomodoro -> pomodoro(command)
        is Command.StartStopwatch -> {
            val topic = topicOf(command.topic)
            if (sessions.startStopwatch(topic.first, topic.second)) Answer(withTopic("Stopwatch started", command.topic))
            else alreadyRunning()
        }
        Command.End -> end()
        Command.TimeLeft -> Answer(activeSession()?.let(::progressOf) ?: "No session is running")
        Command.StudiedToday -> studiedToday()
        Command.NextRoutine -> nextRoutine()
        is Command.SwitchRoutine -> switchRoutine(command)
    }

    private suspend fun pomodoro(command: Command.StartPomodoro): Answer {
        val focus = command.focusMinutes ?: DEFAULT_MINUTES
        val rest = command.breakMinutes ?: 5
        val rounds = command.rounds ?: 4
        if (focus < 1 || rest < 1 || rounds < 1) return Answer("Each part of a Pomodoro needs at least 1 minute")
        val pomodoro = Pomodoro(focus * MINUTE_MS, rest * MINUTE_MS)
        val total = (pomodoro.plannedMs(rounds) / MINUTE_MS).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val roundsText = if (rounds == 1) "1 round" else "$rounds rounds"
        val length = "$roundsText of ${spoken(focus * MINUTE_MS)}"
        return start(command.mode ?: StudyMode.NORMAL, command.topic, total, length) { mode, blocked ->
            val topic = topicOf(command.topic)
            sessions.startPomodoro(topic.first, mode, pomodoro, rounds, blocked, topic.second)
        }
    }

    private suspend fun start(
        mode: StudyMode,
        topic: String,
        totalMinutes: Int,
        length: String,
        begin: suspend (mode: StudyMode, blocked: Set<String>) -> Boolean,
    ): Answer {
        if (totalMinutes < 1) return Answer("A session needs at least 1 minute")
        if (totalMinutes > LONGEST_MINUTES) return Answer("The longest session is ${LONGEST_MINUTES / 60} hours")
        if (activeSession() != null) return alreadyRunning()
        val blocked = if (mode == StudyMode.STRICT) strictApps() else emptySet()
        if (mode == StudyMode.STRICT && blocked.isEmpty()) return Answer("First choose apps to block, under Profile, Apps")
        if (mode != StudyMode.NORMAL && !blockerReady()) return Answer("First turn on the app blocker in FocusForge")

        val summary = withTopic("${mode.label}, $length", topic)
        val started = if (mode.canEndInApp) "$summary. Started" else "Started"
        val now: suspend () -> Answer = { if (begin(mode, blocked)) Answer(started) else alreadyRunning() }
        return if (mode.canEndInApp) now() else Answer(summary, start = now)
    }

    private suspend fun end(): Answer {
        val session = activeSession() ?: return Answer("No session is running")
        return when {
            sessions.endEarly() -> Answer(if (session.isStopwatch) "Stopwatch stopped" else "Session ended")
            else -> Answer("${session.mode.label} runs to its end. ${progressOf(session)}")
        }
    }

    private suspend fun alreadyRunning(): Answer =
        Answer("A session is already running. ${activeSession()?.let(::progressOf).orEmpty()}".trim())

    private suspend fun activeSession(): SessionRow? {
        sessions.settle()
        return sessions.current()
    }

    private fun progressOf(session: SessionRow): String {
        val left = sessions.remaining(session)
        val phase = session.phase(left)
        return when {
            session.isStopwatch -> "The stopwatch is at ${spoken(session.elapsedMs(left))}"
            phase == null -> "${spoken(left)} left"
            else -> {
                val rounds = session.pomodoro?.rounds(session.timer.plannedMs)
                val part = if (phase.isBreak) "break after round ${phase.round}" else "round ${phase.round} of $rounds"
                "${spoken(phase.leftMs)} left in $part"
            }
        }
    }

    private suspend fun studiedToday(): Answer {
        val today = study.today()
        val log = sessions.history.first().timeLog()
        val productive = log.productive(today..today)
        val running = activeSession()?.let { session ->
            val elapsed = session.elapsedMs(sessions.remaining(session))
            session.pomodoro?.focusedMs(elapsed) ?: elapsed
        } ?: 0
        val unsplit = log.unsplit(today..today) + running
        val waiting = if (unsplit < MINUTE_MS) "" else ". ${spoken(unsplit)} not split yet"
        return Answer((if (productive < MINUTE_MS) "Nothing productive yet today" else "${spoken(productive)} productive today") + waiting)
    }

    private suspend fun nextRoutine(): Answer {
        val all = routines.routines.first()
        val next = routines.next(all) ?: return Answer("No routine is on")
        return Answer("Next is ${all.first { it.id == next.routineId }.name}, ${dayAndTime(next.startMs)}")
    }

    private suspend fun switchRoutine(command: Command.SwitchRoutine): Answer {
        val all = routines.routines.first()
        if (all.isEmpty()) return Answer("You have no routines yet")
        val wanted = wordsOf(command.name)
        val exact = all.filter { wordsOf(it.name) == wanted }
        val found = exact.ifEmpty { all.filter { wordsOf(it.name).containsAll(wanted) } }
        if (found.size != 1) {
            val names = found.ifEmpty { all }.joinToString(", ") { it.name }
            return Answer(if (found.isEmpty()) "No routine called ${command.name}. You have $names" else "Which one? $names")
        }
        val routine = found.single()
        val save: suspend () -> Answer = {
            routines.save(routine.copy(isOn = command.on))
            Answer(if (command.on) switchedOn(routine) else "${routine.name} is off")
        }
        val startsNow = command.on && !routine.isOn && !routine.mode.canEndInApp &&
            RoutinePlan.activeAt(listOf(routine.times()), clock.read().wallMs, ZoneId.systemDefault()).isNotEmpty()
        return if (startsNow) Answer("${routine.name} is ${routine.mode.label} and starts now", save) else save()
    }

    private fun switchedOn(routine: RoutineRow): String {
        val next = routines.next(listOf(routine.copy(isOn = true))) ?: return "${routine.name} is on"
        return "${routine.name} is on. Next, ${dayAndTime(next.startMs)}"
    }

    /** The name to save and, when it is one of the user's topics, its id. */
    private suspend fun topicOf(said: String): Pair<String, String?> {
        val topic = study.tracks.first().flatMap { it.topics }.find { wordsOf(it.name) == wordsOf(said) }
        return (topic?.name ?: said.replaceFirstChar(Char::uppercase)) to topic?.id
    }

    private fun wordsOf(text: String): Set<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it != "and" }.toSet()

    private fun withTopic(text: String, topic: String) =
        if (topic.isBlank()) text else "$text, ${topic.replaceFirstChar(Char::uppercase)}"

    companion object {
        private const val MINUTE_MS = 60_000L
        private const val DEFAULT_MINUTES = 25
        private const val LONGEST_MINUTES = 6 * 60

        /** Whole words, because a voice reads "min" and "h" badly. */
        fun spoken(ms: Long): String {
            val minutes = ms / MINUTE_MS
            fun of(n: Long, unit: String) = if (n == 1L) "1 $unit" else "$n ${unit}s"
            return when {
                minutes < 1 -> "less than a minute"
                minutes < 60 -> of(minutes, "minute")
                minutes % 60 == 0L -> of(minutes / 60, "hour")
                else -> "${of(minutes / 60, "hour")} ${of(minutes % 60, "minute")}"
            }
        }
    }
}
