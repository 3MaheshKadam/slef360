package dev.focusforge.core

/** What Discipline Mode does with one app. */
sealed interface DisciplineRule {
    data object Allow : DisciplineRule

    /** Blocks Reels or Shorts and leaves the rest of the app open. */
    data object NoShortVideos : DisciplineRule

    data class DailyLimit(val minutes: Int) : DisciplineRule

    data object Block : DisciplineRule

    fun encode(): String = when (this) {
        Allow -> "allow"
        NoShortVideos -> "no-short-videos"
        is DailyLimit -> "limit-$minutes"
        Block -> "block"
    }

    companion object {
        const val DEFAULT_GAME_MINUTES = 30

        /** Null for text this version does not know. */
        fun decode(text: String): DisciplineRule? = when (text) {
            "allow" -> Allow
            "no-short-videos" -> NoShortVideos
            "block" -> Block
            else -> text.removePrefix("limit-").toIntOrNull()?.takeIf { it > 0 }?.let(::DailyLimit)
        }

        /** Reels and Shorts are blocked in Discipline Mode without choosing anything; games once selected. */
        fun default(packageName: String, isSelected: Boolean, isGame: Boolean): DisciplineRule = when {
            packageName in ShortVideos.PLAYER_VIEWS -> NoShortVideos
            isSelected && isGame -> DailyLimit(DEFAULT_GAME_MINUTES)
            else -> Allow
        }
    }
}
