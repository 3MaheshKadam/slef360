package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgesTest {
    @Test fun `offers the first badge that is not earned`() {
        val next = Badges.next(Badges.all(focusMs = 2 * 3_600_000L, longestStreak = 0, completedSessions = 5))
        assertEquals(listOf(10, 3, 25), next.map { it.goal })
        assertEquals(0.2f, next.first().share, 0.001f)
    }

    @Test fun `longest streak looks at every day`() {
        val days = mapOf(1L to 60L, 2L to 60L, 3L to 60L, 4L to 10L, 5L to 60L)
        assertEquals(3, StudyGoal.longestStreak(days, 60))
        assertEquals(0, StudyGoal.longestStreak(emptyMap(), 60))
    }
}
