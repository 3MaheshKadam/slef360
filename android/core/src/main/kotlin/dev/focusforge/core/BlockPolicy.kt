package dev.focusforge.core

/** Decides whether an app may stay open. It fails open: with no running session nothing is blocked. */
class BlockPolicy(
    /** Phone, emergency, settings, launcher, keyboard and FocusForge itself. Never blocked. */
    private val essentialPackages: Set<String>,
) {
    fun isBlocked(
        packageName: String,
        mode: StudyMode,
        selectedPackages: Set<String>,
        remainingMs: Long,
    ): Boolean =
        remainingMs > 0 &&
            mode != StudyMode.NORMAL &&
            packageName in selectedPackages &&
            packageName !in essentialPackages
}
