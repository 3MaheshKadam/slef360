package dev.focusforge.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** When a routine repeats. An end at or before the start means the next morning. */
data class RoutineTimes(
    val id: String,
    /** The days it starts on. */
    val days: Set<DayOfWeek>,
    val start: LocalTime,
    val end: LocalTime,
    val mode: StudyMode,
)

/** One run of a routine. */
data class Occurrence(val routineId: String, val mode: StudyMode, val startMs: Long, val endMs: Long)

object RoutinePlan {
    /** Runs that cover [nowMs], the one to follow first: the strictest, then the one that started first. */
    fun activeAt(routines: List<RoutineTimes>, nowMs: Long, zone: ZoneId): List<Occurrence> {
        val today = dateOf(nowMs, zone)
        return routines
            .flatMap { listOfNotNull(it.on(today.minusDays(1), zone), it.on(today, zone)) }
            .filter { nowMs >= it.startMs && nowMs < it.endMs }
            .sortedWith(compareByDescending<Occurrence> { it.mode }.thenBy { it.startMs }.thenBy { it.routineId })
    }

    /** The next run to begin after [nowMs], or null when there are no routines. */
    fun next(routines: List<RoutineTimes>, nowMs: Long, zone: ZoneId): Occurrence? {
        val today = dateOf(nowMs, zone)
        return routines
            .flatMap { routine -> (0L..7L).mapNotNull { routine.on(today.plusDays(it), zone) } }
            .filter { it.startMs > nowMs }
            .minWithOrNull(compareBy<Occurrence> { it.startMs }.thenByDescending { it.mode })
    }

    private fun RoutineTimes.on(date: LocalDate, zone: ZoneId): Occurrence? {
        if (date.dayOfWeek !in days) return null
        val endDate = if (end > start) date else date.plusDays(1)
        return Occurrence(
            routineId = id,
            mode = mode,
            startMs = date.atTime(start).atZone(zone).toInstant().toEpochMilli(),
            endMs = endDate.atTime(end).atZone(zone).toInstant().toEpochMilli(),
        )
    }

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
}
