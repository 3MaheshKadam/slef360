package dev.focusforge.core

/** Where a topic stands. Days are counted as in LocalDate.toEpochDay. */
data class RevisionState(val anchorDay: Long, val step: Int, val dueDay: Long)

/** Reviews a topic a set number of [days] after it was studied. */
class RevisionPlan(val days: List<Int> = DEFAULT_DAYS) {
    init {
        require(isValid(days)) { "Days must be positive and rising" }
    }

    fun start(today: Long) = RevisionState(anchorDay = today, step = 0, dueDay = today + days.first())

    /**
     * The state after reviewing today, or null when the last review is done. Low confidence starts
     * the plan again. A late review never leaves the next one in the past.
     */
    fun afterReview(state: RevisionState, confidence: Int, today: Long): RevisionState? {
        if (isWeak(confidence)) return start(today)
        val next = state.step + 1
        if (next >= days.size) return null
        return state.copy(step = next, dueDay = maxOf(state.anchorDay + days[next], today + 1))
    }

    companion object {
        val DEFAULT_DAYS = listOf(1, 3, 7, 14, 30)

        fun isWeak(confidence: Int) = confidence <= 2

        /** Reads text such as "1, 3, 7". Null when it is not a usable plan. */
        fun parse(text: String): List<Int>? {
            val days = text.split(',').map { it.trim().toIntOrNull() ?: return null }
            return days.takeIf(::isValid)
        }

        private fun isValid(days: List<Int>) =
            days.isNotEmpty() && days.first() > 0 && days.last() <= 365 && days.zipWithNext().all { (a, b) -> a < b }
    }
}
