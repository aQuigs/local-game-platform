package com.sqftware.gamenight.games.guesswho

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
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
    private val start = GuessWho.start(2, Rules.DEFAULT, seed = 0).copy(secrets = listOf(Person.ALEX, Person.SUSAN), turn = ann, ready = setOf(ann, bea))

    private fun GuessWhoState.after(move: Move, seat: Seat = turn) = GuessWho.play(this, seat, move)

    private fun GuessWhoState.flipping(people: Collection<Person>) = people.fold(this) { state, person -> state.after(Move.Flip(GuessWho.face(person, turn), GuessWho.face(person, turn))) }

    private fun GuessWhoState.guessing(person: Person) = after(GuessWho.guess).after(Move.Play(GuessWho.face(person, turn), listOf(0), GuessWho.mystery(turn.other), word = "Guess ${person.word}"))

    private fun GuessWhoState.moves(seat: Seat) = GuessWho.legalMoves(this, seat)

    private fun GuessWhoState.shows(seat: Seat) = GuessWho.view(this, seat).piles.filter { it.kind == PieceKind.PORTRAIT }.associate { it.id to it.pieces.single() as Portrait? }

    @Test
    fun seatsAreNeverTheSamePerson() {
        for (seed in 1L..100L) {
            val (one, other) = GuessWho.start(2, Rules.DEFAULT, seed).secrets

            assertNotEquals("seed $seed", one, other)
        }
    }

    @Test
    fun customCharactersAreOthersEveryGame() {
        val games = List(100) { GuessWho.start(2, Rules.DEFAULT.with(GuessWho.customOption, true), seed = it.toLong()) }

        for (game in games) {
            assertEquals(24, game.people.distinct().size)
            assertEquals(game.people.sorted(), game.people)
            assertTrue(game.people.containsAll(game.secrets))
        }
        assertEquals(GuessWho.custom, games.flatMap { it.people }.distinct().sorted())
    }

    @Test
    fun aStateReadsAsItAlwaysHasSoSavedGamesResume() {
        val people = listOf(Person.ALEX, Person.SUSAN)

        assertEquals(
            "GuessWhoState(forgives=false, secrets=[ALEX, SUSAN], turn=Seat(index=0), falls=[0, 1], ready=[], up=[[ALEX, SUSAN], [ALEX, SUSAN]], isGuessing=false, said=null, winner=null)",
            GuessWhoState(forgives = false, people, secrets = people, ann, falls = listOf(0, 1)).toString(),
        )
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

    private fun GuessWhoState.fallen(seat: Seat) = GuessWho.view(this, seat).piles.single { it.kind == PieceKind.TRAY }.pieces.withIndex().filterNot { (_, piece) -> (piece as Portrait).isUp }.map { it.index }

    @Test
    fun aSeatSeesHowManyTheOtherHasFlippedDownAndNotWho() {
        val dealt = GuessWho.start(2, Rules.DEFAULT, seed = 1).copy(turn = ann, ready = setOf(ann, bea))
        val people = listOf(Person.BILL, Person.TOM)
        val others = listOf(Person.ALEX, Person.SUSAN)

        assertEquals(emptyList<Int>(), dealt.fallen(bea))
        assertEquals(2, dealt.flipping(people).fallen(bea).size)
        assertEquals(dealt.flipping(people).fallen(bea), dealt.flipping(others).fallen(bea))
        assertEquals(dealt.flipping(people.take(1)).fallen(bea), dealt.flipping(people).flipping(people.take(1)).fallen(bea))
        assertEquals(emptyList<Int>(), dealt.flipping(people).fallen(ann))
        assertTrue(GuessWho.view(dealt, bea).piles.single { it.kind == PieceKind.TRAY }.pieces.all { (it as Portrait).person == null })
    }

    @Test
    fun whichSeemToFallIsRandom() = assertNotEquals(GuessWho.start(2, Rules.DEFAULT, seed = 1).falls, GuessWho.start(2, Rules.DEFAULT, seed = 2).falls)

    @Test
    fun onlyTheSeatWhoseTurnItIsCanMoveUntilItEndsIt() {
        assertEquals(emptyList<Move>(), start.moves(bea))

        val next = start.after(endTurn)
        assertEquals(bea, next.turn)
        assertEquals(emptyList<Move>(), next.moves(ann))
    }

    @Test
    fun aRightGuessWins() = assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea))), GuessWho.outcome(start.guessing(Person.SUSAN)))

    @Test
    fun aWrongGuessLoses() = assertEquals(outcomeOf(listOf(setOf(bea), setOf(ann))), GuessWho.outcome(start.guessing(Person.TOM)))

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
        val guessing = start.flipping(start.people - Person.TOM).after(GuessWho.guess)

        assertEquals(listOf(GuessWho.face(Person.TOM, ann)), guessing.moves(ann).filterIsInstance<Move.Play>().map { it.from })
        assertFalse(GuessWho.guess in start.flipping(start.people).moves(ann))
    }

    @Test
    fun whoeverItWasStandsOnEachTrayAtTheEnd() {
        val end = start.flipping(listOf(Person.SUSAN)).guessing(Person.TOM)

        for (seat in seats(2)) {
            assertEquals(true, end.shows(seat)[GuessWho.face(end.secretOf(seat.other), seat)]?.isUp)
        }
    }
}
