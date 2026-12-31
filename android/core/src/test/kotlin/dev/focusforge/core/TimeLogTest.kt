package dev.focusforge.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private const val MINUTE = 60_000L

class TimeLogTest {
    private fun day(text: String) = LocalDate.parse(text).toEpochDay()

    @Test fun `a split never holds more than the session`() {
        val split = TimeSplit(45).adjusted(TimeKind.STUDY, 30).adjusted(TimeKind.PROJECT, 30)
        assertEquals(mapOf(TimeKind.STUDY to 30, TimeKind.PROJECT to 15), split.minutes)
        assertEquals(0, split.leftMinutes)
        assertEquals(split, split.adjusted(TimeKind.WASTED, 5))
        assertEquals(mapOf(TimeKind.PROJECT to 15), split.adjusted(TimeKind.STUDY, -60).minutes)
        assertThrows(IllegalArgumentException::class.java) { TimeSplit(45, mapOf(TimeKind.STUDY to 46)) }
        assertThrows(IllegalArgumentException::class.java) { TimeSplit(45, mapOf(TimeKind.STUDY to -1)) }
    }

    @Test fun `one tap gives a kind the rest, and moves a whole session`() {
        val whole = TimeSplit(45).filled(TimeKind.STUDY)
        assertEquals(mapOf(TimeKind.STUDY to 45), whole.minutes)
        assertEquals(mapOf(TimeKind.OFFICE to 45), whole.filled(TimeKind.OFFICE).minutes)
        val both = TimeSplit(45).adjusted(TimeKind.WASTED, 5).filled(TimeKind.STUDY)
        assertEquals(mapOf(TimeKind.WASTED to 5, TimeKind.STUDY to 40), both.minutes)
        assertEquals("a split between two is not thrown away", both, both.filled(TimeKind.QUIET))
    }

    @Test fun `only study, project, interview prep and applications are productive`() {
        val log = TimeLog(mapOf(10L to TimeKind.entries.associateWith { MINUTE }), mapOf(11L to 9 * MINUTE))
        assertEquals(4 * MINUTE, log.productive(10L..11L))
        assertEquals(MINUTE, log.of(TimeKind.QUIET, 10L..10L))
        assertEquals(9 * MINUTE, log.unsplit(10L..11L))
        assertEquals(0L, log.productiveByDay[11L] ?: 0L)
    }

    @Test fun `the goal counts days since the first session, up to today`() {
        val log = TimeLog(mapOf(10L to emptyMap()), emptyMap())
        assertEquals(3L, log.goalSoFar(8L..14L, 1, today = 12))
        assertEquals(7L, log.goalSoFar(15L..21L, 1, today = 30))
        assertEquals(1L, TimeLog(emptyMap(), emptyMap()).goalSoFar(8L..14L, 1, today = 12))
    }

    @Test fun `weeks start on Monday and months have their own length`() {
        assertEquals(day("2026-12-28")..day("2027-01-03"), Periods.week(day("2027-01-01")))
        assertEquals(day("2027-02-01")..day("2027-02-28"), Periods.month(day("2027-02-10")))
        val half = Periods.halfYear(day("2026-12-31"))
        assertEquals(26, half.size)
        assertEquals(Periods.week(day("2026-12-31")), half.last())
        assertEquals(half[0].last + 1, half[1].first)
        assertEquals(
            listOf(Periods.month(day("2027-02-10")), Periods.month(day("2027-01-10")), Periods.month(day("2026-12-31"))),
            Periods.back(day("2027-02-10"), day("2026-12-31"), Periods::month),
        )
    }
}
