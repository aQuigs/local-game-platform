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

    @Test
    fun aGameGivesAPointForEveryoneWhoFinishedBehind() {
        val after = lineup.after(three, Outcome(listOf(setOf(b), setOf(a), setOf(c))))

        assertEquals(listOf(Points("Bea", 2, 2), Points("Ann", 1, 1), Points("Cy", 0)), after.scores)
        assertEquals("War", after.next)
    }

    @Test
    fun thoseWhoShareAPlaceGetAsManyAndATieOfAllGivesNobodyAny() {
        assertEquals(listOf(1, 1, 0), lineup.after(three, Outcome(listOf(setOf(a, b), setOf(c)))).scores.map { it.total })
        assertEquals(listOf(0, 0, 0), lineup.after(three, Outcome(listOf(setOf(a, b, c)))).scores.map { it.total })
    }

    @Test
    fun pointsAddUpByNameForThoseWhoComeLateOrLeaveEarly() {
        val two = lineup
            .after(three, Outcome(listOf(setOf(a), setOf(b), setOf(c))))
            .after(listOf("Bea", "Cy", "Dee"), Outcome(listOf(setOf(c), setOf(b), setOf(a))))

        assertEquals(listOf(Points("Ann", 2), Points("Dee", 2, 2), Points("Bea", 1), Points("Cy", 1, 1)).toSet(), two.scores.toSet())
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
