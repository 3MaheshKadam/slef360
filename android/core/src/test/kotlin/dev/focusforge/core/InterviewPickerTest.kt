package dev.focusforge.core

import org.junit.Assert.assertEquals
import org.junit.Test

class InterviewPickerTest {
    private val questions = listOf(
        AskableQuestion("recent", false, 900),
        AskableQuestion("old", false, 100),
        AskableQuestion("new", false, null),
        AskableQuestion("weak", true, 999),
    )

    private fun pick(count: Int) = InterviewPicker.pick(questions, count).toSet()

    @Test fun `prefers weak, then never asked, then oldest`() {
        assertEquals(setOf("weak"), pick(1))
        assertEquals(setOf("weak", "new"), pick(2))
        assertEquals(setOf("weak", "new", "old"), pick(3))
    }

    @Test fun `asks everything once when there are too few`() {
        assertEquals(4, InterviewPicker.pick(questions, 10).size)
        assertEquals(4, pick(10).size)
    }
}
