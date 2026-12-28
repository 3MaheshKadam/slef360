package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

private const val MINUTE = 60_000L

class UsageLogTest {
    private val monday = LocalDate.parse("2026-12-21").toEpochDay()

    private fun log(vararg days: Pair<Long, Map<String, Long>>) =
        UsageLog(mapOf(*days)) { if (it == "reels") AppKind.DISTRACTING else AppKind.PRODUCTIVE }

    private fun reels(minutes: Int) = mapOf("reels" to minutes * MINUTE)

    @Test fun `averages only the days that were recorded`() {
        val usage = log(monday to reels(60) + ("docs" to 10 * MINUTE), monday + 2 to reels(30)).average(monday..monday + 6)!!
        assertEquals(2, usage.recordedDays)
        assertEquals(45 * MINUTE, usage.of(AppKind.DISTRACTING))
        assertEquals("unused on a recorded day counts as zero", 5 * MINUTE, usage.perApp["docs"])
        assertEquals(50 * MINUTE, usage.totalMs)
        assertEquals(0L, usage.of(AppKind.OTHER))
    }

    @Test fun `rounded parts add up to the rounded total`() {
        val usage = log(monday to mapOf("reels" to 225_000L, "docs" to 95_000L)).on(monday)!!
        assertEquals(5 * MINUTE, usage.totalMs)
        assertEquals(4 * MINUTE, usage.of(AppKind.DISTRACTING))
        assertEquals(MINUTE, usage.of(AppKind.PRODUCTIVE))
    }

    @Test fun `weeks run from monday to sunday and leave out the current one`() {
        val log = log(monday - 1 to reels(5), monday to reels(10), monday + 6 to reels(20), monday + 7 to reels(30))
        val weeks = log.weeks(today = monday + 7, installDay = monday + 7)
        assertEquals(listOf(monday..monday + 6, monday - 7..monday - 1), weeks.map { it.days })
        assertEquals(15 * MINUTE, weeks.first().usage.totalMs)
        assertNull("one day is too few to compare with", weeks.first().previous)
    }

    @Test fun `compares with the week before and with the days before the install`() {
        val days = (monday - 7..monday + 6).map { it to reels(if (it < monday) 60 else 30) }.toTypedArray()
        val week = log(*days).weeks(today = monday + 7, installDay = monday).first()
        assertEquals(60 * MINUTE, week.previous?.totalMs)
        assertEquals(60 * MINUTE, week.before?.totalMs)
        assertNull("this week began before the install", log(*days).weeks(monday + 7, monday + 1).first().before)
    }

    @Test fun `change in percent`() {
        assertEquals(-50, UsageLog.changePercent(30 * MINUTE, 60 * MINUTE))
        assertEquals(100, UsageLog.changePercent(2 * MINUTE, MINUTE))
        assertNull(UsageLog.changePercent(MINUTE, 0))
    }
}
