package dev.focusforge.core

enum class BadgeKind { FOCUS_HOURS, STREAK_DAYS, SESSIONS }

data class Badge(val kind: BadgeKind, val goal: Int, val share: Float) {
    val isEarned: Boolean get() = share >= 1f
}

object Badges {
    private val GOALS = mapOf(
        BadgeKind.FOCUS_HOURS to listOf(1, 10, 25, 50, 100, 250),
        BadgeKind.STREAK_DAYS to listOf(3, 7, 14, 30, 100),
        BadgeKind.SESSIONS to listOf(5, 25, 50, 100, 250),
    )

    fun all(focusMs: Long, longestStreak: Int, completedSessions: Int): List<Badge> =
        GOALS.flatMap { (kind, goals) ->
            val reached = when (kind) {
                BadgeKind.FOCUS_HOURS -> focusMs / 3_600_000f
                BadgeKind.STREAK_DAYS -> longestStreak.toFloat()
                BadgeKind.SESSIONS -> completedSessions.toFloat()
            }
            goals.map { Badge(kind, it, (reached / it).coerceAtMost(1f)) }
        }

    /** The one to work towards for each kind, or the last one when all are earned. */
    fun next(all: List<Badge>): List<Badge> =
        all.groupBy { it.kind }.values.map { badges -> badges.firstOrNull { !it.isEarned } ?: badges.last() }
}
