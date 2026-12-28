package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RevisionPlanTest {
    private val plan = RevisionPlan()

    @Test fun `reviews on time fall 1, 3, 7, 14 and 30 days after studying`() {
        val due = mutableListOf<Long>()
        var state: RevisionState? = plan.start(100)
        while (state != null) {
            due += state.dueDay - 100
            state = plan.afterReview(state, confidence = 4, today = state.dueDay)
        }
        assertEquals(listOf(1L, 3L, 7L, 14L, 30L), due)
    }

    @Test fun `a late review moves the next one to tomorrow at the earliest`() {
        assertEquals(111, plan.afterReview(plan.start(100), 4, today = 110)!!.dueDay)
    }

    @Test fun `low confidence starts again tomorrow`() {
        val late = RevisionState(anchorDay = 100, step = 3, dueDay = 114)
        assertEquals(plan.start(114), plan.afterReview(late, 2, today = 114))
    }

    @Test fun `ends after the last review, even if the plan was made shorter`() {
        assertNull(RevisionPlan(listOf(1, 3)).afterReview(RevisionState(100, 4, 130), 5, 130))
    }

    @Test fun `reads the user's own days`() {
        assertEquals(listOf(2, 5, 10), RevisionPlan.parse("2, 5,10"))
        listOf("", "1,,3", "3,1", "0,2", "1,1", "1,x", "1,999").forEach { assertNull(it, RevisionPlan.parse(it)) }
    }
}
