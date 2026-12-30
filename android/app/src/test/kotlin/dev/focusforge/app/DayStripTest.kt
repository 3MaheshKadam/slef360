package dev.focusforge.app

import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.ui.coveredMinutes
import dev.focusforge.core.StudyMode
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DayStripTest {
    private val monday = LocalDate.of(2026, 12, 28)
    private val late = RoutineRow("a", "Late", 0, 23 * 60, 60, StudyMode.NORMAL).withDay(monday.dayOfWeek, true)

    @Test
    fun `a routine past midnight covers the end of one day and the start of the next`() {
        assertEquals(listOf(1380..1440), coveredMinutes(listOf(late), monday))
        assertEquals(listOf(0..60), coveredMinutes(listOf(late), monday.plusDays(1)))
        assertEquals(emptyList<IntRange>(), coveredMinutes(listOf(late), monday.plusDays(2)))
    }

    @Test
    fun `a routine that is off covers nothing`() =
        assertEquals(emptyList<IntRange>(), coveredMinutes(listOf(late.copy(isOn = false)), monday))
}
