package dev.focusforge.core

sealed interface UsageEvent {
    val atMs: Long

    data class Resumed(val packageName: String, val activity: String, override val atMs: Long) : UsageEvent
    data class Paused(val packageName: String, val activity: String, override val atMs: Long) : UsageEvent

    /** The screen turned off or the phone shut down, so nothing is in front any more. */
    data class AllStopped(override val atMs: Long) : UsageEvent
}

object UsageCalculator {
    /**
     * Foreground time for each app between [fromMs] and [toMs].
     *
     * Pass events from some hours before [fromMs] too, so that an app already open at the start of
     * the window is counted from the start of the window.
     */
    fun foregroundMs(events: List<UsageEvent>, fromMs: Long, toMs: Long): Map<String, Long> {
        val open = mutableMapOf<String, MutableSet<String>>()
        val since = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()

        fun close(packageName: String, atMs: Long) {
            open.remove(packageName)
            val start = since.remove(packageName) ?: return
            val counted = minOf(atMs, toMs) - maxOf(start, fromMs)
            if (counted > 0) totals.merge(packageName, counted, Long::plus)
        }

        for (event in events.sortedBy { it.atMs }) {
            when (event) {
                is UsageEvent.Resumed -> {
                    open.getOrPut(event.packageName) { mutableSetOf() } += event.activity
                    since.putIfAbsent(event.packageName, event.atMs)
                }
                is UsageEvent.Paused -> {
                    val activities = open[event.packageName] ?: continue
                    activities -= event.activity
                    if (activities.isEmpty()) close(event.packageName, event.atMs)
                }
                is UsageEvent.AllStopped -> open.keys.toList().forEach { close(it, event.atMs) }
            }
        }
        open.keys.toList().forEach { close(it, toMs) }
        return totals
    }
}
