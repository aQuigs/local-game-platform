package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** A guest's own move shows at once as its gesture alone leaves the table, which only the pieces its seat sees can show. */
class AtOnceTest {
    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val row = PileId("row", ann)
    private val heap = PileId("heap")
    private val supply = PileId("supply")
    private val bet = PileId("bet")
    private val hidden = PileId("hidden")
    private val army = PileId("army")
    private val column = PileId("column")
    private val up = PileId("up", ann)
    private val rack = PileId("rack", ann)

    private val three = Card(Rank.THREE, Suit.CLUBS)
    private val seven = Card(Rank.SEVEN, Suit.HEARTS)
    private val nine = Card(Rank.NINE, Suit.DIAMONDS)
    private val six = Card(Rank.SIX, Suit.CLUBS)

    private val view = TableView(
        listOf(
            PileView(hand, "Hand", PileLayout.SPREAD, listOf(three, seven, null), faded = setOf(2)),
            PileView(row, "Row", PileLayout.ROW, listOf(three, seven, nine), gaps = setOf(1, 3)),
            PileView(heap, "Heap", PileLayout.STACK, listOf(six)),
            PileView(supply, "Supply", PileLayout.SUPPLY, listOf(CasinoChip(500))),
            PileView(bet, "", PileLayout.STACK, emptyList(), chips = listOf(100), kind = PieceKind.CASINO_CHIP),
            PileView(hidden, "Hidden", PileLayout.STACK, listOf(nine), secret = listOf(three)),
            PileView(army, "Army", PileLayout.SPREAD, listOf(six), counts = listOf(3)),
            PileView(column, "Column", PileLayout.FAN, listOf(null, nine, seven, three)),
            PileView(up, "Face up", PileLayout.ROW, listOf(three, seven, nine), PilePlace.Over(row)),
            PileView(rack, "Rack", PileLayout.SPREAD, listOf(three, seven, nine), gaps = setOf(3)),
        ),
    )

    @Test
    fun aPlayPutsThePiecesWhereItSaysAndLeavesTheRestAsTheyWere() {
        val made = checkNotNull(view.atOnce(Move.Play(hand, listOf(1), heap)))

        assertEquals(listOf(three, null), made.view.pile(hand)?.pieces)
        assertEquals("the face-down card fades still, one place on", setOf(1), made.view.pile(hand)?.faded)
        assertEquals(listOf(six, seven), made.view.pile(heap)?.pieces)
        assertEquals(setOf(PiecePlace(heap, 1)), made.unsure)
        assertEquals(view.piles.filter { it.id != hand && it.id != heap }, made.view.piles.filter { it.id != hand && it.id != heap })
    }

    @Test
    fun aTokenLiesOnTheFirstFreeSpaceOfItsKindAndLeavesItWhenItGoes() {
        val (mask, key) = listOf("Mask", "Key").mapIndexed { at, kind -> Token(TokenSheet.MAKUTATOKENS.picture(at), kind) }
        val card = PileId("card", ann)
        val faceUp = Token(TokenSheet.MAKUTATOKENS.picture(2), "Hau", back = mask)
        val tokens = PileView(card, "Card", PileLayout.ROW, listOf(key, faceUp, mask, key, mask), kind = PieceKind.TOKEN, spaces = listOf(mask, mask, key, key))

        assertEquals("past the spaces where its kind's are taken", listOf(2, 0, 1, 3, 4), tokens.places)
        assertEquals(5, tokens.breadth)

        val left = checkNotNull(TableView(listOf(tokens, PileView(heap, "Heap", PileLayout.STACK, emptyList(), kind = PieceKind.TOKEN))).atOnce(Move.Play(card, listOf(1), heap))).view.pile(card)

        assertEquals(listOf(2, 0, 3, 1), left?.places)
        assertEquals(4, left?.breadth)
    }

    @Test
    fun aPiecePastTheSpacesOfACardLiesAsideFromThemHoweverTheCardIsTurned() {
        val lying = checkNotNull(TokenSheet.MAKUTACARDS.spots)

        for (spots in listOf(lying, lying.upright)) {
            val (past, next) = listOf(spots.at(spots.spaces.size), spots.at(spots.spaces.size + 1))

            assertEquals(spots.spaces[0], spots.at(0))
            assertTrue("$past on no space", spots.spaces.all { (across, down) -> abs(across - past.first) >= spots.space || abs(down - past.second) >= spots.space / spots.tall })
            assertTrue("$next below $past", next.second > past.second)
        }
    }

