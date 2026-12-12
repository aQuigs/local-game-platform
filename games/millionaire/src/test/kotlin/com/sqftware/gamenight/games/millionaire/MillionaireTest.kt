package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.games.millionaire.Millionaire.final
import com.sqftware.gamenight.games.millionaire.Millionaire.lockIn
import com.sqftware.gamenight.games.millionaire.Millionaire.say
import com.sqftware.gamenight.games.millionaire.Millionaire.use
import com.sqftware.gamenight.games.millionaire.Millionaire.walk
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MillionaireTest : GameContract<MillionaireState>(Millionaire) {
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    /** Every order is right as "BADC", and every question as A, with B the wrong answer that 50:50 leaves. */
    private fun dealt(players: Int = 3, rules: Rules = Rules.DEFAULT) = Millionaire.start(players, rules, seed = 1).let { dealt ->
        dealt.copy(
            ladders = dealt.ladders.map { ladder -> ladder.map { it.copy(right = 0, decoy = 1) } },
            orders = dealt.orders.map { it.copy(right = "BADC") },
            line = List(players, ::Seat),
        )
    }

    private fun MillionaireState.moves(seat: Seat) = Millionaire.legalMoves(this, seat)
    private fun MillionaireState.onward() = checkNotNull(Millionaire.onward(this))

    /** Once someone is to act. */
    private fun MillionaireState.settled(): MillionaireState = Millionaire.onward(this)?.settled() ?: this

    private fun MillionaireState.locking(seat: Seat, order: String, took: Duration) = Millionaire.clocked(Millionaire.play(this, seat, lockIn.copy(text = order)), seat, took)

    /** With [seat] at its question after [rights] right answers. */
    private fun MillionaireState.seating(seat: Seat, rights: Int = 0) = copy(sat = sat + seat, phase = Phase.ANSWERING, rights = rights, used = emptySet())

    private fun MillionaireState.played(move: Move, seat: Seat = hot) = Millionaire.play(this, seat, move)

    private fun MillionaireState.panels(make: PanelMake) = Millionaire.view(this, ann).piles.filter { (it.pieces.single() as Panel).make == make }.map { it.pieces.single() as Panel }

    @Test
    fun theFastestWithTheRightOrderTakesTheHotSeat() {
        val ranked = dealt().settled().locking(ann, "ABCD", 2.seconds).locking(bob, "BADC", 9.seconds).locking(cat, "BADC", 4.seconds)

        assertEquals(listOf(cat, bob), ranked.ranked.map { it.first })
        assertEquals(cat, ranked.settled().hot)
    }

    @Test
    fun whereNobodyHasTheRightOrderThereIsAnotherUntilThereAreNoMoreAndThenAnyoneGoes() {
        val (missed, last) = dealt().let { listOf(it, it.copy(orders = it.orders.take(1))) }.map { Millionaire.timeUp(it.settled()).settled() }

        assertEquals(Phase.RACING to 4, missed.phase to missed.orders.size)
        assertEquals(ann, last.hot)
    }

    @Test
    fun onlyThoseWhoHaveYetToTakeTheHotSeatRaceForItAndTheLastOfThemGoesWithoutOne() {
        val second = dealt().seating(ann, rights = 1).played(walk).settled()
        assertEquals(Phase.RACING, second.phase)
        assertEquals(emptyList<Move>(), second.moves(ann))
        assertEquals(listOf<Move>(lockIn), second.moves(bob))

        val third = second.seating(bob, rights = 1).played(walk).settled()
        assertEquals(Phase.ANSWERING to cat, third.phase to third.hot)
    }

    @Test
    fun aRightAnswerGoesOnToAHarderQuestionThatIsWorthMore() {
        val next = dealt().seating(ann).played(final(0)).settled()

        assertEquals(1, next.rights)
        assertEquals(dealt().ladders[0][1].ask, next.question.ask)
        assertEquals("$100", next.panels(PanelMake.WINNINGS).single().words)
    }

    @Test
    fun aWrongAnswerLeavesOnlyWhatIsSafe() {
        val kept = listOf(0, 4, 5, 9, 10, 14).map { rights -> dealt().seating(ann, rights).played(final(1)).onward().won[0] }

        assertEquals(listOf(0, 0, 1_000, 1_000, 32_000, 32_000), kept)
    }

    @Test
    fun walkingAwayKeepsItAllOnceThereIsAnything() {
        assertFalse(walk in dealt().seating(ann).moves(ann))
        assertEquals(16_000, dealt().seating(ann, rights = 9).played(walk).won[0])
    }

    @Test
    fun theLastRightAnswerMakesAMillionaire() {
        val state = dealt().seating(ann, rights = 14).played(final(0)).onward()

        assertEquals(1_000_000, state.won[0])
        assertEquals("{0} is a millionaire!", state.notice.text)
        assertEquals(listOf("$1,000,000"), state.panels(PanelMake.LIT_RUNG).map { it.words })
    }

    @Test
    fun halvesLeaveTheRightAnswerAndAWrongOne() {
        val halved = dealt().seating(ann).played(use(Lifeline.HALVES)).settled()

        assertEquals(listOf(final(0), final(1), use(Lifeline.AUDIENCE), use(Lifeline.PHONE)), halved.moves(ann))
        assertEquals(2, halved.panels(PanelMake.ANSWER).count { it.words.isEmpty() })
        assertEquals("only for this question", 4, halved.played(final(0)).settled().answers.size)
    }

    @Test
    fun theAudienceIsEveryoneElseAndIsShownOnceAllHaveVoted() {
        val asked = dealt().seating(ann).played(use(Lifeline.AUDIENCE)).settled()
        assertEquals(emptyList<Move>(), asked.moves(ann))

        val voted = asked.played(say(2), bob)
        assertEquals(emptyList<Move>(), voted.moves(bob))
        assertEquals(emptyList<Panel>(), voted.panels(PanelMake.BAR))

        assertEquals(listOf("0%", "50%", "50%", "0%"), voted.played(say(1), cat).settled().panels(PanelMake.PLAIN).map { it.words }.filter { '%' in it })
        assertEquals("or their time is up", listOf("0%", "0%", "100%", "0%"), Millionaire.timeUp(voted).settled().panels(PanelMake.PLAIN).map { it.words }.filter { '%' in it })
    }

    @Test
    fun whoeverIsCalledAnswersOnTheirOwnPhoneForEveryoneToSee() {
        val called = dealt().seating(ann).played(use(Lifeline.PHONE)).played(Move.Point(cat)).settled()
        assertEquals(emptyList<Move>() to 4, called.moves(bob) to called.moves(cat).size)

        val told = called.played(say(3), cat).settled()
        assertEquals(Phase.ANSWERING, told.phase)
        assertTrue(told.panels(PanelMake.PLAIN).any { it.lead == "{2} says D" && it.words == told.question.answers[3] })
    }

    @Test
    fun withOneFriendThereIsNobodyToPick() = assertEquals(Help.Call(bob), dealt(players = 2).seating(ann).played(use(Lifeline.PHONE)).help)

    @Test
    fun aFriendWhoSaysNothingInTimeIsNoHelpAndTheLifelineIsGone() {
        val state = Millionaire.timeUp(dealt(players = 2).seating(ann).played(use(Lifeline.PHONE)).settled()).settled()

        assertEquals(Phase.ANSWERING, state.phase)
        assertFalse(use(Lifeline.PHONE) in state.moves(ann))
    }

    @Test
    fun withAClockTimeRunningOutIsWalkingAway() {
        val timed = dealt(rules = Rules.DEFAULT.with(Millionaire.timedOption, true))

        assertNull(Millionaire.timer(dealt().seating(ann)))
        assertEquals(listOf(15, 30, 45).map { it.seconds }, listOf(4, 5, 10).map { Millionaire.timer(timed.seating(ann, it)) })

        val late = Millionaire.timeUp(timed.seating(ann, rights = 2))
        assertEquals(200, late.won[0])
        assertEquals("Time's up. {0} leaves with $200.", late.notice.text)
    }

    @Test
    fun theAudienceHasItsOwnTimeHoweverLittleIsLeftForTheQuestion() {
        val sixth = dealt(rules = Rules.DEFAULT.with(Millionaire.timedOption, true)).seating(ann, rights = 5)
        val game = object : Game<MillionaireState> by Millionaire {
            override fun start(players: Int, rules: Rules, seed: Long) = sixth
        }
        val match = Match.start(game, players = 3, Rules.DEFAULT, seed = 1)
        val voting = checkNotNull(match.play(ann, use(Lifeline.AUDIENCE), seen = 0)?.onward)

        assertEquals(Phase.VOTING to match.timer, voting.state.phase to voting.timer)
        assertEquals(voting.version, voting.timerSince)
    }

    @Test
    fun theMostMoneyWinsAndOfEqualSumsTheOneWonFirst() {
        val over = dealt().copy(sat = listOf(bob, cat)).seating(ann, rights = 5).copy(won = listOf(null, 0, 1_000)).played(walk).settled()

        assertEquals(Outcome(listOf(setOf(cat), setOf(ann), setOf(bob))), Millionaire.outcome(over))
    }

    @Test
    fun nothingTellsWhichAnswerIsRightUntilItIsJudged() {
        val others = mapOf(ann to Attempt("BADC", 3.seconds))
        val asked = dealt().seating(ann)
        val unsaid = listOf(asked, asked.played(use(Lifeline.AUDIENCE)), asked.played(final(2))).map { it to it.copy(ladders = it.ladders.map { ladder -> ladder.map { one -> one.copy(right = 2, decoy = 3) } }) } +
            (dealt().settled().copy(attempts = others) to dealt().settled().let { it.copy(attempts = mapOf(ann to Attempt("ABCD")), orders = it.orders.map { one -> one.copy(right = "DCBA") }) })

        for ((one, other) in unsaid) assertEquals(Millionaire.view(one, bob), Millionaire.view(other, bob))
    }

    @Test
    fun everyQuestionCanBeAsked() {
        for (question in Written.questions) {
            assertTrue(question.ask, question.ask.length <= 110 && question.answers.all { it.length in 1..26 })
            assertEquals(question.ask, 4, question.answers.distinctBy(String::lowercase).size)
        }

        assertEquals((1..15).associateWith { 24 }, Written.questions.groupingBy { it.level }.eachCount())
        assertEquals(Written.questions.size, Written.questions.distinctBy { it.ask }.size)
    }

    @Test
    fun everyOrderCanBeAsked() {
        for (order in Written.orders) {
            assertTrue(order.ask, order.ask.startsWith("Put ") && order.ask.length <= 110 && order.answers.all { it.length in 1..22 })
            assertEquals(order.ask, 4, order.answers.distinctBy(String::lowercase).size)
        }

        assertEquals(50, Written.orders.distinctBy { it.ask }.size)
    }
}
