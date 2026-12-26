package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Headshot
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhositTest : GameContract<WhositState>(Whosit) {
    /** Mostly asks what it does not know yet, and guesses whoever could have said yes to all that each seat has. The Director could have said anything, and so is guessed last. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.moves.singleOrNull()?.let { return it }

        val plays = snapshot.moves.filterIsInstance<Move.Play>()
        val told = Questions.associateBy { it.told }
        val yeses = snapshot.view.facts.groupBy({ it.seats.single() }, { told[it.label] })
        val likely = plays.filter { play ->
            val known = yeses.getValue(checkNotNull(play.to.seat)).filterNotNull()
            val piece = snapshot.view.piles.first { it.id == play.from }.pieces[play.positions.single()]
            val role = Role.entries.firstOrNull { it.space == piece }

            if (role == null) known.none { it.phrase == piece } else known.all { true in role.answersTo(it) }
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

    private fun WhositState.making(move: Move, seat: Seat = turn) = Whosit.making(this, seat, move)

    private fun WhositState.moves(seat: Seat) = Whosit.legalMoves(this, seat)

    private fun WhositState.onward() = checkNotNull(Whosit.onward(this))

    private fun WhositState.asking(question: Question, whom: Seat) = after(Move.Play(Whosit.hand(turn), listOf(hand.indexOf(question)), Whosit.character(whom)))

    private fun WhositState.naming(vararg people: Role) = people.fold(after(Whosit.guess)) { state, person ->
        state.after(state.moves(turn).single { it is Move.Play && it.from == Whosit.face(person) })
    }

    /** Once the Answer Box has gone around after that and been opened. */
    private fun WhositState.guessing(vararg people: Role) = others.fold(naming(*people).onward()) { state, seat -> state.after(state.moves(seat).single(), seat) }.after(Whosit.open)

    private fun WhositState.shows(seat: Seat, pile: PileId): List<Piece?> = Whosit.view(this, seat).piles.first { it.id == pile }.pieces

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
        val won = start.guessing(Role.JUDGE, Role.WAITER)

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
    fun aYesIsSeenByAllAndItsAskerDrawsAndAsksOnOrGuesses() {
        val drawn = start.asking(Question.BLACK, bea).making(Whosit.yes, bea)

        assertEquals(setOf(Question.BLACK), drawn.yesesOf(bea))
        assertEquals(listOf("black"), Whosit.view(drawn, cy).facts.filter { bea in it.seats }.map { it.label })
        assertEquals(7, drawn.hand.size)
        assertEquals(ann, drawn.turn)
        assertEquals(setOf(Whosit.guess), drawn.moves(ann).filterNot { it is Move.Play }.toSet())
        assertTrue(drawn.moves(ann).any { it is Move.Play })
    }

    @Test
    fun aNoIsDiscardedAndItsAskerDrawsAndCanOnlyGuess() {
        val drawn = start.asking(Question.MALE, bea).making(Whosit.no, bea)

        assertEquals(listOf(Asked(Question.MALE)), drawn.discards)
        assertEquals(7, drawn.hand.size)
        assertEquals(listOf(Whosit.guess, endTurn), drawn.moves(ann))
        assertEquals(bea, drawn.after(endTurn).turn)
    }

    @Test
    fun aTurnCannotEndBeforeANoUnlessThereIsNothingToAsk() {
        assertFalse(endTurn in start.moves(ann))
        assertEquals(listOf(Whosit.guess, endTurn), table(Role.VAMPIRE, Role.JUDGE, Role.WAITER, hand = emptyList(), deck = emptyList()).moves(ann))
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
        val end = start.guessing(Role.JUDGE, Role.WAITER)

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea, cy))), Whosit.outcome(end))
    }

    @Test
    fun namingAnybodyWrongEndsTheTurnAndOnlyTheGuesserSeesHowMany() {
        val wrong = start.guessing(Role.JUDGE, Role.HERO)

        fun box(seat: Seat) = Whosit.view(wrong, seat).piles.filter { it.kind == PieceKind.MODEL }.flatMap { it.pieces }.map { (it as Token).name }
        assertNull(Whosit.outcome(wrong))
        assertEquals(listOf(listOf("Open Answer Box", "1 yes", "1 no"), listOf("Answer Box"), listOf("Answer Box")), wrong.seats.map(::box))
        assertEquals(listOf(listOf("1 yes, 1 no"), emptyList(), emptyList()), wrong.seats.map { seat -> Whosit.view(wrong, seat).facts.filter { it.isSecret }.map { it.label } })
        assertEquals(listOf(endTurn), wrong.moves(ann))
    }

    @Test
    fun theAnswerBoxGoesToEachInTurnAndTakesTheirChipOnlyWhereItIsTrue() {
        // Who would lie about anything else, and is told that they are somebody else
        val named = table(Role.VAMPIRE, Role.SPY, Role.GANGSTER).naming(Role.SPY, Role.HERO).onward()
        assertEquals(listOf(Notice("says you are the Spy", ann), Notice("has the Answer Box", bea)), listOf(bea, cy).map { Whosit.view(named, it).notice })
        assertEquals(listOf(emptyList(), listOf(Move.Play(AnswerBox.chip, listOf(0), AnswerBox.slot(isYes = true))), emptyList()), named.seats.map { named.moves(it) })

        val passed = named.after(named.moves(bea).single(), bea)
        assertEquals(listOf(emptyList(), emptyList(), listOf(Move.Play(AnswerBox.chip, listOf(0), AnswerBox.slot(isYes = false)))), passed.seats.map { passed.moves(it) })

        val back = passed.after(passed.moves(cy).single(), cy)
        assertEquals(listOf(listOf(Whosit.open), emptyList(), emptyList()), back.seats.map { back.moves(it) })
    }

    @Test
    fun onlyWhoeverPutAChipInSeesWhereItWent() {
        val named = start.naming(Role.JUDGE, Role.HERO).onward()
        val passed = named.after(named.moves(bea).single(), bea)

        fun chips(seat: Seat) = listOf(true, false).map { passed.shows(seat, AnswerBox.slot(it)).size }
        assertEquals(listOf(listOf(0, 0), listOf(1, 0), listOf(0, 0)), passed.seats.map(::chips))
        assertEquals(listOf(0, 0, 1), passed.seats.map { passed.shows(it, AnswerBox.chip).size })
    }

    @Test
    fun aGuessCanBeTakenBack() {
        val refused = start.asking(Question.MALE, bea).making(Whosit.no, bea)

        assertEquals(refused, refused.naming(Role.SPY).after(Whosit.back))
    }

    @Test
    fun aGuessShowsNobodyWhoAnotherReallyIs() {
        for (guessed in listOf(start.naming(Role.SPY), start.naming(Role.SPY, Role.HERO).onward())) {
            for (viewer in guessed.seats) {
                val cards = Whosit.view(guessed, viewer).piles.flatMap { it.pieces }.filterIsInstance<Headshot>().filter { it.traits != null }

                assertEquals(listOf(guessed.characterOf(viewer).card) + guessed.guesses.values.map { it.card }, cards.sortedBy { it != guessed.characterOf(viewer).card })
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
    }
}
