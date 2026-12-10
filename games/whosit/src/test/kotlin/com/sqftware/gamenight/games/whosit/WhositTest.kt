package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Headshot
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Role
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhositTest : GameContract<WhositState>(Whosit) {
    /** Mostly asks what it does not know yet, and guesses whoever could have said yes to all that each seat has. The Director could have said anything, and so is guessed last. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val plays = snapshot.moves.filterIsInstance<Move.Play>()
        val told = Questions.associateBy { it.told }
        val yeses = snapshot.view.facts.groupBy({ it.seats.single() }, { told[it.label] })
        val likely = plays.filter { play ->
            val known = yeses.getValue(checkNotNull(play.to.seat)).filterNotNull()
            val person = Role.entries.firstOrNull { Whosit.face(it) == play.from }

            if (person == null) Questions.none { it.phrase == snapshot.view.piles.first { pile -> pile.id == play.from }.pieces[play.positions.single()] && it in known } else known.all { true in person.answersTo(it) }
        }
        val sure = likely.filterNot { it.from == Whosit.face(Role.DIRECTOR) }.ifEmpty { likely }

        return if (sure.isEmpty() || random.nextInt(8) == 0) snapshot.moves.random(random) else sure.random(random)
    }

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    /** Ann's turn, with Bea as the Judge, and seven cards each. */
    private val start = table(Role.VAMPIRE, Role.JUDGE, Role.WAITER)

    private fun table(vararg people: Role, hand: List<Question> = listOf(Question.MALE, Question.BLACK, Question.ANY, Question.HAT, Question.HAT, Question.TIE, Question.TIE), deck: List<Question> = listOf(Question.CHILD, Question.WHITE)) =
        WhositState(people.toList(), people.map { hand }, deck, turn = ann, seed = 1)

    private fun WhositState.after(move: Move, seat: Seat = turn) = Whosit.play(this, seat, move)

    private fun WhositState.moves(seat: Seat) = Whosit.legalMoves(this, seat)

    private fun WhositState.onward() = checkNotNull(Whosit.onward(this))

    private fun WhositState.asking(question: Question, whom: Seat) = after(Move.Play(Whosit.hand(turn), listOf(hand.indexOf(question)), Whosit.character(whom)))

    private fun WhositState.naming(vararg people: Role) = people.fold(after(Whosit.guess)) { state, person ->
        state.after(state.moves(turn).single { it is Move.Play && it.from == Whosit.face(person) })
    }

    private fun WhositState.shows(seat: Seat, pile: PileId): List<Piece?> = Whosit.view(this, seat).piles.first { it.id == pile }.pieces

    @Test
    fun thereAreTwentyCharactersAndFortyEightCards() {
        assertEquals(20, Role.entries.size)
        assertEquals(48, Question.entries.sumOf { it.cards })
    }

    @Test
    fun eachQuestionIsTrueOfAsManyAsOnTheirCards() {
        val counts = Questions.associateWith { question -> Role.entries.count(question::isTrueOf) }

        assertEquals("CHILD=4 ADULT=15 MALE=10 FEMALE=9 RED_ROOM=5 BLUE_ROOM=4 GOLD_ROOM=10 BLACK=6 WHITE=9 ORIENTAL=4 MOUSTACHE=5 SMOKE=5 HOLDING=10 JEWELRY=2 GLASSES=4 TIE=7 HAT=6", counts.entries.joinToString(" "))
    }

    @Test
    fun everyoneIsSomebodyElseWithSevenCardsOrFiveAtALargeTable() {
        for (players in Whosit.players) {
            val dealt = Whosit.start(players, Rules.DEFAULT, seed = 1)

            assertEquals(players, dealt.characters.distinct().size)
            assertEquals(List(players) { if (players < 5) 7 else 5 }, dealt.hands.map { it.size })
            assertEquals(48, dealt.hands.flatten().size + dealt.deck.size)
        }
    }

    @Test
    fun onlyASeatItselfSeesWhoItIsUntilTheGameIsWon() {
        val won = start.naming(Role.JUDGE, Role.WAITER).onward()

        for (viewer in start.seats) {
            for (seat in start.seats) {
                assertEquals(start.characterOf(seat).card.takeIf { seat == viewer }, start.shows(viewer, Whosit.character(seat)).single())
                assertEquals(start.characterOf(seat).card, won.shows(viewer, Whosit.character(seat)).first())
            }
        }
    }

    @Test
    fun nobodySeesAnothersHand() = assertEquals(listOf(Whosit.hand(bea)), Whosit.view(start, bea).piles.map { it.id }.filter { it.name == "hand" })

    @Test
    fun whoeverIsAskedCanOnlyTellTheTruthUnlessTheyAreInACorner() {
        val answers = mapOf(
            Role.JUDGE to listOf(Whosit.no, Whosit.yes),
            Role.CENSOR to listOf(Whosit.no, Whosit.no),
            Role.GANGSTER to listOf(Whosit.no, Whosit.yes),
            Role.SPY to listOf(Whosit.yes, Whosit.yes),
        )

        for ((person, expected) in answers) {
            val table = table(Role.VAMPIRE, person, Role.WAITER)

            assertEquals("$person", expected, listOf(Question.MALE, Question.BLACK).map { table.asking(it, bea).moves(bea).single() })
        }
        assertEquals(setOf(Whosit.yes, Whosit.no), table(Role.VAMPIRE, Role.DIRECTOR, Role.WAITER).asking(Question.MALE, bea).moves(bea).toSet())
    }

    @Test
    fun aYesIsSeenByAllAndItsAskerDrawsAndMayGoOn() {
        val said = start.asking(Question.BLACK, bea).after(Whosit.yes, bea)
        val drawn = said.onward()

        assertEquals(setOf(Question.BLACK), drawn.yesesOf(bea))
        assertEquals(listOf("black"), Whosit.view(drawn, cy).facts.filter { bea in it.seats }.map { it.label })
        assertEquals(7, drawn.hand.size)
        assertEquals(ann, drawn.turn)
        assertTrue(drawn.moves(ann).containsAll(listOf(Whosit.guess, Whosit.endTurn)))
        assertNull(Whosit.onward(drawn))
    }

    @Test
    fun aNoIsDiscardedAndItsAskerDrawsAndCanOnlyGuess() {
        val drawn = start.asking(Question.MALE, bea).after(Whosit.no, bea).onward()

        assertEquals(listOf(Asked(Question.MALE)), drawn.discards)
        assertEquals(7, drawn.hand.size)
        assertEquals(listOf(Whosit.guess, Whosit.endTurn), drawn.moves(ann))
        assertEquals(bea, drawn.after(Whosit.endTurn).turn)
    }

    @Test
    fun aTurnCannotEndBeforeAnythingIsAskedUnlessThereIsNothingToAsk() {
        assertFalse(Whosit.endTurn in start.moves(ann))
        assertEquals(listOf(Whosit.guess, Whosit.endTurn), table(Role.VAMPIRE, Role.JUDGE, Role.WAITER, hand = emptyList(), deck = emptyList()).moves(ann))
    }

    @Test
    fun aCardForAnyQuestionLiesAsTheOneAskedAndGoesBackToTheDeckAsItself() {
        val choosing = start.copy(deck = emptyList()).asking(Question.ANY, bea)
        assertEquals(Questions.map { Whosit.choice(it) }, choosing.moves(ann).map { (it as Move.Take).from })

        val asked = choosing.after(Move.Take(Whosit.choice(Question.CHILD), Whosit.asked))
        val refused = asked.after(Whosit.no, bea)
        assertEquals(listOf(Question.CHILD.phrase), refused.shows(cy, Whosit.discards))

        val shuffled = refused.onward()
        assertEquals(listOf(Question.ANY), shuffled.deck)
        assertEquals(emptyList<Asked>(), shuffled.discards)
    }

    @Test
    fun withNoCardsLeftNoneIsDrawn() = assertNull(Whosit.onward(start.copy(deck = emptyList()).asking(Question.BLACK, bea).after(Whosit.yes, bea)))

    @Test
    fun namingEverybodyRightWins() {
        val end = start.naming(Role.JUDGE, Role.WAITER).onward()

        assertEquals(Outcome(listOf(setOf(ann), setOf(bea, cy))), Whosit.outcome(end))
    }

    @Test
    fun namingAnybodyWrongEndsTheTurnAndOnlyTheGuesserSeesHowMany() {
        val wrong = start.naming(Role.JUDGE, Role.HERO).onward()

        assertNull(Whosit.outcome(wrong))
        assertEquals(listOf("1 yes", "1 no"), wrong.shows(ann, Whosit.asked).map { (it as Phrase).words })
        assertEquals(listOf(null, null), wrong.shows(bea, Whosit.asked))
        assertEquals(listOf(Whosit.endTurn), wrong.moves(ann))
    }

    @Test
    fun aGuessIsSeenByAllAndCanBeTakenBack() {
        val refused = start.asking(Question.MALE, bea).after(Whosit.no, bea).onward()
        val guessing = refused.naming(Role.SPY)

        for (viewer in seats(3)) {
            assertEquals(Role.SPY.card, guessing.shows(viewer, Whosit.character(bea)).last())
        }
        assertEquals(refused, guessing.after(Whosit.back))
    }

    @Test
    fun aGuessShowsNobodyWhoAnotherReallyIs() {
        for (guessed in listOf(start.naming(Role.SPY), start.naming(Role.SPY, Role.HERO).onward())) {
            for (viewer in guessed.seats) {
                val cards = Whosit.view(guessed, viewer).piles.flatMap { it.pieces }.filterIsInstance<Headshot>().filter { it.traits != null }

                assertEquals(listOf(guessed.characterOf(viewer).card) + guessed.guesses.values.map { it.card }, cards.sortedBy { it.role != guessed.characterOf(viewer) })
            }
        }
    }

    @Test
    fun nobodyIsNamedTwiceOrAsTheGuesser() {
        val named = start.naming(Role.SPY).moves(ann).filterIsInstance<Move.Play>()

        assertEquals(Role.entries.map(Whosit::face).toSet() - Whosit.face(Role.SPY) - Whosit.face(Role.VAMPIRE), named.map { it.from }.toSet())
        assertEquals(setOf(Whosit.character(cy)), named.map { it.to }.toSet())
    }

    @Test
    fun everybodyIsOnTheBoardOfEveryoneButWhoeverIsChoosingAQuestion() {
        val choosing = start.asking(Question.ANY, bea)

        fun faces(viewer: Seat) = Whosit.view(choosing, viewer).piles.count { it.id in Role.entries.map(Whosit::face) }
        assertEquals(listOf(0, 20, 20), start.seats.map(::faces))
        assertNotNull(Whosit.view(choosing, ann).piles.firstOrNull { it.id == Whosit.choice(Question.CHILD) })
    }
}
