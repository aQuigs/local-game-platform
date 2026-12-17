package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContendersTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)
    private val four = Contenders(players = 4)

    @Test
    fun theLastSeatInWinsAndTheRestPlaceInTheOrderTheyWentOut() {
        val two = four.without(setOf(c)).without(emptySet()).without(setOf(a))
        assertNull(two.outcome)

        val over = two.without(setOf(b))

        assertEquals(Outcome(listOf(setOf(d), setOf(b), setOf(a), setOf(c))), over.outcome)
    }

    @Test
    fun theLastSeatsToGoOutTogetherShareFirstPlace() {
        val over = four.without(setOf(c)).without(setOf(a, b, d))

        assertEquals(Outcome(listOf(setOf(a, b, d), setOf(c)), tied = setOf(0)), over.outcome)
    }

    @Test
    fun thoseStillInPlaceByTheirScoreAheadOfEveryoneWhoIsOut() {
        val luck = Tiebreaker("more luck") { if (it == a) 1 else 0 }

        assertEquals(Outcome(listOf(setOf(a), setOf(b), setOf(d), setOf(c)), mapOf(0 to "more luck")), four.without(setOf(c)).placed(luck) { if (it == d) 1 else 5 })
        assertEquals(Outcome(listOf(setOf(a, d), setOf(b, c)), tied = setOf(0, 1)), four.without(setOf(b, c)).placed { 0 })
    }
}
