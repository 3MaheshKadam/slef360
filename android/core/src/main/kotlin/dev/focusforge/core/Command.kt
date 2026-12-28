package dev.focusforge.core

/** Something the user can ask for in words, spoken or written. */
sealed interface Command {
    /** [mode] and [minutes] are null when they were not said. */
    data class Start(val mode: StudyMode?, val minutes: Int?, val topic: String) : Command
    data class StartPomodoro(
        val mode: StudyMode?,
        val focusMinutes: Int?,
        val breakMinutes: Int?,
        val rounds: Int?,
        val topic: String,
    ) : Command
    data class StartStopwatch(val topic: String) : Command
    data object End : Command
    data object TimeLeft : Command
    data object StudiedToday : Command
    data object NextRoutine : Command

    /** [name] is empty when only "my routine" was said. */
    data class SwitchRoutine(val name: String, val on: Boolean) : Command
}

/** Turns a sentence into a [Command] by looking for known words. What is left over is the topic. */
object CommandParser {
    /**
     * Picks from what speech recognition may have heard, the likeliest first. A guess that names a mode
     * wins, because a misheard "Strict" would otherwise end up in the topic.
     */
    fun parse(guesses: List<String>): Command? {
        val commands = guesses.mapNotNull(::parse)
        return commands.firstOrNull { !it.lacksMode } ?: commands.firstOrNull()
    }

    private val Command.lacksMode: Boolean
        get() = this is Command.Start && mode == null || this is Command.StartPomodoro && mode == null

    /** Null when the sentence is not a command. */
    fun parse(sentence: String): Command? {
        val said = Words(sentence)
        val first = said.words.firstOrNull() ?: return null
        val switch = said.indexOf(SWITCH).takeIf { it >= 0 && said.words.getOrNull(it + 1) in ON_OFF }
        return when {
            first in QUESTION || said.has("much", "long") -> question(said)
            said.has("next") && !said.has(START) -> Command.NextRoutine
            said.has(ROUTINE) && (switch != null || said.has(START)) -> {
                val off = switch != null && said.words[switch + 1] == "off"
                Command.SwitchRoutine(said.name(ROUTINE + SWITCH + ON_OFF + START), on = !off)
            }
            switch != null && said.words[switch + 1] == "off" -> Command.End
            switch != null -> start(said) ?: Command.SwitchRoutine(said.name(SWITCH + ON_OFF), on = true)
            said.has(START) -> start(said) ?: Command.Start(null, null, said.topic())
            said.words.take(3).any { it in STOP } -> Command.End
            said.has("left", "remaining") -> Command.TimeLeft
            else -> start(said)
        }
    }

    private fun question(said: Words): Command? = when {
        said.has("next") -> Command.NextRoutine
        said.has("left", "remaining", "end", "ends", "over", "finish", "finished", "done") -> Command.TimeLeft
        said.has("study", "studied", "studying", "focus", "focused", "focussed", "progress") -> Command.StudiedToday
        said.has("time", "long") -> Command.TimeLeft
        else -> null
    }

    /** Null without a mode, a timer or a length. */
    private fun start(said: Words): Command? {
        val modeAt = said.indexOf(MODES.keys)
        val mode = MODES[said.words.getOrNull(modeAt)]?.also { said.use(modeAt) }
        val stopwatchAt = said.words.indices.firstOrNull {
            said.words[it] == "stopwatch" || said.words[it] == "stop" && said.words.getOrNull(it + 1) == "watch"
        } ?: -1
        val pomodoroAt = said.indexOf(POMODORO)
        if (stopwatchAt >= 0) {
            said.use(stopwatchAt)
            if (said.words.getOrNull(stopwatchAt + 1) == "watch") said.use(stopwatchAt + 1)
            return Command.StartStopwatch(said.topic())
        }
        if (pomodoroAt >= 0) {
            said.use(pomodoroAt)
            val rounds = said.takeRounds()
            val breakMinutes = said.takeBreak()
            return Command.StartPomodoro(mode, said.takeMinutes(), breakMinutes, rounds, said.topic())
        }
        val minutes = said.takeMinutes()
        return if (mode == null && minutes == null) null else Command.Start(mode, minutes, said.topic())
    }

    private val START = setOf("start", "begin", "launch")
    private val STOP = setOf("stop", "end", "finish", "cancel", "quit")
    private val QUESTION = setOf("how", "what", "what's", "whats", "when")
    private val SWITCH = setOf("turn", "switch")
    private val ON_OFF = setOf("on", "off")
    private val ROUTINE = setOf("routine", "routines")
    private val POMODORO = setOf("pomodoro", "pomodoros", "pomodora", "promodoro")
    private val MODES = mapOf(
        "normal" to StudyMode.NORMAL,
        "discipline" to StudyMode.DISCIPLINE,
        "disciplined" to StudyMode.DISCIPLINE,
        "strict" to StudyMode.STRICT,
    )
}

private class Measure(val at: IntRange, val value: Int, val unit: String)

