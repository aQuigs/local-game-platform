package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The table offers what the legal moves allow and nothing else, whatever game they come from. */
class PickingTest {
    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val unseen = PileId("unseen", ann)
    private val laid = PileId("laid", ann)
    private val heap = PileId("heap")
    private val other = PileId("other")

    private val three = Card(Rank.THREE, Suit.CLUBS)
    private val sevens = listOf(Card(Rank.SEVEN, Suit.HEARTS), Card(Rank.SEVEN, Suit.SPADES))
    private val nine = Card(Rank.NINE, Suit.DIAMONDS)

    /** A hand of 3, 7, 7, 9 over three cards nobody sees, beside a heap. */
    private fun view(inHand: List<Card?> = listOf(three) + sevens + nine, onHeap: List<Card?> = listOf(Card(Rank.SIX, Suit.CLUBS))) = TableView(
        listOf(
            PileView(hand, "Hand", PileLayout.ROW, inHand),
            PileView(unseen, "Unseen", PileLayout.ROW, listOf(null, null, null)),
            PileView(laid, "Laid", PileLayout.ROW, emptyList()),
            PileView(heap, "Heap", PileLayout.STACK, onHeap),
            PileView(other, "Other", PileLayout.STACK, emptyList()),
        ),
    )

    private fun play(vararg positions: Int, from: PileId = hand, to: PileId = heap) = CardMove.Play(from, positions.toList(), to)

    /** Either seven, both of them, or the nine: the three beats nothing. */
    private val aboveTheSix = listOf(play(1), play(2), play(1, 2), play(3))

    /** Touches cards one after another, as a player does, each against what the touch before it left picked. */
    private fun touching(moves: List<CardMove>, vararg positions: Int, pile: PileId = hand, view: TableView = view()): Offer =
        positions.fold(Offer(view, moves)) { offer, position -> Offer(view, moves, offer.touch(pile, position)) }

    @Test
    fun onlyACardSomePlayHoldsCanBePicked() {
        val offer = Offer(view(), aboveTheSix)

        assertEquals(listOf(false, true, true, true), (0..3).map { offer.canTouch(hand, it) })
        assertFalse(offer.canTouch(unseen, 0))
        assertNull(offer.touch(hand, 0))
        assertNull(offer.pick)
    }

    @Test
    fun aCardJoinsAPickOnlyIfSomePlayHoldsItWithEverythingPickedAlready() {
        val offer = touching(aboveTheSix, 1)

        assertTrue(offer.canTouch(hand, 2))
        assertFalse(offer.canTouch(hand, 3))
        assertEquals(setOf(1), offer.touch(hand, 3)?.positions)
    }

    @Test
    fun aPickThatIsTheWholeOfAPlayIsReadyToPlay() {
        assertEquals(emptyList<CardMove.Play>(), Offer(view(), aboveTheSix).ready)
        assertEquals(listOf(play(1)), touching(aboveTheSix, 1).ready)
        assertEquals(listOf(play(1, 2)), touching(aboveTheSix, 2, 1).ready)
    }

    @Test
    fun aPickedCardIsPutBackByTouchingItAgain() {
        val offer = touching(aboveTheSix, 1, 2, 1)

        assertEquals(setOf(2), offer.pick?.positions)
        assertFalse(offer.isPicked(hand, 1))
        assertNull(touching(aboveTheSix, 1, 1).pick)
    }

    @Test
    fun aPlayOfSeveralCardsIsReadyOnlyOnceAllOfThemArePicked() {
        // Any three of six, as when a hand is thinned before play
        val six = List(6) { Card(Rank.entries[it], Suit.CLUBS) }
        val anyThree = (0..5).flatMap { a -> (a + 1..5).flatMap { b -> (b + 1..5).map { c -> play(a, b, c, to = laid) } } }
        val view = view(inHand = six)

        assertEquals(emptyList<CardMove.Play>(), touching(anyThree, 0, 4, view = view).ready)

        val full = touching(anyThree, 0, 4, 2, view = view)
        assertEquals(listOf(play(0, 2, 4, to = laid)), full.ready)
        assertEquals(listOf(true, false, true, false, true, false), (0..5).map { full.canTouch(hand, it) })
    }

    @Test
    fun aPickThatMayGoToMoreThanOnePileOffersEach() {
        val eitherWay = listOf(play(1), play(1, to = other))

        assertEquals(eitherWay, touching(eitherWay, 1).ready)
    }

    @Test
    fun aCardNobodySeesIsPickedByItsPlace() {
        val blind = listOf(play(0, from = unseen), play(1, from = unseen), play(2, from = unseen))
        val offer = touching(blind, 1, pile = unseen)

        assertEquals(listOf(play(1, from = unseen)), offer.ready)
        assertFalse(offer.canTouch(unseen, 0))
    }

    @Test
    fun aCardOfAnotherPileCannotJoinAPick() {
        val fromEither = listOf(play(1), play(0, from = unseen))
        val offer = touching(fromEither, 1)

        assertFalse(offer.canTouch(unseen, 0))
        assertEquals(hand, offer.touch(unseen, 0)?.from)
    }

    @Test
    fun aPickIsDroppedWhenItsPileChangesUnderItAndKeptWhenAnotherDoes() {
        val picked = touching(aboveTheSix, 1, 2).pick

        assertEquals(picked, Offer(view(onHeap = emptyList()), aboveTheSix, picked).pick)
        assertNull(Offer(view(inHand = listOf(three) + sevens), aboveTheSix, picked).pick)
    }

    @Test
    fun aPickIsDroppedOnceNoPlayHoldsIt() {
        val picked = touching(aboveTheSix, 1, 2).pick

        assertNull(Offer(view(), listOf(play(3)), picked).pick)
        assertNull(Offer(view(), emptyList(), picked).pick)
    }

    @Test
    fun aPileToTurnOrToTakeIsOfferedAsItIs() {
        val turn = CardMove.Flip(unseen, laid)
        val take = CardMove.Take(heap, hand)
        val offer = Offer(view(), listOf(turn, take))

        assertEquals(mapOf(unseen to turn), offer.flips)
        assertEquals(listOf(take), offer.takes)
        assertFalse(offer.picks)
    }
}
