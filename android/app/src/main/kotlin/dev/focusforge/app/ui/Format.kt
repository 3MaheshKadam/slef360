package dev.focusforge.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Rounds up, so that a 15-minute session opens on 15:00 and shows 00:00 only when it is over. */
fun countdown(ms: Long): String = timer((ms + 999) / 1_000)

/** Counts up, so only full seconds show. */
fun stopwatch(ms: Long): String = timer(ms / 1_000)

private fun timer(seconds: Long): String {
    val hours = seconds / 3_600
    val rest = String.format(Locale.ROOT, "%02d:%02d", seconds % 3_600 / 60, seconds % 60)
    return if (hours > 0) "$hours:$rest" else rest
}

/** Like [duration], for figures that may well be zero. */
fun shortDuration(ms: Long): String = if (ms < 60_000) "0 min" else duration(ms)

fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> "under 1 min"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

fun clockTime(ms: Long): String = format(ms, "h:mm a")

fun dayAndTime(ms: Long): String = format(ms, "EEE d MMM, h:mm a")

/** For a time in the next days. */
fun soon(ms: Long): String {
    val zone = ZoneId.systemDefault()
    val away = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay() - LocalDate.now(zone).toEpochDay()
    return when (away) {
        0L -> "today ${clockTime(ms)}"
        1L -> "tomorrow ${clockTime(ms)}"
        else -> dayAndTime(ms)
    }
}

fun timeOfDay(minute: Int): String =
    DateTimeFormatter.ofPattern("h:mm a").format(LocalTime.ofSecondOfDay(minute * 60L))

fun day(epochDay: Long): String =
    DateTimeFormatter.ofPattern("EEE d MMM").format(LocalDate.ofEpochDay(epochDay))

fun weekday(epochDay: Long): String = DateTimeFormatter.ofPattern("EEE").format(LocalDate.ofEpochDay(epochDay))

fun dayRange(days: LongRange): String {
    val format = DateTimeFormatter.ofPattern("d MMM")
    return "${format.format(LocalDate.ofEpochDay(days.first))} to ${format.format(LocalDate.ofEpochDay(days.last))}"
}

fun count(n: Int, noun: String): String = if (n == 1) "1 $noun" else "$n ${noun}s"

private fun format(ms: Long, pattern: String): String =
    DateTimeFormatter.ofPattern(pattern).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
