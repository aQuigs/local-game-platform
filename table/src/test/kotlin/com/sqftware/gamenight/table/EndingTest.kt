package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndingTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    @Test
    fun theLowestOrTheHighestScoreWinsAndSeatsThatScoreAlikeShareAPlace() {
        val scores = mapOf(a to 7, b to -2, c to 7)

        assertEquals(Outcome(listOf(setOf(b), setOf(a, c))), placedByLowest(players = 3, score = scores::getValue))
        assertEquals(Outcome(listOf(setOf(a, c), setOf(b))), placedByHighest(players = 3, score = scores::getValue))
    }

    @Test
    fun seatsThatScoreAlikeCanBeToldApartByMore() {
        val scores = mapOf(a to 7, b to 9, c to 7)
        val before = mapOf(a to 1, b to 0, c to 2)

        assertEquals(Outcome(listOf(setOf(b), setOf(c), setOf(a))), placedByHighest(players = 3, tied = before::getValue, score = scores::getValue))
        assertEquals(Outcome(listOf(setOf(a), setOf(c), setOf(b))), placedByLowest(players = 3, tied = before::getValue, score = scores::getValue))
    }

    @Test
    fun aPositionThatComesUpThreeTimesIsADrawUnlessAMoveBetweenCanNotBeUndone() {
        val twice = Repeats<String>().and("x").and("y").and("x")

        assertFalse(twice.isDraw)
        assertTrue(twice.and("x").isDraw)
        assertFalse(twice.and("x", isFresh = true).and("x").isDraw)
    }

    @Test
    fun theLastWordNamesTheWinnerUnlessSeatsTied() {
        assertEquals(Notice("wins the game", b), Outcome(listOf(setOf(b), setOf(a, c))).lastWord())
        assertEquals(Notice("It's a tie for first place"), Outcome(listOf(setOf(a, c), setOf(b))).lastWord())
        assertEquals(Notice("and partner win the game", a), Outcome(listOf(setOf(a, c), setOf(b, Seat(3)))).lastWord(side = 2))
    }
}