    @Test
    fun onlyTheRulesCanTellWhatBecomesOfAPieceItsSeatDoesNotSee() {
        assertNull("a face-down card", view.atOnce(Move.Play(hand, listOf(2), heap)))
        assertNull("a pile with a secret", view.atOnce(Move.Take(hidden, heap)))
        assertNull("a roll", view.atOnce(Move.Roll(heap, emptyList())))
        assertNull("one of three alike", view.atOnce(Move.Play(army, listOf(0), heap)))
    }

    @Test
    fun aTouchSendsOneOfThoseAlike() {
        val touched = view.copy(piles = view.piles.map { if (it.id == army) it.copy(playsAtTouch = true) else it })
        val made = checkNotNull(touched.atOnce(Move.Play(army, listOf(0), heap)))

        assertEquals(listOf(six) to listOf(2), made.view.pile(army)?.let { it.pieces to it.counts })
        assertEquals(listOf(six, six), made.view.pile(heap)?.pieces)
    }

    @Test
    fun aRowClosesUpWithOneEmptyPlaceBetweenThoseLeftAndNoneAtItsEnds() {
        val made = checkNotNull(view.atOnce(Move.Play(row, listOf(1), heap)))

        assertEquals(listOf(three, nine), made.view.pile(row)?.pieces)
        assertEquals("as between suits, where the seven was the only one of its own", setOf(1), made.view.pile(row)?.gaps)
        assertEquals(setOf(1), view.atOnce(Move.Play(row, listOf(0), heap))?.view?.pile(row)?.gaps)
    }

    @Test
    fun aRackThatEndsInGapsStaysAsWide() {
        assertEquals(setOf(2, 3), view.atOnce(Move.Play(rack, listOf(1), heap))?.view?.pile(rack)?.gaps)
        assertEquals("even once empty", setOf(0, 1, 2, 3), view.atOnce(Move.Take(rack, heap))?.view?.pile(rack)?.gaps)
        assertEquals("what comes back fills it first", emptySet<Int>(), view.atOnce(Move.Take(heap, rack))?.view?.pile(rack)?.gaps)
    }

    @Test
    fun aFannedCardTakesThoseOnItAlong() {
        val made = checkNotNull(view.atOnce(Move.Play(column, listOf(1), heap)))

        assertEquals(listOf(null), made.view.pile(column)?.pieces)
        assertEquals(listOf(six, nine, seven, three), made.view.pile(heap)?.pieces)
    }

    @Test
    fun aRowOnAnotherKeepsEachInItsPlaceUntilItIsEmpty() {
        assertEquals("as it lies on the row's first three", setOf(0), view.atOnce(Move.Play(up, listOf(0), heap))?.view?.pile(up)?.gaps)
        assertEquals(emptySet<Int>(), view.atOnce(Move.Play(up, listOf(0, 1, 2), heap))?.view?.pile(up)?.gaps)
    }

    @Test
    fun aSupplyNeverRunsOutAndABetAddsToTheChipsThere() {
        val made = checkNotNull(view.atOnce(Move.Play(supply, listOf(0), bet)))

        assertEquals(view.pile(supply), made.view.pile(supply))
        assertEquals(chips(600), made.view.pile(bet)?.chips)
        assertEquals("the chips are a sum, not pieces", emptySet<PiecePlace>(), made.unsure)
        val counted = view.copy(piles = view.piles.map { if (it.id == supply) it.copy(counts = listOf(5)) else it }).atOnce(Move.Play(supply, listOf(0), heap))?.view
        assertEquals("one of the five there", listOf(six, CasinoChip(500)), counted?.pile(heap)?.pieces)
        assertEquals(listOf(4), counted?.pile(supply)?.counts)
    }

    @Test
    fun aSwapTradesTwoPieces() {
        val made = checkNotNull(view.atOnce(Move.Swap(hand, 0, heap, 0)))

        assertEquals(listOf(six, seven, null), made.view.pile(hand)?.pieces)
        assertEquals(listOf(three), made.view.pile(heap)?.pieces)
        assertEquals(setOf(PiecePlace(hand, 0), PiecePlace(heap, 0)), made.unsure)
    }

