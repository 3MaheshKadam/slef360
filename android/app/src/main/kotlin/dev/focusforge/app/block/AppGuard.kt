package dev.focusforge.app.block

import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.ModeSettings
import dev.focusforge.app.data.ModeStore
import dev.focusforge.app.data.PhoneClock
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.core.AttemptCounter
import dev.focusforge.core.BlockPolicy
import dev.focusforge.core.Decision
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** One try to open something blocked. There is no session when Discipline Mode is on by itself. */
data class Attempt(val sessionId: String?)

/** What to do about the app in front. Used from the main thread only. */
class AppGuard(
    private val sessions: SessionRepository,
    private val modes: StateFlow<ModeSettings>,
    private val apps: InstalledApps,
    private val clock: PhoneClock,
) {
    @Inject constructor(sessions: SessionRepository, modes: ModeStore, apps: InstalledApps, clock: PhoneClock) :
        this(sessions, modes.settings, apps, clock)

    private val counter = AttemptCounter()
    private var countedSessionId: String? = null

    // Discipline Mode asks several times a second, so look these up once per session or settings change.
    private var policyFor: Pair<String?, ModeSettings>? = null
    private var policy = BlockPolicy(emptySet())
    private val games = mutableMapOf<String, Boolean>()

    /** A session counts only while it has time left, so access returns even if nothing has settled yet. */
    private fun runningSession(): SessionRow? = sessions.active.value?.takeIf { sessions.remaining(it) > 0 }

    /** A plain study timer does not switch Discipline Mode off. */
    fun mode(): StudyMode = maxOf(runningSession()?.mode ?: StudyMode.NORMAL, modes.value.everyday)

    /** [isOpening] is false when the app was already in front and is only being checked again. */
    fun decide(packageName: String, isOpening: Boolean = true): Decision {
        val session = runningSession()
        val key = session?.id to modes.value
        if (key != policyFor) {
            policyFor = key
            policy = BlockPolicy(apps.essentialPackages())
        }
        val decision = when (val mode = mode()) {
            StudyMode.NORMAL -> Decision.Allow
            else -> policy.decide(
                packageName,
                mode,
                strictPackages = session?.blockedPackages.orEmpty(),
                rule = if (mode == StudyMode.DISCIPLINE) rule(packageName) else DisciplineRule.Allow,
            )
        }
        if (isOpening && decision == Decision.Allow) counter.onAllowedApp()
        return decision
    }

    /** Null when this block belongs to an attempt that was already counted. */
    fun newAttempt(packageName: String): Attempt? {
        val sessionId = runningSession()?.id
        if (sessionId != countedSessionId) {
            countedSessionId = sessionId
            counter.reset()
        }
        return if (counter.onBlockedApp(packageName, clock.read().elapsedMs)) Attempt(sessionId) else null
    }

    private fun rule(packageName: String) =
        modes.value.rule(packageName, games.getOrPut(packageName) { apps.isGame(packageName) })
}
