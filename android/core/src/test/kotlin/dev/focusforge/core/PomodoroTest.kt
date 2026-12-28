package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Test

private const val MINUTE = 60_000L

class PomodoroTest {
    private val pomodoro = Pomodoro(focusMs = 25 * MINUTE, breakMs = 5 * MINUTE)

    @Test fun `ends with the last round, not with a break`() {
        assertEquals(115 * MINUTE, pomodoro.plannedMs(4))
        assertEquals(4, pomodoro.rounds(115 * MINUTE))
        assertEquals(25 * MINUTE, pomodoro.plannedMs(1))
    }

    @Test fun `switches between focus and breaks`() {
        fun at(ms: Long) = pomodoro.phaseAt(ms)
        assertEquals(PomodoroPhase(false, 1, 25 * MINUTE, 25 * MINUTE), at(0))
        assertEquals(PomodoroPhase(false, 1, 25 * MINUTE, 1), at(25 * MINUTE - 1))
        assertEquals(PomodoroPhase(true, 1, 5 * MINUTE, 5 * MINUTE), at(25 * MINUTE))
        assertEquals(PomodoroPhase(false, 2, 25 * MINUTE, 25 * MINUTE), at(30 * MINUTE))
        assertEquals(PomodoroPhase(false, 4, 25 * MINUTE, 5 * MINUTE), at(110 * MINUTE))
    }

    @Test fun `breaks are not study time`() {
        assertEquals(10 * MINUTE, pomodoro.focusedMs(10 * MINUTE))
        assertEquals(25 * MINUTE, pomodoro.focusedMs(28 * MINUTE))
        assertEquals(35 * MINUTE, pomodoro.focusedMs(40 * MINUTE))
        assertEquals(100 * MINUTE, pomodoro.focusedMs(115 * MINUTE))
    }
}
