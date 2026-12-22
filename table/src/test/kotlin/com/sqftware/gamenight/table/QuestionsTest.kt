package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionsTest {
    private class Effect(told: List<Int>) {
        val questions = Questions<String, Int>(told)
        var sum = 0
    }

    private fun after(vararg told: Int): Triple<Boolean, String?, Int> = with(Effect(told.toList())) {
        val isOver = finishes {
            sum += questions.ask { "first" }
            sum += 10 * questions.ask { "second, after $sum" }
        }

        Triple(isOver, questions.open, sum)
    }

    @Test
    fun itStopsAtTheFirstQuestionWithoutAnAnswer() {
        assertEquals(Triple(false, "first", 0), after())
        assertEquals(Triple(false, "second, after 1", 1), after(1))
        assertEquals(Triple(true, null, 21), after(1, 2))
    }

    @Test
    fun itMayBeAnsweredOtherwiseFromWhereItStood() = assertEquals(listOf(21, 31), listOf(2, 3).map { after(1, it).third })
}
