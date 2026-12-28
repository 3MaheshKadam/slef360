package dev.focusforge.core

import dev.focusforge.core.BlockReason.DISCIPLINE
import dev.focusforge.core.BlockReason.STRICT_SESSION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockPolicyTest {
    private val policy = BlockPolicy(essentialPackages = setOf("dialer", "settings"))
    private val selected = setOf("instagram", "youtube", "dialer")

    private fun decide(app: String, mode: StudyMode, rule: DisciplineRule = DisciplineRule.Allow) =
        policy.decide(app, mode, selected, rule)

    @Test fun `strict blocks selected apps only, whatever their discipline rule`() {
        assertEquals(Decision.Block(STRICT_SESSION), decide("instagram", StudyMode.STRICT))
        assertEquals(Decision.Allow, decide("kindle", StudyMode.STRICT, DisciplineRule.Block))
    }

    @Test fun `never blocks an essential app`() {
        assertEquals(Decision.Allow, decide("dialer", StudyMode.STRICT))
        assertEquals(Decision.Allow, decide("dialer", StudyMode.DISCIPLINE, DisciplineRule.Block))
    }

    @Test fun `normal blocks nothing`() {
        assertEquals(Decision.Allow, decide("instagram", StudyMode.NORMAL, DisciplineRule.Block))
    }

    @Test fun `discipline follows each app's rule`() {
        fun discipline(rule: DisciplineRule) = decide("instagram", StudyMode.DISCIPLINE, rule)
        assertEquals(Decision.Allow, discipline(DisciplineRule.Allow))
        assertEquals(Decision.WatchShortVideos, discipline(DisciplineRule.NoShortVideos))
        assertEquals(Decision.AllowUntilLimit(1_800_000), discipline(DisciplineRule.DailyLimit(30)))
        assertEquals(Decision.Block(DISCIPLINE), discipline(DisciplineRule.Block))
    }

    @Test fun `only strict hides the end button`() {
        assertFalse(StudyMode.STRICT.canEndInApp)
        assertFalse(StudyMode.DISCIPLINE.canEndInApp)
        assertTrue(StudyMode.NORMAL.canEndInApp)
    }

    @Test fun `starting rules match the plan`() {
        fun default(app: String, selected: Boolean, game: Boolean) = DisciplineRule.default(app, selected, game)
        assertEquals(DisciplineRule.NoShortVideos, default("com.instagram.android", selected = false, game = false))
        assertEquals(DisciplineRule.NoShortVideos, default("com.google.android.youtube", selected = true, game = false))
        assertEquals(DisciplineRule.DailyLimit(30), default("bgmi", selected = true, game = true))
        assertEquals(DisciplineRule.Allow, default("bgmi", selected = false, game = true))
        assertEquals(DisciplineRule.Allow, default("news", selected = true, game = false))
    }

    @Test fun `rules survive being saved`() {
        listOf(DisciplineRule.Allow, DisciplineRule.NoShortVideos, DisciplineRule.Block, DisciplineRule.DailyLimit(45))
            .forEach { assertEquals(it, DisciplineRule.decode(it.encode())) }
        listOf("", "limit-0", "limit-x", "other").forEach { assertNull(it, DisciplineRule.decode(it)) }
    }
}
