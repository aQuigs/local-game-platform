package com.sqftware.gamenight.games.pickup

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.games.pickup.Pickup.card
import com.sqftware.gamenight.games.pickup.Pickup.grabbed
import com.sqftware.gamenight.games.pickup.Pickup.toss
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickupContractTest : CardGameContract<PickupState>(Pickup)

class PickupTest {
    private val a = Seat(0)
    private val b = Seat(1)

    // The second lies over the first, and the third is clear of both
    private val heap = Heap(listOf(Spot(0, 0, 0), Spot(5, 5, 30), Spot(40, 30, 90)))

    private fun held(thrower: Seat = a) = Pickup.lay(cards("2C 3C 4C"), heap, players = 2, thrower)

    private fun thrown() = Pickup.making(held(), a, toss)

    private fun grab(seat: Seat, at: Int) = Move.Take(card(at), grabbed(seat))

    @Test
    fun onlyTheThrowerCanMoveUntilTheCardsAreThrown() {
        val held = held(thrower = b)

        assertEquals(emptyList<Move>(), Pickup.legalMoves(held, a))
        assertEquals(listOf(toss), Pickup.legalMoves(held, b))
        assertEquals(Notice("has the cards", b), Pickup.notice(held, a))
    }

    @Test
    fun everyoneMayGrabAnyCardWithNothingOnIt() {
        val thrown = thrown()

        for (seat in listOf(a, b)) assertEquals(listOf(grab(seat, 1), grab(seat, 2)), Pickup.legalMoves(thrown, seat))
        assertEquals(listOf(grab(b, 0), grab(b, 2)), Pickup.legalMoves(Pickup.making(thrown, a, grab(a, 1)), b))
    }

    @Test
    fun whoeverPicksUpTheMostCardsWinsOnceTheTableIsClear() {
        val last = Pickup.making(Pickup.making(thrown(), a, grab(a, 1)), b, grab(b, 0))

        assertNull(Pickup.outcome(last))
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), Pickup.outcome(Pickup.making(last, b, grab(b, 2))))
    }

    @Test
    fun aGrabIsGoodForAsLongAsItsCardLiesThereAndOneUnderAnotherIsRefused() {
        val seen = Match.start(Pickup, players = 2, Rules.DEFAULT, seed = 1).run { checkNotNull(play(able.single(), toss, version)) }
        val free = Pickup.legalMoves(seen.state, a)
        val covered = seen.snapshot(a).moves - free.toSet()

        val refused = checkNotNull(seen.play(a, covered.first(), seen.version))
        assertEquals(listOf(Notice("That card is under another"), null), listOf(a, b).map { refused.snapshot(it).view.notice })

        val after = checkNotNull(seen.play(b, Pickup.legalMoves(seen.state, b).first(), seen.version))
        assertTrue(after.isRace)
        assertNotNull(after.play(a, free.last(), seen.version))
        assertNull(after.play(a, free.first(), seen.version))
    }

    @Test
    fun aSeatGrabsCardAfterCardWithoutWaitingToSeeThemGoButNoneItHasYetToSeeClear() {
        val seen = Match.start(Pickup, players = 2, Rules.DEFAULT, seed = 1).run { checkNotNull(play(able.single(), toss, version)) }
        val free = Pickup.legalMoves(seen.state, a)
        val all = free.fold(seen) { match, grab -> checkNotNull(match.play(a, grab, seen.version)) }

        assertNull("twice", all.play(a, free.first(), seen.version))
        assertNull("uncovered since", all.play(a, Pickup.legalMoves(all.state, a).first(), seen.version))
    }

    @Test
    fun cardsOverlapAsTheyWouldOnATable() {
        val flat = Spot(20, 20, 0)

        assertTrue(flat.overlaps(Spot(28, 20, 0)))
        assertFalse("side by side", flat.overlaps(Spot(30, 20, 0)))
        assertTrue("reaching over once it is turned, as it is longer than it is wide", flat.overlaps(Spot(30, 20, 90)))
        assertFalse("past the corner of one that is turned", flat.overlaps(Spot(30, 29, 45)))
    }

    @Test
    fun thePackLandsWithCardsToGrabAndCardsToDigFor() {
        for (seed in 1..100) {
            val heap = Heap.thrown(standardDeck().size, Random(seed))
            val clear = heap.clear(heap.spots.indices.toSet()).size

            // Two piles in one cell would be drawn as one
            assertEquals(standardDeck().size + 1, (heap.spots.map { it.cell } + middle).distinct().size)
            assertTrue("$clear clear, seed $seed", clear in Pickup.players.last..26)
        }
    }

    @Test
    fun theTableKeepsItsShapeAsCardsGo() {
        fun cells(state: PickupState) = Pickup.view(state, a).piles.mapNotNull { it.place as? PilePlace.Cell }

        assertEquals(cells(held()), cells(Pickup.making(thrown(), a, grab(a, 2))))
    }
}
