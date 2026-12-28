package dev.focusforge.core

import dev.focusforge.core.UsageEvent.AllStopped
import dev.focusforge.core.UsageEvent.Resumed
import dev.focusforge.core.UsageEvent.Paused
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageCalculatorTest {
    private fun total(vararg events: UsageEvent) = UsageCalculator.foregroundMs(events.toList(), 100, 1_000)

    @Test fun `adds up separate visits`() {
        assertEquals(
            mapOf("a" to 150L),
            total(Resumed("a", "x", 200), Paused("a", "x", 300), Resumed("a", "x", 400), Paused("a", "x", 450)),
        )
    }

    @Test fun `moving between two screens of one app is one visit`() {
        assertEquals(
            mapOf("a" to 200L),
            total(Resumed("a", "x", 200), Resumed("a", "y", 290), Paused("a", "x", 300), Paused("a", "y", 400)),
        )
    }

    @Test fun `clips to the window at both ends`() {
        assertEquals(mapOf("a" to 50L), total(Resumed("a", "x", 10), Paused("a", "x", 150)))
        assertEquals(mapOf("a" to 100L), total(Resumed("a", "x", 900)))
        assertEquals(emptyMap<String, Long>(), total(Resumed("a", "x", 10), Paused("a", "x", 50)))
    }

    @Test fun `screen off stops the clock`() {
        assertEquals(
            mapOf("a" to 100L),
            total(Resumed("a", "x", 200), AllStopped(300), Paused("a", "x", 310)),
        )
    }

    @Test fun `ignores a pause without a start`() {
        assertEquals(emptyMap<String, Long>(), total(Paused("a", "x", 300)))
    }
}
