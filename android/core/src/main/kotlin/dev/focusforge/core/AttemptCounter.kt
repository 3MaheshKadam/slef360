package dev.focusforge.core

/**
 * Turns the stream of "this app is now in front" events into distinct attempts.
 *
 * Android sends several events for one launch, and the blocked app can send a late one after the
 * blocking screen has already covered it. Those must not count again. Opening the app again from
 * the home screen, or after a pause, must.
 */
class AttemptCounter(
    private val burstMs: Long = 1_000,
    private val quietMs: Long = 5_000,
) {
    private var lastBlocked: String? = null
    private var lastCountedAt = 0L
    private var lastSeenAt = 0L
    private var leftSinceCount = false

    /** Call for apps that are allowed, except FocusForge's own screens. */
    fun onAllowedApp() {
        leftSinceCount = true
    }

    /** Returns true when this event is a new attempt. */
    fun onBlockedApp(packageName: String, elapsedMs: Long): Boolean {
        val isNew = when {
            packageName != lastBlocked -> true
            elapsedMs - lastCountedAt < burstMs -> false
            leftSinceCount -> true
            else -> elapsedMs - lastSeenAt >= quietMs
        }
        lastSeenAt = elapsedMs
        if (isNew) {
            lastBlocked = packageName
            lastCountedAt = elapsedMs
            leftSinceCount = false
        }
        return isNew
    }

    fun reset() {
        lastBlocked = null
        leftSinceCount = false
    }
}
