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
    fun aCardJoinsThePickIfSomePlayHoldsItWithEverythingPickedAlready() {
        assertEquals(setOf(1, 2), touching(aboveTheSix, 1).touch(hand, 2)?.positions)
    }

    @Test
    fun aCardNoPlayHoldsWithAnythingPickedReplacesThePick() {
        assertEquals(setOf(3), touching(aboveTheSix, 1).touch(hand, 3)?.positions)
        assertEquals(setOf(3), touching(aboveTheSix, 1, 2).touch(hand, 3)?.positions)
    }

    @Test
    fun aCardThatCouldBePlayedWithOnlySomeOfThePickLeavesItAsItIs() {
        val pairs = listOf(play(0, 1), play(1, 2))
        val offer = touching(pairs, 0, 1)

        assertEquals(setOf(0, 1), offer.touch(hand, 2)?.positions)
        assertFalse(offer.canTouch(hand, 2))
        assertTrue(offer.canPlay(hand, 2))
        // Once the card it does not go with is put back, it can join
        assertEquals(setOf(1, 2), touching(pairs, 0, 1, 0).touch(hand, 2)?.positions)
    }

    @Test
    fun aCardNoPlayHoldsLeavesThePickAsItIs() {
        assertEquals(setOf(1), touching(aboveTheSix, 1).touch(hand, 0)?.positions)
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
        assertEquals(listOf(true, false, true, false, true, false), (0..5).map { full.isPicked(hand, it) })
        // One card too many costs the player none of the three
        assertEquals(setOf(0, 2, 4), full.touch(hand, 5)?.positions)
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
        assertEquals(setOf(0), offer.touch(unseen, 0)?.positions)
    }

    @Test
    fun aCardOfAnotherPileCannotJoinAPickAndSoReplacesIt() {
        val fromEither = listOf(play(1), play(0, from = unseen))

        assertEquals(Pick(unseen, setOf(0), listOf(null, null, null)), touching(fromEither, 1).touch(unseen, 0))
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

        assertEquals(mapOf(unseen to turn, heap to take), offer.touches)
        assertEquals(listOf(take), offer.takes)
        assertFalse(offer.picks)
    }

    @Test
    fun thePileAWholePickGoesToIsTouchedToPlayIt() {
        assertEquals(emptyMap<PileId, CardMove>(), Offer(view(), aboveTheSix).touches)
        assertEquals(mapOf(heap to play(1)), touching(aboveTheSix, 1).touches)
    }

    @Test
    fun noPileIsTouchedToPlayAPickThatIsNotWholeOrMayGoToSeveral() {
        assertEquals(emptyMap<PileId, CardMove>(), touching(listOf(play(1, 2)), 1).touches)
        assertEquals(emptyMap<PileId, CardMove>(), touching(listOf(play(1), play(1, to = other)), 1).touches)
    }

    @Test
    fun noPileIsTouchedToTakeItWhileCardsArePickedOrWhenAnotherMoveIsMeantAsWell() {
        val take = CardMove.Take(heap, hand)
        val orPlay = listOf(take, play(1, 2))

        assertEquals(mapOf(heap to take), Offer(view(), orPlay).touches)
        assertEquals(emptyMap<PileId, CardMove>(), touching(orPlay, 1).touches)
        assertEquals(mapOf(heap to play(1, 2)), touching(orPlay, 1, 2).touches)
        assertEquals(emptyMap<PileId, CardMove>(), Offer(view(), listOf(take, CardMove.Take(heap, laid))).touches)
        assertEquals(emptyMap<PileId, CardMove>(), Offer(view(), listOf(take, CardMove.Flip(heap, laid))).touches)
    }

    @Test
    fun aPileWhoseCardsArePickedIsNotTouchedWhole() {
        assertEquals(emptyMap<PileId, CardMove>(), Offer(view(), listOf(play(0, from = unseen), CardMove.Flip(unseen, laid))).touches)
    }

    @Test
    fun turningACardIsAllASeatCanDoOnlyWhenEveryMoveTurnsTheSamePile() {
        val turn = CardMove.Flip(unseen, laid)

        assertEquals(turn, Offer(view(), listOf(turn)).onlyTurn)
        assertNull(Offer(view(), listOf(turn, CardMove.Flip(heap, laid))).onlyTurn)
        assertNull(Offer(view(), listOf(turn, play(1))).onlyTurn)
        assertNull(Offer(view(), emptyList()).onlyTurn)
    }
}
