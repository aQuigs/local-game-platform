package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LookerTest {
    private val everyone = seats(4).toSet()

    @Test
    fun thePhoneGoesToTheSeatTheTableWaitsOn() {
        assertEquals(Seat(2), looker(last = Seat(1), toAct = setOf(Seat(2))))
        assertEquals(Seat(3), looker(last = null, toAct = setOf(Seat(3))))
    }

    @Test
    fun aSeatWithAnotherTurnKeepsThePhone() {
        assertEquals(Seat(1), looker(last = Seat(1), toAct = setOf(Seat(1))))
    }

    @Test
    fun seatsWaitedOnAtOnceEachFinishInTurnFromTheOneAfterTheLast() {
        fun order(last: Seat?) = generateSequence(looker(last, everyone) to everyone) { (looked, left) ->
            (left - setOfNotNull(looked)).takeIf { it.isNotEmpty() }?.let { looker(looked, it) to it }
        }.map { (looked, _) -> looked?.index }.toList()

        assertEquals(listOf(0, 1, 2, 3), order(last = null))
        // Seat 2 made the move that has everyone waited on, and has not finished until it has made this one too
        assertEquals(listOf(2, 3, 0, 1), order(last = Seat(2)))
        assertEquals(Seat(0), looker(last = Seat(2), toAct = setOf(Seat(1), Seat(0))))
    }

    @Test
    fun theLastToLookKeepsThePhoneOnceTheGameIsOver() {
        assertEquals(Seat(2), looker(last = Seat(2), toAct = emptySet()))
        assertNull(looker(last = null, toAct = emptySet()))
    }
}
