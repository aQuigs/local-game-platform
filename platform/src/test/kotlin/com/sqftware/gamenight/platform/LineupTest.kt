package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LineupTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val three = listOf("Ann", "Bea", "Cy")
    private val lineup = Lineup(listOf("Hearts", "War", "Uno"))

    /** What each seat is given where so many share each place. */
    private fun Prize.given(vararg places: Int): List<Int> {
        val seats = List(places.sum(), ::Seat).iterator()
        val outcome = Outcome(places.map { count -> List(count) { seats.next() }.toSet() })

        return outcome.places.flatten().map { given(outcome, it) }
    }

    @Test
    fun placesGivePointsToTheFirstThreeButNeverToTheLast() {
        assertEquals(listOf(5, 3, 1, 0, 0), Prize.PLACES.given(1, 1, 1, 1, 1))
        assertEquals(listOf(5, 3, 0), Prize.PLACES.given(1, 1, 1))
        assertEquals("one side against the other", listOf(5, 5, 0, 0), Prize.PLACES.given(2, 2))
        assertEquals("behind a tie for first", listOf(5, 5, 1, 0), Prize.PLACES.given(2, 1, 1))
        assertEquals("where nobody won", listOf(0, 0, 0), Prize.PLACES.given(3))
    }

    @Test
    fun winsGiveAPointToWhoeverWinsAndNothingElse() {
        assertEquals(listOf(1, 0, 0, 0), Prize.WINS.given(1, 1, 1, 1))
        assertEquals(listOf(1, 1, 0), Prize.WINS.given(2, 1))
        assertEquals(listOf(0, 0), Prize.WINS.given(2))
    }

    @Test
    fun afterAGameTheNextIsUpAndWhoeverHasMostIsFirst() {
        val after = lineup.after(three, Outcome(listOf(setOf(b), setOf(a), setOf(c))))

        assertEquals(listOf(Points("Bea", 5, 5), Points("Ann", 3, 3), Points("Cy", 0)), after.scores)
        assertEquals("War", after.next)
    }

    @Test
    fun pointsAddUpByNameForThoseWhoComeLateOrLeaveEarly() {
        val two = lineup
            .after(three, Outcome(listOf(setOf(a), setOf(b), setOf(c))))
            .after(listOf("Bea", "Cy", "Dee"), Outcome(listOf(setOf(c), setOf(b), setOf(a))))

        assertEquals(listOf(Points("Ann", 5), Points("Dee", 5, 5), Points("Bea", 3), Points("Cy", 3, 3)).toSet(), two.scores.toSet())
        assertEquals(emptyList<String>(), two.winners)
    }

    @Test
    fun aLineupIsWonByTheMostPointsOnceEveryGameIsOver() {
        val won = Outcome(listOf(setOf(b), setOf(a), setOf(c)))
        val over = lineup.after(three, won).after(three, won).after(three, won)

        assertNull(over.next)
        assertEquals(listOf("Bea"), over.winners)
        assertEquals(listOf("Ann", "Bea"), Lineup(listOf("War"), played = 1, listOf(Points("Ann", 2), Points("Bea", 2), Points("Cy", 0))).winners)
    }

    @Test
    fun aGamePickedInsteadTakesThePlaceOfTheOneUpNext() {
        val won = Outcome(listOf(setOf(a), setOf(b)))

        assertEquals(listOf("Hearts", "Chess", "Uno"), lineup.after(three.take(2), won).playing("Chess").games)
    }
}
