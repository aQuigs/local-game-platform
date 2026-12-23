package com.sqftware.gamenight.table

import com.sqftware.gamenight.cards.cards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandlingTest {
    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val middle = PileId("middle")

    /** Of four cards numbered from 3, with the last moved to the front, and the second up. */
    private val lies = Handling(listOf(6, 3, 4, 5), up = setOf(4), isClosed = true)

    @Test
    fun aHandIsNumberedInTheOrderOfItsPile() = assertEquals(listOf(0, 1, 2), numbered(3, from = 7).positions)

    @Test
    fun whatLiesWhereIsKnownByItsNumber() = assertEquals(listOf(3, 0, 1, 2), lies.positions)

    @Test
    fun theCardsThatStayLieAsTheyDidWhateverComesAndGoes() {
        val before = cards("2C 3C 4C 5C")

        assertEquals(Handling(listOf(6, 3, 4, 5, 7), setOf(4), isClosed = true), lies.after(before, cards("2C 3C 4C 5C 9H")))
        assertEquals(Handling(listOf(6, 4, 5), setOf(4), isClosed = true), lies.after(before, cards("3C 4C 5C")))
        assertEquals(Handling(listOf(6, 3, 5, 7), emptySet(), isClosed = true), lies.after(before, cards("2C 4C 5C 9H")))
        assertEquals(lies, lies.after(List(4) { null }, List(4) { null }))
    }

    @Test
    fun anotherHandAltogetherLiesUntouched() = assertEquals(numbered(2, from = 7), lies.after(cards("2C 3C 4C 5C"), cards("9H 9S")))

    @Test
    fun cardsHeldAsTheyWereTakeAnyOthersAsTheyLie() {
        assertEquals(Handling(listOf(6, 4, 8, 7), setOf(4, 7), isClosed = true), lies.over(Handling(listOf(4, 6, 8, 7), up = setOf(7))))
        assertEquals(numbered(2, from = 20), lies.over(numbered(2, from = 20)))
    }

    @Test
    fun aHandIsPutInAnyOrderOfTheCardsThatItStillHas() {
        assertEquals(Handling(listOf(3, 4, 5, 6), setOf(6), isClosed = true), lies.put(listOf(3, 4, 5, 6), up = setOf(6)))
        assertEquals(Handling(listOf(5, 6, 3, 4), setOf(4, 5), isClosed = true), lies.put(listOf(5, 9), up = setOf(5, 9)))
    }

    @Test
    fun aCardThatWasMovedIsToldFromThoseItWasMovedPast() {
        fun moved(vararg order: Int) = Handling(order.toList()).movedSince(numbered(4, from = 1))

        assertEquals(setOf(1), moved(2, 3, 1, 4))
        assertEquals(setOf(2, 3), moved(1, 3, 2, 4))
        for (same in listOf(moved(1, 2, 3, 4), moved(1, 3, 4, 5), moved(8, 9))) assertEquals(emptySet<Int>(), same)
    }

    @Test
    fun onlyTheSameCardsAreTheSameHand() {
        assertTrue(lies.isOf(numbered(4, from = 3)))
        for (other in listOf(numbered(4, from = 4), numbered(5, from = 3))) assertFalse("$other", lies.isOf(other))
        for (wrong in listOf(Handling(listOf(3, 3, 4, 5)), Handling(listOf(3, 4, 5, 6), up = setOf(9)))) assertFalse("$wrong", wrong.isOf(lies))
    }

    @Test
    fun aHandLiesAsItDidWhileItsOwnMoveIsOnItsWay() {
        fun shown(held: String) = TableView(listOf(PileView(hand, "Hand", PileLayout.SPREAD, cards(held), isHandled = true), PileView(middle, "", PileLayout.ROW, cards("9H"), PilePlace.InMiddle)))
        fun snapshot(vararg moves: Move) = Snapshot(version = 4, shown("2C 3C 4C 5C"), moves.toList(), offeredSince = 4, setOf(ann), outcome = null, atOnce = listOf(0), handled = mapOf(ann to lies))
        val play = Move.Play(hand, listOf(0), middle)
        val take = Move.Take(middle, hand)

        assertEquals(mapOf(ann to Handling(listOf(6, 4, 5), setOf(4), isClosed = true)), snapshot(play).ahead(play, seen = 4)?.handled)
        assertEquals(mapOf(ann to Handling(listOf(6, 3, 4, 5, 7), setOf(4), isClosed = true)), snapshot(take).ahead(take, seen = 4)?.handled)
    }
}
