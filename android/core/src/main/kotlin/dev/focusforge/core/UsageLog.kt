package dev.focusforge.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class AppKind { DISTRACTING, PRODUCTIVE, OTHER }

/** Average screen time for one day, over the days that were recorded. */
data class DailyUsage(
    val recordedDays: Int,
    val perApp: Map<String, Long>,
    /** In whole minutes that add up to [totalMs]. */
    val perKind: Map<AppKind, Long>,
) {
    val totalMs: Long get() = perKind.values.sum()
    fun of(kind: AppKind): Long = perKind[kind] ?: 0L
}

/** One finished week, Monday to Sunday. Comparisons are null when too few days are known. */
data class WeekReport(
    val days: LongRange,
    val usage: DailyUsage,
    val previous: DailyUsage?,
    val before: DailyUsage?,
)

/**
 * Screen time by day and app. A day that is missing was not recorded, which is not the same as a day
 * without screen time, so it is left out of every average.
 */
class UsageLog(private val days: Map<Long, Map<String, Long>>, private val kindOf: (String) -> AppKind) {
    fun on(day: Long): DailyUsage? = average(day..day)

    fun average(range: LongRange): DailyUsage? {
        val recorded = days.filterKeys { it in range }.values
        if (recorded.isEmpty()) return null
        val perApp = recorded.flatMap { it.entries }
            .groupBy({ it.key }, { it.value })
            .mapValues { (_, times) -> times.sum() / recorded.size }
        val perKind = perApp.entries
            .groupBy({ kindOf(it.key) }, { it.value })
            .mapValues { it.value.sum() }
            .let(::wholeMinutes)
        return DailyUsage(recorded.size, perApp, perKind)
    }

    /** Null until enough days are known to make a fair comparison. */
    fun comparable(range: LongRange): DailyUsage? = average(range)?.takeIf { it.recordedDays >= ENOUGH_DAYS }

    /** Finished weeks with at least one recorded day, newest first. */
    fun weeks(today: Long, installDay: Long): List<WeekReport> {
        val first = days.keys.minOrNull() ?: return emptyList()
        return generateSequence(monday(today) - 7) { it - 7 }
            .takeWhile { it + 6 >= first }
            .mapNotNull { monday ->
                val usage = average(monday..monday + 6) ?: return@mapNotNull null
                WeekReport(
                    days = monday..monday + 6,
                    usage = usage,
                    previous = comparable(monday - 7..monday - 1),
                    before = if (monday >= installDay) comparable(first..installDay - 1) else null,
                )
            }
            .toList()
    }

    companion object {
        const val ENOUGH_DAYS = 3

        /** Null when there was too little before to say anything useful. */
        fun changePercent(nowMs: Long, beforeMs: Long): Int? =
            if (beforeMs < 60_000) null else ((nowMs - beforeMs) * 100.0 / beforeMs).roundToInt()

        /**
         * Rounds to minutes so that the parts still add up to the total. The minutes lost by rounding
         * down go to the parts that lost the most.
         */
        private fun wholeMinutes(parts: Map<AppKind, Long>): Map<AppKind, Long> {
            val missing = (parts.values.sum() / 60_000 - parts.values.sumOf { it / 60_000 }).toInt()
            val roundedUp = parts.entries.sortedByDescending { it.value % 60_000 }.take(missing).map { it.key }
            return parts.mapValues { (kind, ms) -> (ms / 60_000 + if (kind in roundedUp) 1 else 0) * 60_000 }
        }

        private fun monday(day: Long): Long =
            LocalDate.ofEpochDay(day).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
    }
}
