package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTimerTest {
    private val minute = 60_000L
    private val start = ClockReading(wallMs = 1_000_000_000, elapsedMs = 500_000, bootCount = 7)
    private val timer = SessionTimer.start(15 * minute, start)

    private fun later(minutes: Long, wallShift: Long = 0) = start.copy(
        wallMs = start.wallMs + minutes * minute + wallShift,
        elapsedMs = start.elapsedMs + minutes * minute,
    )

    @Test fun `counts down and expires exactly at the end`() {
        assertEquals(15 * minute, timer.remainingMs(start))
        assertEquals(5 * minute, timer.remainingMs(later(10)))
        val justBefore = later(15).let { it.copy(elapsedMs = it.elapsedMs - 1) }
        assertFalse(timer.isExpired(justBefore))
        assertTrue(timer.isExpired(later(15)))
        assertEquals(0, timer.remainingMs(later(60)))
    }

    @Test fun `changing the phone clock does not change the session`() {
        assertEquals(5 * minute, timer.remainingMs(later(10, wallShift = 60 * minute)))
        assertEquals(5 * minute, timer.remainingMs(later(10, wallShift = -60 * minute)))
    }

    @Test fun `continues after a restart using the wall clock`() {
        val rebooted = ClockReading(start.wallMs + 6 * minute, elapsedMs = 20_000, bootCount = 8)
        assertEquals(9 * minute, timer.remainingMs(rebooted))
        val again = timer.reanchored(rebooted)
        assertEquals(timer.endsAtWallMs, again.endsAtWallMs)
        val clockMoved = ClockReading(rebooted.wallMs + 500 * minute, 20_000 + 4 * minute, 8)
        assertEquals(5 * minute, again.remainingMs(clockMoved))
    }

    @Test fun `is over if the phone was off past the end`() {
        val rebooted = ClockReading(start.wallMs + 40 * minute, 20_000, 8)
        assertTrue(timer.isExpired(rebooted))
        val again = timer.reanchored(rebooted)
        assertTrue(again.isExpired(rebooted))
        assertEquals(timer.endsAtWallMs, again.endsAtWallMs)
    }

    @Test fun `a clock set backwards over a restart never locks for longer than planned`() {
        val rebooted = ClockReading(start.wallMs - 1_000 * minute, 20_000, 8)
        assertEquals(15 * minute, timer.remainingMs(rebooted))
        val again = timer.reanchored(rebooted)
        assertTrue(again.isExpired(rebooted.copy(elapsedMs = 20_000 + 15 * minute)))
    }

    @Test fun `reanchoring in the same boot changes nothing`() {
        assertEquals(timer, timer.reanchored(later(3)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects an empty session`() {
        SessionTimer.start(0, start)
    }
}
