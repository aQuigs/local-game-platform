package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TableTest {
    private val deck = PileId("deck")
    private val discard = PileId("discard")
    private val hand = PileId("hand", Seat(0))

    private val table = Table(
        mapOf(
            deck to Pile(cards("2C 3C 4C 5C"), Faces.DOWN, "Deck"),
            discard to Pile(cards("9H"), Faces.UP, "Discard", PileLayout.ROW, PilePlace.InMiddle),
            hand to Pile(cards("KS QS"), Faces.OWNER, "Hand"),
        ),
    )

    @Test
    fun aStandardDeckHasFiftyTwoDifferentCards() {
        assertEquals(52, standardDeck().toSet().size)
    }

    @Test
    fun movedCardsLeaveTheirPileAndLandOnTheOtherInTheOrderGiven() {
        val moved = table.move(deck, listOf(3, 0), discard)

        assertEquals(cards("3C 4C"), moved[deck])
        assertEquals(cards("9H 5C 2C"), moved[discard])
        assertEquals(cards("KS QS"), moved[hand])
    }

    @Test
    fun onlyAPileThatKeepsGapsLeavesThePlacesOfCardsThatGoEmptyUntilItHasNone() {
        val row = PileId("row")
        val laid = Table(mapOf(row to Pile(cards("6H 7H 8H 9H"), Faces.UP, "Row", PileLayout.ROW, keepsGaps = true), deck to Pile(cards("2C 3C"), Faces.DOWN, "Deck")))
        fun Table.view(id: PileId) = viewFor(Seat(0)).single { it.id == id }

        val one = laid.move(row, listOf(1), deck)
        val two = one.move(row, listOf(1), deck)

        assertEquals(listOf(0, 1, 2, 3), laid.view(row).places)
        assertEquals(listOf(0, 2, 3), one.view(row).places)
        assertEquals("a card is moved by its position among those left", cards("6H 9H"), two[row])
        assertEquals(setOf(1, 2), two.view(row).gaps)
        assertEquals(emptySet<Int>(), two.moveAll(row, deck).view(row).gaps)
        assertEquals(emptySet<Int>(), laid.move(deck, listOf(0), row).view(deck).gaps)
    }

    @Test
    fun cardsTurnedFromTheTopLandOneAtATime() {
        val moved = table.moveTop(deck, 3, discard)

        assertEquals(cards("2C"), moved[deck])
        assertEquals(cards("9H 5C 4C 3C"), moved[discard])
    }

    @Test
    fun aWholePileMovesKeepingItsOrder() {
        val moved = table.moveAll(hand, discard)

        assertEquals(emptyList<Card>(), moved[hand])
        assertEquals(cards("9H KS QS"), moved[discard])
    }

    @Test
    fun cardsMovedUnderAPileLandOneBelowAnother() {
        val moved = table.moveUnder(deck, listOf(3, 0), hand)

        assertEquals(cards("3C 4C"), moved[deck])
        assertEquals(cards("2C 5C KS QS"), moved[hand])
    }

    @Test
    fun aWholePilePutUnderAnotherIsTurnedOver() {
        val moved = table.moveAllUnder(hand, discard)

        assertEquals(emptyList<Card>(), moved[hand])
        assertEquals(cards("QS KS 9H"), moved[discard])
    }

    @Test
    fun aPackDealtOutLeavesNoCardAndNoHandMoreThanOneBehind() {
        assertEquals(listOf(cards("2C 5C"), cards("3C"), cards("4C")), cards("2C 3C 4C 5C").dealtOut(3))
    }

    @Test
    fun aShuffleReordersOnePileAndKeepsItsCards() {
        val shuffled = table.shuffle(deck, Random(7))

        assertEquals(table[deck].toSet(), shuffled[deck].toSet())
        assertEquals(table[discard], shuffled[discard])
        assertEquals(shuffled, table.shuffle(deck, Random(7)))
    }

    @Test
    fun sortingPutsTheLowestOfOnePileAtTheBottomAndLeavesThoseAlikeInOrder() {
        val sorted = table.move(discard, listOf(0), hand).move(deck, listOf(2, 0), hand).move(deck, listOf(0), hand).sorted(hand) { it.rank.aceLow / 2 }

        assertEquals(cards("2C 3C 4C 9H KS QS"), sorted[hand])
        assertEquals(cards("5C"), sorted[deck])
    }

    @Test
    fun gatheringSquaresEveryCardUpInOnePile() {
        val gathered = table.gathered(deck)

        assertEquals(table.cards.toSet(), gathered[deck].toSet())
        assertEquals(emptyList<Card>(), gathered[discard] + gathered[hand])
    }

    @Test
    fun aDealGoesRoundThePilesOneCardAtATimeFromTheTop() {
        val dealt = table.dealt(deck, listOf(hand, discard), each = 2)

        assertEquals(emptyList<Card>(), dealt[deck])
        assertEquals(cards("KS QS 5C 3C"), dealt[hand])
        assertEquals(cards("9H 4C 2C"), dealt[discard])
    }

    @Test
    fun aPileTurnedOverShowsItsCardsToWhomItsNewFacesAllow() {
        val turned = table.turned(deck, Faces.UP)

        assertEquals(Faces.UP, turned.faces(deck))
        assertEquals(table[deck], turned.viewFor(Seat(1)).first { it.id == deck }.pieces)
        assertEquals(listOf(null, null, null, null), table.viewFor(Seat(1)).first { it.id == deck }.pieces)
    }

    @Test
    fun everySeatSeesTheTopCardOfAPileThatShowsItAndNoOther() {
        val topped = table.turned(hand, Faces.TOP)

        for (seat in seats(2)) {
            assertEquals(listOf(null) + cards("QS"), topped.viewFor(seat).first { it.id == hand }.pieces)
        }
    }

    @Test
    fun aCoveredCardIsHiddenWhereverItEndsUpInItsPileUntilThatIsTurned() {
        val covered = table.coverTop(deck, discard).moveTop(deck, 1, discard)
        fun Table.seen() = viewFor(Seat(0)).single { it.id == discard }.pieces

        assertEquals(cards("9H") + null + cards("4C"), covered.seen())
        assertEquals(listOf(null) + cards("4C"), covered.move(discard, listOf(0), deck).seen())
        assertEquals(cards("QS KS 9H") + null + cards("4C"), covered.moveAllUnder(hand, discard).seen())
        assertEquals(cards("9H 5C 4C"), covered.turned(discard, Faces.UP).seen())
        assertEquals(emptySet<Int>(), covered.moveAll(discard, deck).covered(discard))
    }

    @Test
    fun aMoveThatNamesAMissingPileOrCardOrTheSameCardTwiceIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { table.move(PileId("nowhere"), listOf(0), deck) }
        assertThrows(IndexOutOfBoundsException::class.java) { table.move(deck, listOf(4), discard) }
        assertThrows(IllegalArgumentException::class.java) { table.move(deck, listOf(1, 1), discard) }
        assertThrows(IllegalArgumentException::class.java) { table.move(deck, listOf(1), deck) }
        assertThrows(IllegalArgumentException::class.java) { table.moveTop(deck, 5, discard) }
        assertThrows(IllegalArgumentException::class.java) { table.moveTop(deck, -1, discard) }
    }

    @Test
    fun aSeatSeesFaceUpPilesAndItsOwnHandButOnlyTheBacksOfTheRest() {
        val owner = table.viewFor(Seat(0)).associate { it.id to it.pieces }
        val other = table.viewFor(Seat(1)).associate { it.id to it.pieces }

        assertEquals(listOf(null, null, null, null), owner[deck])
        assertEquals(cards("9H"), owner[discard])
        assertEquals(cards("KS QS"), owner[hand])

        assertEquals(cards("9H"), other[discard])
        assertEquals(listOf(null, null), other[hand])
    }

    @Test
    fun aViewCarriesWhatEachPileIsCalledAndHowItLies() {
        val discardView = table.viewFor(Seat(0)).single { it.id == discard }

        assertEquals("Discard", discardView.label)
        assertEquals(PileLayout.ROW, discardView.layout)
        assertEquals(PilePlace.InMiddle, discardView.place)
    }
}
