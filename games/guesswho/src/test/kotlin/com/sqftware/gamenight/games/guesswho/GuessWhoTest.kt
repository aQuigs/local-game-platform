package com.sqftware.gamenight.games.guesswho

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuessWhoTest : GameContract<GuessWhoState>(GuessWho) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    /** Ann's turn, with Ann as Alex and Bea as Susan. */
    private val start = GuessWhoState(forgives = false, secrets = listOf(Person.ALEX, Person.SUSAN), turn = ann, ready = setOf(ann, bea))

    private fun GuessWhoState.after(move: Move, seat: Seat = turn) = GuessWho.play(this, seat, move)

    private fun GuessWhoState.flipping(people: Collection<Person>) = people.fold(this) { state, person -> state.after(Move.Flip(GuessWho.face(person, turn), GuessWho.face(person, turn))) }

    private fun GuessWhoState.guessing(person: Person) = after(GuessWho.guess).after(Move.Play(GuessWho.face(person, turn), listOf(0), GuessWho.mystery(turn.other), word = "Guess ${person.word}"))

    private fun GuessWhoState.moves(seat: Seat) = GuessWho.legalMoves(this, seat)

    private fun GuessWhoState.shows(seat: Seat) = GuessWho.view(this, seat).piles.associate { it.id to it.pieces.single() as Portrait? }

    @Test
    fun seatsAreNeverTheSamePerson() {
        for (seed in 1L..100L) {
            val (one, other) = GuessWho.start(2, Rules.DEFAULT, seed).secrets

            assertNotEquals("seed $seed", one, other)
        }
    }

    @Test
    fun onlyASeatItselfIsShownWhoItIs() {
        for (seat in seats(2)) {
            assertEquals(start.secretOf(seat), start.shows(seat)[GuessWho.mystery(seat)]?.person)
            assertNull(start.shows(seat)[GuessWho.mystery(seat.other)])
        }
    }

    /** Or on one phone passed around, the first question would be asked of someone yet to be told who they are. */
    @Test
    fun bothSeatsTurnUpTheirCardsBeforeEitherCanAsk() {
        val dealt = start.copy(ready = emptySet())
        assertNull(dealt.shows(bea)[GuessWho.mystery(bea)])

        val beaReady = dealt.after(Move.Flip(GuessWho.mystery(bea), GuessWho.mystery(bea), "See who you are"), bea)
        assertEquals(Person.SUSAN, beaReady.shows(bea)[GuessWho.mystery(bea)]?.person)
        assertEquals(emptyList<Move>(), beaReady.moves(bea))

        assertEquals(start, beaReady.after(beaReady.moves(ann).single(), ann))
    }

    @Test
    fun aFaceIsFlippedDownOnItsOwnTrayAloneAndCanBeStoodBackUp() {
        val people = listOf(Person.BILL, Person.TOM)
        val flipped = start.flipping(people)

        assertEquals(people, flipped.shows(ann).values.filterNotNull().filterNot { it.isUp }.map { it.person })
        assertTrue(flipped.shows(bea).values.filterNotNull().all { it.isUp })
        assertEquals(start, flipped.flipping(people))
    }

    @Test
    fun onlyTheSeatWhoseTurnItIsCanMoveUntilItEndsIt() {
        assertEquals(emptyList<Move>(), start.moves(bea))

        val next = start.after(endTurn)
        assertEquals(bea, next.turn)
        assertEquals(emptyList<Move>(), next.moves(ann))
    }

    @Test
    fun aRightGuessWins() = assertEquals(Outcome(listOf(setOf(ann), setOf(bea))), GuessWho.outcome(start.guessing(Person.SUSAN)))

    @Test
    fun aWrongGuessLoses() = assertEquals(Outcome(listOf(setOf(bea), setOf(ann))), GuessWho.outcome(start.guessing(Person.TOM)))

    @Test
    fun aWrongGuessCanCostOnlyTheTurn() {
        val wrong = start.copy(forgives = true).guessing(Person.TOM)

        assertNull(GuessWho.outcome(wrong))
        assertEquals(bea, wrong.turn)
        assertFalse(Person.TOM in wrong.upFor(ann))
    }

    @Test
    fun aSeatThatWillGuessCanThinkBetterOfIt() = assertEquals(start, start.after(GuessWho.guess).after(GuessWho.back))

    @Test
    fun onlyAFaceThatIsUpCanBeGuessed() {
        val guessing = start.flipping(Person.entries - Person.TOM).after(GuessWho.guess)

        assertEquals(listOf(GuessWho.face(Person.TOM, ann)), guessing.moves(ann).filterIsInstance<Move.Play>().map { it.from })
        assertFalse(GuessWho.guess in start.flipping(Person.entries).moves(ann))
    }

    @Test
    fun whoeverItWasStandsOnEachTrayAtTheEnd() {
        val end = start.flipping(listOf(Person.SUSAN)).guessing(Person.TOM)

        for (seat in seats(2)) {
            assertEquals(true, end.shows(seat)[GuessWho.face(end.secretOf(seat.other), seat)]?.isUp)
        }
    }
}
