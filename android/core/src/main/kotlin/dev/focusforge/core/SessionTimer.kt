package dev.focusforge.core

/**
 * One reading of the phone's clocks.
 *
 * [wallMs] is the date and time the user can change. [elapsedMs] counts from boot, keeps running
 * while the phone sleeps and cannot be changed, but starts again from zero after a restart.
 * [bootCount] tells the two situations apart.
 */
data class ClockReading(val wallMs: Long, val elapsedMs: Long, val bootCount: Int)

/** When a session ends, written against both clocks so that it survives a restart. */
data class SessionTimer(
    val plannedMs: Long,
    val endsAtWallMs: Long,
    val endsAtElapsedMs: Long,
    val bootCount: Int,
) {
    /**
     * Within one boot this ignores the wall clock, so changing the phone's time cannot shorten a
     * session. After a restart only the wall clock is left; the result is capped at the planned
     * length so that a clock set backwards cannot lock apps for longer than was agreed.
     */
    fun remainingMs(now: ClockReading): Long {
        val left =
            if (now.bootCount == bootCount) endsAtElapsedMs - now.elapsedMs
            else endsAtWallMs - now.wallMs
        return left.coerceIn(0, plannedMs)
    }

    fun isExpired(now: ClockReading): Boolean = remainingMs(now) == 0L

    /** Ties the remaining time to the current boot. Call after a restart. */
    fun reanchored(now: ClockReading): SessionTimer {
        if (now.bootCount == bootCount) return this
        val left = remainingMs(now)
        return copy(
            endsAtWallMs = if (left == 0L) endsAtWallMs else now.wallMs + left,
            endsAtElapsedMs = now.elapsedMs + left,
            bootCount = now.bootCount,
        )
    }

    companion object {
        fun start(plannedMs: Long, now: ClockReading): SessionTimer {
            require(plannedMs > 0) { "A session needs a length" }
            return SessionTimer(
                plannedMs = plannedMs,
                endsAtWallMs = now.wallMs + plannedMs,
                endsAtElapsedMs = now.elapsedMs + plannedMs,
                bootCount = now.bootCount,
            )
        }
    }
}
