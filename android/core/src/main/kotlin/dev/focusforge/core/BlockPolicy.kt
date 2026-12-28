package dev.focusforge.core

enum class BlockReason { STRICT_SESSION, DISCIPLINE, DAILY_LIMIT }

sealed interface Decision {
    data object Allow : Decision

    data class Block(val reason: BlockReason) : Decision

    /** Open until today's use reaches the limit. */
    data class AllowUntilLimit(val limitMs: Long) : Decision

    /** Open, except for its Reels or Shorts player. */
    data object WatchShortVideos : Decision
}

/** Decides what happens to the app in front. It fails open: anything not chosen stays allowed. */
class BlockPolicy(
    /** Phone, emergency, settings, launcher, keyboard and FocusForge itself. Never blocked. */
    private val essentialPackages: Set<String>,
) {
    /** [mode] is the mode in force now, so STRICT means a Strict session with time left. */
    fun decide(
        packageName: String,
        mode: StudyMode,
        strictPackages: Set<String>,
        rule: DisciplineRule,
    ): Decision = when {
        packageName in essentialPackages -> Decision.Allow
        mode == StudyMode.STRICT ->
            if (packageName in strictPackages) Decision.Block(BlockReason.STRICT_SESSION) else Decision.Allow
        mode == StudyMode.DISCIPLINE -> when (rule) {
            DisciplineRule.Allow -> Decision.Allow
            DisciplineRule.NoShortVideos -> Decision.WatchShortVideos
            DisciplineRule.Block -> Decision.Block(BlockReason.DISCIPLINE)
            is DisciplineRule.DailyLimit -> Decision.AllowUntilLimit(rule.minutes * 60_000L)
        }
        else -> Decision.Allow
    }
}
