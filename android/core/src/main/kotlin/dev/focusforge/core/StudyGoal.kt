package dev.focusforge.core

object StudyGoal {
    /**
     * Days in a row that reached the target. Today adds to the streak once it is reached, and does
     * not break it before then.
     */
    fun streak(studiedMsByDay: Map<Long, Long>, targetMs: Long, today: Long): Int {
        fun reached(day: Long) = (studiedMsByDay[day] ?: 0L) >= targetMs
        var day = if (reached(today)) today else today - 1
        var streak = 0
        while (reached(day)) {
            streak++
            day--
        }
        return streak
    }

    /** The most days in a row that ever reached the target. */
    fun longestStreak(studiedMsByDay: Map<Long, Long>, targetMs: Long): Int {
        var longest = 0
        var run = 0
        var last: Long? = null
        for (day in studiedMsByDay.filterValues { it >= targetMs }.keys.sorted()) {
            run = if (last == day - 1) run + 1 else 1
            longest = maxOf(longest, run)
            last = day
        }
        return longest
    }
}
