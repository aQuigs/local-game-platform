package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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

    private val three = Card(Rank.THREE, Suit.CLUBS)
    private val seven = Card(Rank.SEVEN, Suit.HEARTS)
    private val nine = Card(Rank.NINE, Suit.DIAMONDS)
    private val six = Card(Rank.SIX, Suit.CLUBS)

    private val view = TableView(
        listOf(
            PileView(hand, "Hand", PileLayout.SPREAD, listOf(three, seven, null), faded = setOf(2)),
            PileView(row, "Row", PileLayout.ROW, listOf(three, seven, nine), gaps = setOf(1)),
            PileView(heap, "Heap", PileLayout.STACK, listOf(six)),
            PileView(supply, "Supply", PileLayout.SUPPLY, listOf(CasinoChip(500))),
            PileView(bet, "", PileLayout.STACK, emptyList(), chips = listOf(100), kind = PieceKind.CASINO_CHIP),
            PileView(hidden, "Hidden", PileLayout.STACK, listOf(nine), secret = listOf(three)),
            PileView(army, "Army", PileLayout.SPREAD, listOf(six), counts = listOf(3)),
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
    fun onlyTheRulesCanTellWhatBecomesOfAPieceItsSeatDoesNotSee() {
        assertNull("a face-down card", view.atOnce(Move.Play(hand, listOf(2), heap)))
        assertNull("a pile with a secret", view.atOnce(Move.Take(hidden, heap)))
        assertNull("a roll", view.atOnce(Move.Roll(heap, emptyList())))
        assertNull("one of three alike", view.atOnce(Move.Play(army, listOf(0), heap)))
    }

    @Test
    fun aRowLeavesThePlaceOfWhatLeftItEmpty() {
        val made = checkNotNull(view.atOnce(Move.Play(row, listOf(1), heap)))

        assertEquals(listOf(three, nine), made.view.pile(row)?.pieces)
        assertEquals("the seven lay at the third place, past the gap", setOf(1, 2), made.view.pile(row)?.gaps)
    }

    @Test
    fun aSupplyNeverRunsOutAndABetAddsToTheChipsThere() {
        val made = checkNotNull(view.atOnce(Move.Play(supply, listOf(0), bet)))

        assertEquals(view.pile(supply), made.view.pile(supply))
        assertEquals(chips(600), made.view.pile(bet)?.chips)
        assertEquals("the chips are a sum, not pieces", emptySet<PiecePlace>(), made.unsure)
    }

    @Test
    fun aSwapTradesTwoPieces() {
        val made = checkNotNull(view.atOnce(Move.Swap(hand, 0, heap, 0)))

        assertEquals(listOf(six, seven, null), made.view.pile(hand)?.pieces)
        assertEquals(listOf(three), made.view.pile(heap)?.pieces)
        assertEquals(setOf(PiecePlace(hand, 0), PiecePlace(heap, 0)), made.unsure)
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
}
