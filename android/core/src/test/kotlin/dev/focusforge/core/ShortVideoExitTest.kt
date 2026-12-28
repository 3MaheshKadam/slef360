package dev.focusforge.core

import dev.focusforge.core.ShortVideoExit.Action.BACK
import dev.focusforge.core.ShortVideoExit.Action.HOME
import dev.focusforge.core.ShortVideoExit.Action.WAIT
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortVideoExitTest {
    private val exit = ShortVideoExit()

    @Test fun `presses back once and gives the app time to react`() {
        assertEquals(BACK, exit.onPlayerSeen(10_000))
        assertEquals(WAIT, exit.onPlayerSeen(10_100))
        assertEquals(WAIT, exit.onPlayerSeen(10_600))
    }

    @Test fun `goes home when back does not help`() {
        assertEquals(listOf(BACK, BACK, BACK, HOME), listOf(10_000L, 11_000L, 12_000L, 13_000L).map(exit::onPlayerSeen))
    }

    @Test fun `opening reels now and then only ever goes back`() {
        assertEquals(List(5) { BACK }, List(5) { exit.onPlayerSeen(10_000L + it * 7_000) })
    }
}
