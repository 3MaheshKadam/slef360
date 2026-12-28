package dev.focusforge.core

/** Where a Pomodoro session is now. */
data class PomodoroPhase(
    val isBreak: Boolean,
    /** Starts at 1. A break belongs to the round before it. */
    val round: Int,
    val lengthMs: Long,
    val leftMs: Long,
)

/** Focus rounds with a break between them. The session ends with the last round, not with a break. */
data class Pomodoro(val focusMs: Long, val breakMs: Long) {
    private val cycleMs get() = focusMs + breakMs

    fun plannedMs(rounds: Int): Long = rounds * cycleMs - breakMs

    fun rounds(plannedMs: Long): Int = ((plannedMs + breakMs) / cycleMs).toInt()

    fun phaseAt(elapsedMs: Long): PomodoroPhase {
        val inCycle = elapsedMs % cycleMs
        val isBreak = inCycle >= focusMs
        return PomodoroPhase(
            isBreak = isBreak,
            round = (elapsedMs / cycleMs).toInt() + 1,
            lengthMs = if (isBreak) breakMs else focusMs,
            leftMs = (if (isBreak) cycleMs else focusMs) - inCycle,
        )
    }

    /** The part of [elapsedMs] that was not a break. */
    fun focusedMs(elapsedMs: Long): Long =
        elapsedMs / cycleMs * focusMs + (elapsedMs % cycleMs).coerceAtMost(focusMs)
}
