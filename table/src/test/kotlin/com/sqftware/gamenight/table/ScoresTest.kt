package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoresTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val alone: Scores = mapOf(setOf(a) to 5, setOf(b) to 9, setOf(c) to 5)
    private val sides: Scores = partners.zip(listOf(20, 30)).toMap()

    @Test
    fun scoresAreAddedToAndShownByWhoseTheyAre() {
        val added = sides.adding { if (a in it) 15 else -5 }

        assertEquals(listOf(Fact("Score", "35", setOf(a, c)), Fact("Score", "25", setOf(b, Seat(3)))), added.facts())
    }

    @Test
    fun seatsOnTheSameScoreTieForAPlaceAndPartnersShareOneWithoutATie() {
        assertEquals(Outcome(listOf(setOf(b), setOf(a, c)), tied = setOf(1)), alone.outcome())
        assertEquals(Outcome(listOf(setOf(a, c), setOf(b)), tied = setOf(0)), alone.outcome(lowestWins = true))
        assertEquals(Outcome(listOf(setOf(b, Seat(3)), setOf(a, c))), sides.outcome())
        assertEquals(listOf(setOf(b), setOf(c), setOf(a)), alone.outcome(Tiebreaker("last") { it.index }).places)
    }
}
