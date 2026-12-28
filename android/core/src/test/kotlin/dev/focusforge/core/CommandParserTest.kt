package dev.focusforge.core

import dev.focusforge.core.StudyMode.DISCIPLINE
import dev.focusforge.core.StudyMode.NORMAL
import dev.focusforge.core.StudyMode.STRICT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandParserTest {
    private fun check(sentence: String, expected: Command?) =
        assertEquals(sentence, expected, CommandParser.parse(sentence))

    @Test fun `starts a mode`() {
        check("Start Strict for 25 minutes, topic RAG", Command.Start(STRICT, 25, "RAG"))
        check("start strict 25 min RAG", Command.Start(STRICT, 25, "RAG"))
        check("start strict 25", Command.Start(STRICT, 25, ""))
        check("Start discipline for one hour", Command.Start(DISCIPLINE, 60, ""))
        check("start discipline mode", Command.Start(DISCIPLINE, null, ""))
        check("Turn on strict mode for 45 minutes", Command.Start(STRICT, 45, ""))
        check("Please start a normal session on Linear Algebra", Command.Start(NORMAL, null, "Linear Algebra"))
        check("25 minutes strict", Command.Start(STRICT, 25, ""))
        check("start study session in strict mode for 25 minutes", Command.Start(STRICT, 25, ""))
        check("start studying end to end testing for 30 minutes", Command.Start(null, 30, "end to end testing"))
        check("start strict for 20 minutes topic chapter 5", Command.Start(STRICT, 20, "chapter 5"))
    }

    @Test fun `understands lengths`() {
        fun minutes(said: String) = (CommandParser.parse("start strict for $said") as Command.Start).minutes
        assertEquals(30, minutes("half an hour"))
        assertEquals(90, minutes("one and a half hours"))
        assertEquals(90, minutes("an hour and a half"))
        assertEquals(90, minutes("1 hour 30 minutes"))
        assertEquals(90, minutes("1.5 hours"))
        assertEquals(25, minutes("twenty five minutes"))
        assertEquals(15, minutes("fifteen minutes"))
        assertEquals(50, minutes("fifty minutes"))
        assertEquals(45, minutes("45min"))
        assertEquals(90, minutes("90-minutes"))
    }

    @Test fun `starts timers`() {
        check("start pomodoro", Command.StartPomodoro(null, null, null, null, ""))
        check(
            "Start strict Pomodoro, 50 minutes, 10 minute break, 3 rounds, topic system design",
            Command.StartPomodoro(STRICT, 50, 10, 3, "system design"),
        )
        check("pomodoro 50 minutes break of 10 minutes", Command.StartPomodoro(null, 50, 10, null, ""))
        check("start pomodoro with 5 minute break 25 minutes focus", Command.StartPomodoro(null, 25, 5, null, ""))
        check("start the stopwatch for DSA", Command.StartStopwatch("DSA"))
        check("start stop watch", Command.StartStopwatch(""))
    }

    @Test fun `ends and answers`() {
        check("stop", Command.End)
        check("stop the stopwatch", Command.End)
        check("End session", Command.End)
        check("turn off strict mode", Command.End)
        check("How much time is left?", Command.TimeLeft)
        check("when does it end", Command.TimeLeft)
        check("time left", Command.TimeLeft)
        check("How much did I study today?", Command.StudiedToday)
        check("how long have I studied", Command.StudiedToday)
        check("What's next?", Command.NextRoutine)
        check("next routine", Command.NextRoutine)
    }

    @Test fun `switches routines`() {
        check("Turn on my morning routine", Command.SwitchRoutine("morning", true))
        check("switch off the Python and DSA routine", Command.SwitchRoutine("Python DSA", false))
        check("turn on LLM fundamentals", Command.SwitchRoutine("LLM fundamentals", true))
    }

    @Test fun `prefers the guess that names a mode`() {
        val strict = Command.Start(STRICT, 25, "")
        assertEquals(strict, CommandParser.parse(listOf("start street for 25 minutes", "start strict for 25 minutes")))
        assertEquals(Command.Start(null, 25, "RAG"), CommandParser.parse(listOf("start 25 minutes RAG", "stat 25")))
        assertNull(CommandParser.parse(emptyList()))
    }

    @Test fun `ignores other talk`() {
        assertNull(CommandParser.parse(""))
        assertNull(CommandParser.parse("good morning"))
        assertNull(CommandParser.parse("what is the weather"))
    }
}