    @Test
    fun whatHasBeenToldOfAPieceGoesAlongAsItIsSwapped() {
        val (one, other) = Tag("Your pick") to Tag("Required")
        fun tagged(tags: Map<Int, Tag>) = view.copy(piles = view.piles.map { if (it.id == hand) it.copy(tags = tags) else it })
        fun after(move: Move.Swap, tags: Map<Int, Tag>) = tagged(tags).atOnce(move)?.view.let { it?.pile(hand)?.tags to it?.pile(heap)?.tags }

        assertEquals(mapOf(0 to other, 1 to one) to emptyMap<Int, Tag>(), after(Move.Swap(hand, 0, hand, 1), mapOf(0 to one, 1 to other)))
        assertEquals(mapOf(1 to one) to emptyMap<Int, Tag>(), after(Move.Swap(hand, 0, hand, 1), mapOf(0 to one)))
        assertEquals("to another pile too", emptyMap<Int, Tag>() to mapOf(0 to one), after(Move.Swap(hand, 0, heap, 0), mapOf(0 to one)))
    }

    @Test
    fun aLikeShowsAtOnceAndHoldsNothingElseBack() {
        val (like, play) = Move.Like(hand, 0) to Move.Play(hand, listOf(0), heap)
        val likable = view.copy(piles = view.piles.map { if (it.id == hand) it.copy(liked = emptySet()) else it })
        val snapshot = Snapshot(version = 4, likable, moves = listOf(play, like), offeredSince = 3, toAct = setOf(ann), outcome = null, atOnce = listOf(0, 1))

        val ahead = checkNotNull(snapshot.ahead(like, seen = 4))
        assertEquals(setOf(0), ahead.view.pile(hand)?.liked)
        assertEquals(snapshot, ahead.copy(view = likable))
        assertEquals(snapshot, ahead.ahead(like.copy(isLiked = false), seen = 4))
        assertNull("as the host shows it already", ahead.ahead(like, seen = 4))
    }

    @Test
    fun aSnapshotShowsAheadOnlyWhatTheHostSaidItMayWhileTheMoveStillAnswersIt() {
        val play = Move.Play(hand, listOf(0), heap)
        val pass = Move.Say("Pass")
        val snapshot = Snapshot(version = 4, view, moves = listOf(play, Move.Play(hand, listOf(1), heap), pass), offeredSince = 3, toAct = setOf(ann), outcome = null, atOnce = listOf(0))

        val ahead = checkNotNull(snapshot.ahead(play, seen = 4))
        assertEquals("only what names no piece", listOf(pass), ahead.moves)
        assertEquals(setOf(PiecePlace(heap, 1)), ahead.unsure)
        assertEquals(emptyList<Int>(), ahead.atOnce)

        assertNull("the host did not say it may", snapshot.ahead(Move.Play(hand, listOf(1), heap), seen = 4))
        assertNull("offered afresh since, as once the host has taken it", snapshot.ahead(play, seen = 2))
        assertNull("against a version yet to come, which the host turns away", snapshot.ahead(play, seen = 5))
    }

    @Test
    fun aSnapshotShownAheadListsNothingToSetAside() {
        val play = Move.Play(hand, listOf(0), heap)
        val waiting = Snapshot(version = 4, view, moves = listOf(play), offeredSince = 3, toAct = emptySet(), outcome = null, atOnce = listOf(0), premoves = listOf(Premove(Move.Play(hand, listOf(1), heap))))

        assertEquals("which names a card by where it was in the hand", emptyList<Premove>(), checkNotNull(waiting.ahead(play, seen = 4)).premoves)
    }

    @Test
    fun aPressStopsALightWhereItWasSeenAndNothingElse() {
        val id = PileId("board")
        val running = SlideBoard(List(SlideBoard.SQUARES) { square -> List(3) { square * 3 + it } }, seed = 7, after = null)
        fun table(board: SlideBoard) = TableView(listOf(PileView(id, "Board", PileLayout.STACK, listOf(board), kind = PieceKind.PROP)))

        assertEquals(table(running.stopped(5_000)), table(running).atOnce(Move.Press(id, after = 5_000))?.view)
        assertNull(table(running.stopped(5_000)).atOnce(Move.Press(id, button = 3)))
    }
}
