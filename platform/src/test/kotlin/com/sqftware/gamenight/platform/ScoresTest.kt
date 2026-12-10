package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Test

class ScoresTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    @Test
    fun firstPlaceIsAWinAndLastPlaceALossAndAnyBetweenIsNeither() {
        val outcome = Outcome(listOf(setOf(b), setOf(a), setOf(c)))

        assertEquals(Tally(played = 1, won = 1), Tally().with(outcome, b))
        assertEquals(Tally(played = 1), Tally().with(outcome, a))
        assertEquals(Tally(played = 4, won = 1, lost = 2), Tally(played = 3, won = 1, lost = 1).with(outcome, c))
    }

    @Test
    fun aSharedPlaceCountsForEachAndNobodyWinsOrLosesAGameAllTied() {
        val shared = Outcome(listOf(setOf(a, b), setOf(c)))

        assertEquals(listOf(1, 1, 0), listOf(a, b, c).map { Tally().with(shared, it).won })
        assertEquals(Tally(played = 1), Tally().with(Outcome(listOf(setOf(a, b))), a))
    }

    @Test
    fun anOutcomeThatPlacesNobodyIsOnlyAGamePlayed() = assertEquals(Tally(played = 1), Tally().with(Outcome(emptyList()), a))

    @Test
    fun theNightIsCountedByNameWithTheMostWinsFirstAndThenTheFewestLosses() {
        val night = emptyList<Standing>()
            .after(listOf("Ann", "Bea", "Cy"), Outcome(listOf(setOf(b), setOf(c), setOf(a))))
            // Ann has left, so the others have moved up
            .after(listOf("Bea", "Cy"), Outcome(listOf(setOf(a), setOf(b))))
            .after(listOf("Bea", "Cy", "Dee"), Outcome(listOf(setOf(c), setOf(a), setOf(b))))

        assertEquals(
            listOf(
                Standing("Bea", Tally(played = 3, won = 2)),
                Standing("Dee", Tally(played = 1, won = 1)),
                Standing("Ann", Tally(played = 1, lost = 1)),
                Standing("Cy", Tally(played = 3, lost = 2)),
            ),
            night,
        )
    }
}
