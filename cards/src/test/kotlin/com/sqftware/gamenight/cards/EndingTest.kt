package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals
import org.junit.Test

class EndingTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    @Test
    fun theLowestOrTheHighestScoreWinsAndSeatsThatScoreAlikeShareAPlace() {
        val scores = mapOf(a to 7, b to -2, c to 7)

        assertEquals(Outcome(listOf(setOf(b), setOf(a, c))), placedByLowest(players = 3, scores::getValue))
        assertEquals(Outcome(listOf(setOf(a, c), setOf(b))), placedByHighest(players = 3, scores::getValue))
    }

    @Test
    fun theLastWordNamesTheWinnerUnlessSeatsTied() {
        assertEquals(Notice("wins the game", b), Outcome(listOf(setOf(b), setOf(a, c))).lastWord())
        assertEquals(Notice("It's a tie for first place"), Outcome(listOf(setOf(a, c), setOf(b))).lastWord())
        assertEquals(Notice("and partner win the game", a), Outcome(listOf(setOf(a, c), setOf(b, Seat(3)))).lastWord(side = 2))
    }
}
