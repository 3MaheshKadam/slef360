package dev.focusforge.app.block

import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.PhoneClock
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.core.AttemptCounter
import dev.focusforge.core.BlockPolicy
import javax.inject.Inject

/** What to do about the app that just came to the front. Used from the main thread only. */
class AppGuard @Inject constructor(
    private val sessions: SessionRepository,
    private val apps: InstalledApps,
    private val clock: PhoneClock,
) {
    data class Verdict(val sessionId: String, val isNewAttempt: Boolean)

    private val counter = AttemptCounter()
    private var sessionId: String? = null
    private var policy = BlockPolicy(emptySet())

    /** Returns null when the app may stay open. */
    fun onAppInFront(packageName: String): Verdict? {
        val session = sessions.active.value ?: return null
        if (session.id != sessionId) {
            sessionId = session.id
            counter.reset()
            policy = BlockPolicy(apps.essentialPackages())
        }
        val blocked = policy.isBlocked(
            packageName, session.mode, session.blockedPackages, sessions.remaining(session),
        )
        if (!blocked) {
            counter.onAllowedApp()
            return null
        }
        return Verdict(session.id, counter.onBlockedApp(packageName, clock.read().elapsedMs))
    }
}
