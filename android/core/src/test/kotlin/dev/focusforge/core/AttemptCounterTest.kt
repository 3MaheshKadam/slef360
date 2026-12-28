package dev.focusforge.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttemptCounterTest {
    private val counter = AttemptCounter()

    @Test fun `several events from one launch count once`() {
        assertTrue(counter.onBlockedApp("instagram", 10_000))
        assertFalse(counter.onBlockedApp("instagram", 10_200))
        assertFalse(counter.onBlockedApp("instagram", 12_500))
    }

    @Test fun `opening it again from the home screen counts again`() {
        assertTrue(counter.onBlockedApp("instagram", 10_000))
        counter.onAllowedApp()
        assertTrue(counter.onBlockedApp("instagram", 12_000))
    }

    @Test fun `a late home screen event during the launch does not count twice`() {
        assertTrue(counter.onBlockedApp("instagram", 10_000))
        counter.onAllowedApp()
        assertFalse(counter.onBlockedApp("instagram", 10_300))
    }

    @Test fun `opening it again after a pause counts again`() {
        assertTrue(counter.onBlockedApp("instagram", 10_000))
        assertTrue(counter.onBlockedApp("instagram", 15_000))
    }

    @Test fun `two different apps are two attempts`() {
        assertTrue(counter.onBlockedApp("instagram", 10_000))
        assertTrue(counter.onBlockedApp("youtube", 10_100))
    }

    @Test fun `a new session starts fresh`() {
        assertTrue(counter.onBlockedApp("instagram", 10_000))
        counter.reset()
        assertTrue(counter.onBlockedApp("instagram", 10_100))
    }
}
