package dev.focusforge.core

import kotlin.random.Random

data class AskableQuestion(val id: String, val isWeak: Boolean, val lastAskedAtMs: Long?)

object InterviewPicker {
    /** Weak questions first, then ones never asked, then those asked longest ago. */
    fun pick(questions: List<AskableQuestion>, count: Int, random: Random = Random): List<String> =
        questions
            .shuffled(random)
            .sortedWith(compareByDescending<AskableQuestion> { it.isWeak }.thenBy { it.lastAskedAtMs ?: 0L })
            .take(count)
            .map { it.id }
            .shuffled(random)
}
