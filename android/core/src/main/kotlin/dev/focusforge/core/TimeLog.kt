package dev.focusforge.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** What the time of a session went into. The names are stored, so they must not change. */
enum class TimeKind(val isProductive: Boolean) {
    STUDY(true),
    PROJECT(true),
    INTERVIEW(true),
    APPLICATIONS(true),
    QUIET(false),
    WASTED(false),
    OFFICE(false),
}

/** How the user divides the [totalMinutes] of one session. It can never hold more than that. */
data class TimeSplit(val totalMinutes: Int, val minutes: Map<TimeKind, Int> = emptyMap()) {
    val leftMinutes: Int get() = totalMinutes - minutes.values.sum()

    init {
        require(minutes.values.all { it >= 0 } && leftMinutes >= 0) { "More time than the session lasted" }
    }

    /** Changes one kind by [change] minutes, as far as the time that is left allows. */
    fun adjusted(kind: TimeKind, change: Int): TimeSplit {
        val now = minutes[kind] ?: 0
        return with(kind, (now + change).coerceIn(0, now + leftMinutes))
    }

    /** Gives [kind] the time that is left. When a single other kind has it all, it moves over. */
    fun filled(kind: TimeKind): TimeSplit {
        val used = minutes.filterValues { it > 0 }
        return when {
            leftMinutes > 0 -> adjusted(kind, leftMinutes)
            used.size == 1 -> TimeSplit(totalMinutes, mapOf(kind to totalMinutes))
            else -> this
        }
    }

    private fun with(kind: TimeKind, amount: Int) = copy(minutes = (minutes + (kind to amount)).filterValues { it > 0 })
}

/** Where the time of all finished sessions went, in milliseconds for each day. */
class TimeLog(private val byDay: Map<Long, Map<TimeKind, Long>>, private val unsplitByDay: Map<Long, Long>) {
    val productiveByDay: Map<Long, Long> =
        byDay.mapValues { (_, kinds) -> kinds.filterKeys { it.isProductive }.values.sum() }

    /** Null before the first session. */
    val firstDay: Long? = (byDay.keys + unsplitByDay.keys).minOrNull()

    fun of(kind: TimeKind, days: LongRange): Long = byDay.filterKeys { it in days }.values.sumOf { it[kind] ?: 0L }
    fun productive(days: LongRange): Long = productiveByDay.filterKeys { it in days }.values.sum()
    fun unsplit(days: LongRange): Long = unsplitByDay.filterKeys { it in days }.values.sum()

    /** The goal for the days of [days] that have come, counted from the first session. */
    fun goalSoFar(days: LongRange, dailyTargetMs: Long, today: Long): Long {
        val from = maxOf(days.first, firstDay ?: today)
        return (minOf(days.last, today) - from + 1).coerceAtLeast(1) * dailyTargetMs
    }
}

object Periods {
    const val HALF_YEAR_WEEKS = 26

    /** Monday to Sunday. */
    fun week(day: Long): LongRange {
        val monday = LocalDate.ofEpochDay(day).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        return monday..monday + 6
    }

    fun month(day: Long): LongRange {
        val date = LocalDate.ofEpochDay(day)
        return date.withDayOfMonth(1).toEpochDay()..date.with(TemporalAdjusters.lastDayOfMonth()).toEpochDay()
    }

    /** The last 26 weeks, oldest first. The last one is the week of [today]. */
    fun halfYear(today: Long): List<LongRange> =
        (HALF_YEAR_WEEKS - 1 downTo 0).map { week(today - 7L * it) }

    /** Weeks or months from the one of [today] back to the one of [first]. */
    fun back(today: Long, first: Long, period: (Long) -> LongRange): List<LongRange> =
        generateSequence(period(today)) { period(it.first - 1) }.takeWhile { it.last >= first }.toList()
}
