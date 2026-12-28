package dev.focusforge.core

object ShortVideos {
    /**
     * Names these apps give to their full-screen Reels and Shorts players. They are not public, so an
     * app update can change them; blocking the whole app is the fallback.
     */
    val PLAYER_VIEWS: Map<String, List<String>> = mapOf(
        "com.instagram.android" to listOf("clips_viewer_view_pager"),
        "com.google.android.youtube" to listOf("reel_recycler", "reel_player_page_container", "reel_watch_player"),
    )

    fun name(packageName: String): String =
        if (packageName == "com.instagram.android") "Reels" else "Shorts"
}

/**
 * Leaves a Reels or Shorts player with the Back button, so that messages and normal videos stay
 * within reach. If Back does not get out of it, goes to the home screen.
 */
class ShortVideoExit(
    private val settleMs: Long = 700,
    private val windowMs: Long = 6_000,
    private val maxBacks: Int = 3,
) {
    enum class Action { WAIT, BACK, HOME }

    private val backs = ArrayDeque<Long>()

    /** Call each time a player is seen on screen. */
    fun onPlayerSeen(elapsedMs: Long): Action {
        if (backs.isNotEmpty() && elapsedMs - backs.last() < settleMs) return Action.WAIT
        while (backs.isNotEmpty() && elapsedMs - backs.first() > windowMs) backs.removeFirst()
        if (backs.size >= maxBacks) {
            backs.clear()
            return Action.HOME
        }
        backs.addLast(elapsedMs)
        return Action.BACK
    }
}
