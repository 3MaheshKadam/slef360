package dev.focusforge.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockPolicyTest {
    private val policy = BlockPolicy(essentialPackages = setOf("dialer", "settings"))
    private val selected = setOf("instagram", "youtube", "dialer")

    @Test fun `strict blocks selected apps only`() {
        assertTrue(policy.isBlocked("instagram", StudyMode.STRICT, selected, 1))
        assertFalse(policy.isBlocked("kindle", StudyMode.STRICT, selected, 1))
    }

    @Test fun `never blocks an essential app, even if it was selected`() {
        assertFalse(policy.isBlocked("dialer", StudyMode.STRICT, selected, 1))
    }

    @Test fun `access returns when time is up, even if nothing else has run`() {
        assertFalse(policy.isBlocked("instagram", StudyMode.STRICT, selected, 0))
    }

    @Test fun `normal mode blocks nothing`() {
        assertFalse(policy.isBlocked("instagram", StudyMode.NORMAL, selected, 1))
    }

    @Test fun `only strict hides the end button`() {
        assertFalse(StudyMode.STRICT.canEndInApp)
        assertTrue(StudyMode.DISCIPLINE.canEndInApp)
        assertTrue(StudyMode.NORMAL.canEndInApp)
    }
}