/** The words of a sentence. Each one is used for one purpose only. */
private class Words(sentence: String) {
    private val spoken = sentence
        .replace(Regex("(\\d)-?(?=(min|hour|hr|round)|[hm]\\b)", RegexOption.IGNORE_CASE), "$1 ")
        .split(Regex("\\s+"))
        .map { it.trim(',', '.', '?', '!', ':', ';', '"') }
        .filter { it.isNotEmpty() }
    val words = spoken.map { it.lowercase().replace('\u2019', '\'') }
    private val used = mutableSetOf<Int>()

    fun has(vararg any: String) = any.any { it in words }
    fun has(any: Set<String>) = any.any { it in words }
    fun indexOf(any: Set<String>) = words.indexOfFirst { it in any }
    fun use(index: Int) {
        used += index
    }

    /** What follows "topic" or "study", or otherwise every word nothing else has used. */
    fun topic(): String {
        val marker = words.indices.firstOrNull { it !in used && words[it] in MARKERS } ?: -1
        return words.indices.filter { it > marker && it !in used }
            .dropWhile { words[it] in FILLERS }.dropLastWhile { words[it] in FILLERS }
            .joinToString(" ") { spoken[it] }
    }

    fun name(without: Set<String>): String =
        words.indices.filter { words[it] !in without && words[it] !in FILLERS }.joinToString(" ") { spoken[it] }

    fun takeRounds(): Int? = measures().firstOrNull { it.unit == ROUNDS }?.let(::take)

    /** "5 minute break" or "break of 5 minutes". Between two lengths, the break is the shorter one. */
    fun takeBreak(): Int? {
        val at = words.indexOfFirst { it == "break" || it == "breaks" }
        if (at < 0) return null
        use(at)
        val lengths = measures().filter { it.unit == MINUTES }
        val before = lengths.find { it.at.last == at - 1 }
        val after = lengths.find { length -> length.at.first > at && (at + 1..<length.at.first).all { words[it] in FILLERS } }
        return listOfNotNull(before, after).minByOrNull { it.value }?.let(::take)
    }

    /** All lengths together, as in "1 hour 30 minutes". A bare number counts when it follows a command word. */
    fun takeMinutes(): Int? {
        val lengths = measures().filter { it.unit == MINUTES }
        if (lengths.isNotEmpty()) return lengths.sumOf(::take)
        val bare = words.indices.firstOrNull { index ->
            index > 0 && index !in used && (index - 1 in used || words[index - 1] in FILLERS) &&
                words[index].toIntOrNull() != null
        } ?: return null
        use(bare)
        return words[bare].toInt()
    }

    private fun take(measure: Measure): Int {
        used += measure.at
        return measure.value
    }

    private fun measures(): List<Measure> {
        val found = mutableListOf<Measure>()
        var index = 0
        while (index < words.size) {
            val measure = measureAt(index)
            if (measure != null && measure.at.none { it in used }) {
                found += measure
                index = measure.at.last + 1
            } else {
                index++
            }
        }
        return found
    }

    private fun measureAt(start: Int): Measure? {
        var (value, next) = numberAt(start) ?: return null
        fun halfFollows() = words.getOrNull(next) == "and" && words.getOrNull(next + 1) == "a" &&
            words.getOrNull(next + 2) == "half"
        if (halfFollows()) {
            value += 0.5
            next += 3
        }
        val unit = words.getOrNull(next) ?: return null
        val scale = when (unit) {
            in HOUR_WORDS -> 60
            in MINUTE_WORDS -> 1
            in ROUND_WORDS -> return Measure(start..next, value.toInt(), ROUNDS)
            else -> return null
        }
        next++
        if (scale == 60 && halfFollows()) {
            value += 0.5
            next += 3
        }
        return Measure(start..<next, (value * scale).coerceAtMost(100_000.0).toInt(), MINUTES)
    }

    /** The number and the index after it. */
    private fun numberAt(index: Int): Pair<Double, Int>? {
        val word = words[index]
        val following = words.getOrNull(index + 1)
        if (word == "half") return 0.5 to if (following == "a" || following == "an") index + 2 else index + 1
        if (word == "a" || word == "an") return 1.0 to index + 1
        word.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { return it to index + 1 }
        val tens = TENS.indexOf(word)
        if (tens >= 0) {
            val ones = SMALL.indexOf(following).takeIf { it in 1..9 }
            return (tens + 2) * 10.0 + (ones ?: 0) to if (ones == null) index + 1 else index + 2
        }
        return SMALL.indexOf(word).takeIf { it >= 0 }?.let { it.toDouble() to index + 1 }
    }

    private companion object {
        const val MINUTES = "minutes"
        const val ROUNDS = "rounds"
        val HOUR_WORDS = setOf("hour", "hours", "hr", "hrs", "h")
        val MINUTE_WORDS = setOf("minute", "minutes", "min", "mins", "m")
        val ROUND_WORDS = setOf("round", "rounds", "cycle", "cycles")
        val MARKERS = setOf("topic", "about", "study", "studying", "learn", "learning")
        val FILLERS = setOf(
            "a", "an", "and", "at", "begin", "can", "each", "every", "focus", "for", "hey", "i", "in", "is", "it", "launch",
            "me", "mode", "my", "now", "of", "on", "please", "session", "start", "switch", "the", "timer", "to", "turn", "with",
            "you",
        )
        val SMALL = listOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven",
            "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
        )
        val TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    }
}
