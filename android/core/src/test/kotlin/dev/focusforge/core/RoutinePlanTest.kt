package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class RoutinePlanTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    // 28 December 2026 is a Monday.
    private fun at(day: Int, time: String) =
        LocalDateTime.parse("2026-12-${day}T$time").atZone(zone).toInstant().toEpochMilli()

    private fun routine(
        id: String,
        start: String,
        end: String,
        mode: StudyMode = StudyMode.STRICT,
        days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    ) = RoutineTimes(id, days, LocalTime.parse(start), LocalTime.parse(end), mode)

    private fun active(day: Int, time: String, vararg routines: RoutineTimes) =
        RoutinePlan.activeAt(routines.toList(), at(day, time), zone).map { it.routineId }

    @Test fun `runs from its start up to its end`() {
        val morning = routine("morning", "06:00", "08:00")
        assertEquals(emptyList<String>(), active(28, "05:59:59", morning))
        assertEquals(listOf("morning"), active(28, "06:00:00", morning))
        assertEquals(listOf("morning"), active(28, "07:59:59", morning))
        assertEquals(emptyList<String>(), active(28, "08:00:00", morning))
    }

    @Test fun `runs only on its days`() {
        val tuesday = routine("t", "06:00", "08:00", days = setOf(DayOfWeek.TUESDAY))
        assertEquals(emptyList<String>(), active(28, "07:00:00", tuesday))
        assertEquals(listOf("t"), active(29, "07:00:00", tuesday))
    }

    @Test fun `a night routine belongs to the day it starts`() {
        val monday = routine("night", "23:00", "01:00", days = setOf(DayOfWeek.MONDAY))
        assertEquals(listOf("night"), active(28, "23:30:00", monday))
        assertEquals(listOf("night"), active(29, "00:30:00", monday))
        assertEquals(emptyList<String>(), active(28, "00:30:00", monday))
        assertEquals(emptyList<String>(), active(29, "23:30:00", monday))
    }

    @Test fun `strict wins an overlap, whichever started first`() {
        val discipline = routine("d", "18:00", "22:00", StudyMode.DISCIPLINE)
        val strict = routine("s", "20:00", "21:00")
        assertEquals(listOf("d"), active(28, "19:00:00", discipline, strict))
        assertEquals(listOf("s", "d"), active(28, "20:30:00", discipline, strict))
        assertEquals(listOf("d"), active(28, "21:00:00", discipline, strict))
    }

    @Test fun `finds the next start, up to a week ahead`() {
        val monday = routine("m", "06:00", "08:00", days = setOf(DayOfWeek.MONDAY))
        assertEquals(at(28, "06:00:00"), RoutinePlan.next(listOf(monday), at(28, "05:00:00"), zone)?.startMs)
        assertEquals(
            at(28, "06:00:00") + 7 * 24 * 60 * 60_000L,
            RoutinePlan.next(listOf(monday), at(28, "06:00:00"), zone)?.startMs,
        )
        assertNull(RoutinePlan.next(emptyList(), at(28, "05:00:00"), zone))
    }
}
