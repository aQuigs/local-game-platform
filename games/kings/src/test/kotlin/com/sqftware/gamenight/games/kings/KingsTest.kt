package com.sqftware.gamenight.games.kings

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.kings.Kings.corners
import com.sqftware.gamenight.games.kings.Kings.done
import com.sqftware.gamenight.games.kings.Kings.sides
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KingsContractTest : CardGameContract<KingsState>(Kings) {
    @Test
    fun everyPileRunsDownInAlternatingColorsAndEveryCornerFromAKing() = everyMatch { match, told ->
        val piles = (sides + corners).associateWith { match.state.table[it] }

        for ((upper, lower) in piles.values.flatMap { it.zipWithNext() }) {
            assertTrue("$told: $lower on $upper", upper.rank.aceLow == lower.rank.aceLow + 1 && upper.suit.isRed != lower.suit.isRed)
        }
        assertTrue(told, corners.mapNotNull { piles.getValue(it).firstOrNull() }.all { it.rank == Rank.KING })
    }
}

/** Seat a is to move, and what lies around the deck is written from the first side to the last. */
class KingsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun game(a: String, around: String, b: String = "2C 2D", deck: String = "", rules: Rules = movesShown) = Kings.deal(listOf(cards(a), cards(b)), cards(around), cards(deck), rules)

    private fun KingsState.making(move: Move) = Kings.making(this, turn, move)

    private fun KingsState.playing(text: String, to: PileId) = Kings.hand(turn).let { making(Move.Play(it, listOf(table[it].indexOf(card(text))), to)) }

    /** Where seat a may play each of its cards that it may play at all. */
    private fun KingsState.plays(): Map<Card, List<PileId>> =
        Kings.legalMoves(this, a).filterIsInstance<Move.Play>().groupBy({ table[it.from][it.positions.single()] }, { it.to })

    private fun KingsState.shifts() = Kings.legalMoves(this, a).filterIsInstance<Move.Take>()

    @Test
    fun eachSeatIsDealtSevenCardsAndTheFirstDrawsOneAsItsTurnBegins() {
        val dealt = Kings.start(players = 4, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(8, 7, 7, 7), seats(4).map { dealt.table[Kings.hand(it)].size })
        assertEquals(listOf(1, 1, 1, 1), sides.map { dealt.table[it].size })
        assertEquals(listOf(0, 0, 0, 0), corners.map { dealt.table[it].size })
    }

    @Test
    fun theSidesLieBesideTheDeckAndTheCornersOffItsCorners() {
        val places = Kings.view(game(a = "6H", around = "7S 9C 7C 2D"), a).piles.associate { it.id to it.place }
        val (beside, aslant) = Direction.entries.partition { it.x == 0 || it.y == 0 }

        assertEquals(beside.toSet(), sides.map { (places[it] as PilePlace.Around).direction }.toSet())
        assertEquals(aslant.toSet(), corners.map { (places[it] as PilePlace.Around).direction }.toSet())
    }

    @Test
    fun aCardGoesOnOneARankHigherOfTheOtherColor() {
        val game = game(a = "6H 6S 8D AD", around = "7S 9C 7C 2D")

        assertEquals(mapOf(card("6H") to listOf(sides[0], sides[2]), card("8D") to listOf(sides[1])), game.plays())
        assertEquals(cards("7S 6H"), game.playing("6H", sides[0]).table[sides[0]])
    }

    @Test
    fun acesAreLow() {
        assertEquals(mapOf(card("AS") to listOf(sides[0]), card("KS") to corners), game(a = "AS KS", around = "2D AD 5C 9C").plays())
    }

    @Test
    fun aKingGoesInAnyEmptyCorner() {
        val game = game(a = "KH QS", around = "3S 9C 7C 5D")

        assertEquals(mapOf(card("KH") to corners), game.plays())
        assertEquals(mapOf(card("QS") to listOf(corners[1])), game.playing("KH", corners[1]).plays())
    }

    @Test
    fun anyCardGoesInAGapBesideTheDeck() {
        val game = game(a = "4H KD", around = "9C 7C 5D")

        assertEquals(mapOf(card("4H") to listOf(sides[3]), card("KD") to listOf(sides[3]) + corners), game.plays())
    }

    @Test
    fun aWholePileMovesOntoAnotherItsFirstCardFits() {
        val game = game(a = "5H 3S", around = "6S 7D 9C JC").playing("5H", sides[0])

        assertEquals(listOf(Move.Take(sides[0], sides[1])), game.shifts())

        val moved = game.making(Move.Take(sides[0], sides[1]))

        assertEquals(cards("7D 6S 5H"), moved.table[sides[1]])
        assertEquals(mapOf(card("3S") to listOf(sides[0])), moved.plays())
        assertEquals("a pile never moves to a gap", emptyList<Move>(), moved.shifts())
    }

    @Test
    fun aPileThatStartsWithAKingMovesToTheFirstEmptyCorner() {
        val game = game(a = "2H", around = "KS 7D 9C JC")

        assertEquals(listOf(Move.Take(sides[0], corners[0])), game.shifts())
        assertEquals("a corner stays where it is", emptyList<Move>(), game.making(Move.Take(sides[0], corners[0])).shifts())
        assertEquals("or to any its player finds", corners.map { Move.Take(sides[0], it) }, game(a = "2H", around = "KS 7D 9C JC", rules = Rules.DEFAULT).shifts())
    }

    @Test
    fun whatIsOfferedTellsNothingOfWhatCanBePlayed() {
        fun tried(around: String) = Kings.tries(game(a = "2H 9D", around = around), a).map { it.move }

        assertEquals(tried("3S 10C 9C JC"), tried("QH QD KH KD"))
        assertEquals(setOf(sides + corners), tried("3S 10C 9C JC").filterIsInstance<Move.Play>().groupBy { it.positions }.map { (_, plays) -> plays.map { it.to } }.toSet())
    }

    @Test
    fun aSeatMovesUntilItIsDoneAndTheNextThenDraws() {
        val start = game(a = "6H 4S", around = "7S 5D 9C JC", deck = "8S 10D")
        val end = start.playing("6H", sides[0]).playing("4S", sides[1]).making(done)

        assertEquals(emptyList<Move>(), Kings.legalMoves(start, b))
        assertEquals(b, end.turn)
        assertEquals(cards("10D"), end.table[Kings.hand(a)])
        assertEquals(cards("2C 2D 8S"), end.table[Kings.hand(b)])
    }

    @Test
    fun theTableIsToldOfEachMove() {
        val start = game(a = "6H 4S", around = "7S 8D 9C JC")
        val played = start.playing("6H", sides[0])

        assertNull(Kings.notice(start, b))
        assertEquals(Notice("plays 6♥", a), Kings.notice(played, b))
        assertEquals(Notice("moves a pile", a), Kings.notice(played.making(Move.Take(sides[0], sides[1])), b))
        assertEquals(Notice("is done", a), Kings.notice(played.making(done), b))
        assertEquals(Notice("passes", a), Kings.notice(start.making(done), b))
    }

    @Test
    fun theFirstSeatOutOfCardsWinsAndTheOthersArePlacedByWhatTheyHold() {
        val hands = listOf("6H", "2C 2D", "3C 3D", "AC").map(::cards)
        val won = Kings.deal(hands, cards("7S 8D 9C JC")).playing("6H", sides[0])

        assertEquals(outcomeOf(listOf(setOf(a), setOf(Seat(3)), setOf(b, c))), Kings.outcome(won))
        assertEquals(Notice("wins the game", a), Kings.notice(won, b))
        assertEquals(emptyList<Move>(), Kings.legalMoves(won, a))
    }

    @Test
    fun onceTheDeckIsGoneTheFewestCardsWinWhenEverySeatPassesInARow() {
        val onePassed = game(a = "6H 4S KD", around = "7S 8D 9C JC", b = "2C").playing("6H", sides[0]).making(done).making(done)

        assertNull(Kings.outcome(onePassed))
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), Kings.outcome(onePassed.making(done)))
    }

    @Test
    fun aPassWithCardsLeftToDrawDoesNotCountTowardTheEnd() {
        val lastDrawn = game(a = "4S", around = "7S 8D 9C JC", deck = "3H 3S 3D").making(done).making(done)

        assertEquals(0, lastDrawn.table[Kings.deck].size)
        assertNull(Kings.outcome(lastDrawn))
        assertNull(Kings.outcome(lastDrawn.making(done)))
        assertEquals(outcomeOf(listOf(setOf(a, b))), Kings.outcome(lastDrawn.making(done).making(done)))
    }

    @Test
    fun aSeatSeesOnlyItsOwnHand() {
        val seen = Kings.view(game(a = "6H 4S", around = "7S 8D 9C JC"), b).piles.associate { it.id to it.pieces }

        assertEquals(listOf(null, null), seen[Kings.hand(a)])
        assertEquals(cards("2C 2D"), seen[Kings.hand(b)])
    }

    @Test
    fun aSeatMayDrawOnlyWhenItMakesNoMove() {
        val rules = Rules.DEFAULT.with(Kings.drawIfIdle, true)
        val start = Kings.deal(listOf("6H 2S", "2C 2D").map(::cards), cards("7S 9C JC 5D"), cards("3H 4H"), rules)

        assertEquals(cards("6H 2S"), start.table[Kings.hand(a)])
        assertEquals(cards("2S"), start.playing("6H", sides[0]).making(done).table[Kings.hand(a)])

        val idle = start.making(done)

        assertEquals(cards("6H 2S 4H"), idle.table[Kings.hand(a)])
        assertEquals(Notice("draws a card", a), Kings.notice(idle, b))
        assertEquals(b, idle.turn)
        assertEquals(cards("2C 2D"), idle.table[Kings.hand(b)])

        val dry = idle.making(done).making(done)

        assertEquals(Notice("passes", a), Kings.notice(dry, b))
        assertEquals("nobody can draw or play any more", outcomeOf(listOf(setOf(a, b))), Kings.outcome(dry.making(done)))
    }
}
