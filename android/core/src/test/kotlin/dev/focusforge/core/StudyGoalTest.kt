package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyGoalTest {
    private fun streak(vararg days: Pair<Long, Long>) = StudyGoal.streak(mapOf(*days), targetMs = 60, today = 10)

    @Test fun `counts back from yesterday until today is reached`() {
        assertEquals(2, streak(8L to 60, 9L to 90, 10L to 5))
        assertEquals(3, streak(8L to 60, 9L to 90, 10L to 60))
    }

    @Test fun `a short day breaks it`() {
        assertEquals(1, streak(7L to 60, 8L to 59, 9L to 60))
        assertEquals(0, streak(8L to 60))
        assertEquals(0, streak())
    }
}
