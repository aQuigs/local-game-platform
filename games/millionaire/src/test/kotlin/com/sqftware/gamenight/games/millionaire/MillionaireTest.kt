package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.games.millionaire.Millionaire.final
import com.sqftware.gamenight.games.millionaire.Millionaire.lockIn
import com.sqftware.gamenight.games.millionaire.Millionaire.stay
import com.sqftware.gamenight.games.millionaire.Millionaire.use
import com.sqftware.gamenight.games.millionaire.Millionaire.walk
import com.sqftware.gamenight.games.millionaire.Millionaire.walkForSure
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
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
    private val timed = Rules.DEFAULT.with(Millionaire.timedOption, true)

    /** The question after so many, with what each of those who are [out] left with. Every one is right as A, with B the wrong answer that 50:50 leaves, and every order as "BADC". */
    private fun asking(asked: Int = 0, players: Int = 3, out: Map<Seat, Int> = emptyMap(), rules: Rules = Rules.DEFAULT) = Millionaire.start(players, rules, seed = 1).let { dealt ->
        dealt.copy(
            questions = dealt.questions.map { it.copy(right = 0, decoy = 1) },
            orders = dealt.orders.map { it.copy(right = "BADC") },
            won = seats(players).map(out::get),
            asked = asked,
            phase = Phase.ANSWERING,
        )
    }

    private fun MillionaireState.moves(seat: Seat) = Millionaire.legalMoves(this, seat)
    private fun MillionaireState.onward() = checkNotNull(Millionaire.onward(this))

    /** Once someone is to act, or it is over. */
    private fun MillionaireState.settled(): MillionaireState = if (isOver) this else Millionaire.onward(this)?.settled() ?: this

    private fun MillionaireState.played(seat: Seat, vararg moves: Move) = moves.fold(this) { state, move -> Millionaire.play(state, seat, move) }

    /** With the [answers] of the first seats in turn, where null is to walk away. */
    private fun MillionaireState.replying(vararg answers: Int?) = answers.foldIndexed(this) { index, state, answer -> if (answer == null) state.played(Seat(index), walk, walkForSure) else state.played(Seat(index), final(answer)) }

    private fun MillionaireState.locking(seat: Seat, order: String, took: Duration) = Millionaire.clocked(played(seat, lockIn.copy(text = order)), seat, took)

    private fun MillionaireState.panels(seat: Seat) = Millionaire.view(this, seat).piles.map { it.pieces.single() as Panel }
    private fun MillionaireState.said(seat: Seat) = Millionaire.view(this, seat).notice?.text

    /** The lines of what [seat] is shown of the others, as "Locked in 2 of 3". */
    private fun MillionaireState.lines(seat: Seat) = Millionaire.view(this, seat).piles.filter { it.id.name.startsWith("line") }.map { pile -> (pile.pieces.single() as Panel).run { "$lead $words" } }

    private fun MillionaireState.shares(seat: Seat) = panels(seat).map { it.words }.filter { '%' in it }

    /** All that [seat] could notice, whichever way. */
    private fun MillionaireState.noticed(seat: Seat) =
        listOf(Millionaire.view(this, seat), moves(seat), Millionaire.waitingOn(this, seats.toSet()), Millionaire.timer(this), Millionaire.onward(this) == null, Millionaire.pause(this))

    @Test
    fun whoeverWatchesIsNotToldWhichAnswerIsRight() {
        val asked = asking()
        val (one, other) = listOf(asked, asked.copy(questions = asked.questions.map { it.copy(right = 2, decoy = 3) })).map { Millionaire.watched(it, TableView(emptyList())) }

        assertEquals(one, other)
    }

    @Test
    fun aQuestionIsOverOnceEveryoneStillInHasAnswered() {
        val waiting = asking().replying(0, 2)
        assertEquals(setOf(cat), Millionaire.waitingOn(waiting, setOf(cat)))
        assertEquals("an answer is final", emptyList<Move>(), waiting.moves(ann))
        assertEquals("and leaves what another is about to answer as it was", asking().moves(cat), waiting.moves(cat))
        for (seat in listOf(ann, bob, cat)) assertEquals(listOf("Locked in 2 of 3"), waiting.lines(seat))

        val judged = waiting.played(cat, final(0)).onward()
        assertEquals(listOf("{0} A", "{1} C", "{2} A"), judged.lines(cat))
        assertEquals("That's right, for $100!", judged.said(ann))
        assertEquals("It's A. You're out with $0.", judged.said(bob))
        assertEquals(listOf(ann, cat), judged.settled().stillIn)
        assertEquals(1, judged.settled().asked)
    }

    @Test
    fun aWrongAnswerLeavesOnlyWhatIsSafe() {
        val kept = listOf(0, 4, 5, 9, 10, 14).map { asked -> asking(asked).replying(1, 1, 1).onward().leftWith(ann) }

        assertEquals(listOf(0, 0, 1_000, 1_000, 32_000, 32_000), kept)
    }

    @Test
    fun walkingAwayKeepsItAllOnceThereIsAnything() {
        assertFalse(walk in asking().moves(ann))

        val tenth = asking(asked = 9)
        val sure = tenth.played(ann, walk)
        assertEquals("Leave with $16,000?", Millionaire.view(sure, ann).ask)
        assertEquals(tenth, sure.played(ann, stay))
        assertEquals("You're walking away with $16,000.", sure.played(ann, walkForSure).said(ann))

        val judged = tenth.replying(null, 0, 0).onward()
        assertEquals("It's A. You walk away with $16,000.", judged.said(ann))
        assertEquals("{0} Walks away", judged.lines(bob).first())
        assertTrue(Fact("Out", "$16K", setOf(ann)) in Millionaire.view(judged, bob).facts)
    }

    @Test
    fun whoeverIsOutAnswersOnAsTheAudienceAndNobodyWaitsForThem() {
        val fourth = asking(asked = 3, out = mapOf(bob to 0, cat to 100))
        assertEquals(List(4, ::final), fourth.moves(cat))
        assertEquals(setOf(ann), Millionaire.waitingOn(fourth, setOf(ann, bob, cat)))
        assertEquals("What does the audience say?", fourth.said(cat))

        assertEquals(listOf("Locked in 0 of 1", "Audience 1 of 2"), fourth.played(cat, final(0)).lines(ann))
        assertEquals("It's A. You had it!", fourth.played(cat, final(0)).replying(0).onward().said(cat))

        val unasked = fourth.replying(0).onward()
        assertEquals("{2} –", unasked.lines(ann).last())
        assertEquals("one goes on alone, and the others for no money", 4 to 100, unasked.settled().run { asked to money(cat) })
    }

    @Test
    fun halvesLeaveTheRightAnswerAndAWrongOneForThatQuestionAlone() {
        val halved = asking().played(ann, use(Lifeline.HALVES))

        assertEquals(listOf(final(0), final(1), use(Lifeline.AUDIENCE), use(Lifeline.PHONE)), halved.moves(ann))
        assertEquals(2, halved.panels(ann).count { it == Panel(PanelMake.ANSWER) })

        val next = halved.replying(0, 0, 0).settled()
        assertEquals(List(4, ::final) + use(Lifeline.AUDIENCE) + use(Lifeline.PHONE) + walk, next.moves(ann))
    }

    @Test
    fun theAudienceIsEveryoneElseAndFillsInAsTheyAnswer() {
        val early = asking(asked = 1, players = 4, out = mapOf(cat to 0)).played(ann, use(Lifeline.AUDIENCE))
        assertEquals(List(4) { "0%" }, early.shares(ann))
        assertEquals("Answer, or wait for the others", Millionaire.view(early, ann).ask)

        val some = early.played(bob, final(1)).played(cat, final(2))
        assertEquals(listOf("0%", "50%", "50%", "0%"), some.shares(ann))

        val late = asking(asked = 1).played(bob, walk, walkForSure).played(cat, final(3)).played(ann, use(Lifeline.AUDIENCE))
        assertEquals("not a vote", listOf("0%", "0%", "0%", "100%"), late.shares(ann))
        assertEquals("Pick an answer", Millionaire.view(late, ann).ask)
    }

    @Test
    fun aFriendsAnswerIsSeenByNameAsSoonAsThereIsOne() {
        val dialing = asking().played(ann, use(Lifeline.PHONE))
        assertEquals(listOf<Move>(Move.Point(bob), Move.Point(cat)), dialing.moves(ann))

        val called = dialing.played(ann, Move.Point(cat))
        assertEquals("{2} Thinking", called.lines(ann).last())
        assertEquals("Answer, or wait for {2}", Millionaire.view(called, ann).ask)
        assertTrue("or two might wait for each other", final(0) in called.moves(ann))

        for (told in listOf(called.played(cat, final(3)), asking().played(cat, final(3)).played(ann, use(Lifeline.PHONE), Move.Point(cat)))) {
            assertEquals(listOf("Locked in 1 of 3", "{2} Says D"), told.lines(ann))
        }
    }

    @Test
    fun withOneFriendThereIsNobodyToPickAndNobodyWaitsForOneWhoWalksAway() {
        val called = asking(asked = 1, players = 2).played(ann, use(Lifeline.PHONE))
        assertEquals("{1} Thinking", called.lines(ann).last())

        val walked = called.played(bob, walk, walkForSure)
        assertEquals("{1} Doesn't know", walked.lines(ann).last())
        assertEquals("Pick an answer", Millionaire.view(walked, ann).ask)
        assertEquals("The others don't know", Millionaire.view(walked.played(ann, use(Lifeline.AUDIENCE)), ann).ask)
    }

    @Test
    fun theGameIsOverOnceNobodyIsStillInAndTheMostMoneyWins() {
        val over = asking(asked = 3, out = mapOf(bob to 0)).played(ann, walk, walkForSure).played(cat, final(1)).settled()

        assertEquals("lower places may be shared", outcomeOf(listOf(setOf(ann), setOf(bob, cat))), Millionaire.outcome(over))
        assertTrue("for the result to tell", Fact("$300", seats = setOf(ann)) in Millionaire.view(over, ann).facts)
    }

    @Test
    fun theLastRightAnswerMakesAMillionaire() {
        val judged = asking(asked = 14).replying(0, 1, null).onward()
        assertEquals("You're a millionaire!", judged.said(ann))
        assertEquals(listOf(1_000_000, 32_000, 500_000), judged.seats.map(judged::money))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(cat), setOf(bob))), Millionaire.outcome(judged.settled()))
    }

    @Test
    fun theAudienceCountsNoRightAnswers() {
        val results = Millionaire.results(asking(asked = 14, players = 2, out = mapOf(ann to 0)), players = 2, ann to final(0), bob to final(0))

        assertEquals(listOf(0, 1), results.line("Right answers"))
    }

    @Test
    fun aTieForFirstGoesToTheFastestOfThoseTiedWithTheRightOrder() {
        val tied = asking(asked = 2, players = 4, out = mapOf(Seat(3) to 100)).replying(null, null, null).settled()
        assertEquals(Phase.RACING, tied.phase)
        assertEquals(setOf(ann, bob, cat), tied.leaders)
        assertEquals("the others watch", emptyList<Move>(), tied.moves(Seat(3)))

        val over = tied.locking(ann, "ABCD", 2.seconds).locking(bob, "BADC", 9.seconds).locking(cat, "BADC", 4.seconds).settled()
        assertEquals(outcomeOf(listOf(setOf(cat), setOf(ann, bob), setOf(Seat(3))), mapOf(0 to "fastest finger")), Millionaire.outcome(over))
    }

    @Test
    fun whereNobodyTiedHasTheRightOrderThereIsAnotherUntilThereAreNoMore() {
        val races = generateSequence(asking(players = 2).replying(1, 2).settled()) { race -> Millionaire.timeUp(race).settled().takeUnless { it.isOver } }.toList()
        assertEquals(listOf(4, 3, 2, 1), races.map { it.orders.size })

        assertEquals("and then they share the place", outcomeOf(listOf(setOf(ann, bob))), Millionaire.outcome(Millionaire.timeUp(races.last()).settled()))
    }

    @Test
    fun withAClockWhoeverHasNotAnsweredInTimeWalksAway() {
        assertNull(Millionaire.timer(asking()))
        assertEquals(listOf(15, 30, 45).map { it.seconds }, listOf(4, 5, 10).map { Millionaire.timer(asking(it, rules = timed)) })

        val late = Millionaire.timeUp(asking(asked = 2, rules = timed).replying(0, 1))
        assertEquals(Sound.TIME_UP, Millionaire.view(late, ann).notice?.sound)
        assertEquals(listOf(null, 0, 200), late.onward().run { seats.map(::leftWith) })
    }

    /** Nor does their phone sound it. A reply shows on every phone, as one that sounds alone tells the room who asked the audience. */
    @Test
    fun nobodyNoticesWhatAnotherDoesBeforeTheQuestionIsOver() = everyMatch { match, told ->
        val state = match.state.takeIf { it.phase == Phase.ANSWERING } ?: return@everyMatch
        val before = match.seats.associateWith { state.noticed(it) }

        for (seat in match.able - state.leaving) {
            val others = match.seats - seat
            val (answers, quiet) = state.moves(seat).partition { it in List(4, ::final) }
            for (move in quiet) state.played(seat, move).let { after -> others.forEach { assertEquals("$told: $seat, $move", before[it], after.noticed(it)) } }

            // Nor what it was that one replied, unless they have asked. Whoever is picking a friend cannot yet
            if (answers.isEmpty()) continue

            val replies = answers.map { state.played(seat, it) } + if (walk in quiet) listOf(state.played(seat, walk, walkForSure)) else emptyList()
            assertTrue("$told: $seat replies, heard by only some", match.seats.none { state.panels(it) == replies.last().panels(it) })
            val unasked = others.filter { !state.hasHelp(it, Lifeline.AUDIENCE) && state.friend(it) != seat }
            for (other in unasked) assertEquals("$told: $seat replies", 1, replies.distinctBy { it.noticed(other) }.size)
        }
    }

    @Test
    fun nothingTellsWhichAnswerIsRightUntilItIsJudged() {
        val race = asking(players = 2).replying(1, 1).settled().locking(ann, "BADC", 3.seconds)

        for (state in listOf(asking(), asking().replying(0, 1, 2), race)) {
            val changed = state.copy(questions = state.questions.map { it.copy(right = 2, decoy = 3) }, orders = state.orders.map { it.copy(right = "DCBA") })

            for (seat in state.seats) assertEquals(Millionaire.view(state, seat), Millionaire.view(changed, seat))
        }
    }

    @Test
    fun aQuestionIsNotAskedAgainWhileThereIsAnother() {
        val games = generateSequence(emptyList<String>()) { had -> had + Millionaire.drew(Millionaire.start(8, Rules.DEFAULT, seed = 1, had)) }

        assertEquals(12 * (15 + 4), games.elementAt(12).distinct().size)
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
