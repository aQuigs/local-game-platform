package com.sqftware.gamenight.games.jeopardy

import com.sqftware.gamenight.games.jeopardy.Jeopardy.answer
import com.sqftware.gamenight.games.jeopardy.Jeopardy.buzz
import com.sqftware.gamenight.games.jeopardy.Jeopardy.finish
import com.sqftware.gamenight.games.jeopardy.Jeopardy.nextClue
import com.sqftware.gamenight.games.jeopardy.Jeopardy.overrule
import com.sqftware.gamenight.games.jeopardy.Jeopardy.pick
import com.sqftware.gamenight.games.jeopardy.Jeopardy.wager
import com.sqftware.gamenight.games.jeopardy.Jeopardy.wagerAll
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.isAnswer
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JeopardyTest : GameContract<JeopardyState>(Jeopardy) {
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    /** Ann picks first, and the only Daily Doubles are the last of the first category, and of the first two in the second round. */
    private fun dealt(players: Int = 3, rules: Rules = Rules.DEFAULT) = Jeopardy.start(players, rules, seed = 1).copy(picker = ann, doubles = listOf(setOf(DOUBLE), setOf(DOUBLE, DOUBLE + Category.DEEP)))

    private fun JeopardyState.played(seat: Seat, move: Move) = Jeopardy.play(this, seat, move)
    private fun JeopardyState.moves(seat: Seat) = Jeopardy.legalMoves(this, seat)
    private fun JeopardyState.onward() = checkNotNull(Jeopardy.onward(this))

    /** Once everyone has had time to overrule. */
    private fun JeopardyState.seen() = Jeopardy.timeUp(this)

    /** Once someone is to act. */
    private fun JeopardyState.settled(): JeopardyState = Jeopardy.onward(this)?.settled() ?: this

    private fun JeopardyState.right() = answer.copy(text = clue.answers.first().uppercase().filter { it in 'A'..'Z' || it.isDigit() })
    private fun JeopardyState.says(seat: Seat, isRight: Boolean) = played(seat, if (isRight) right() else answer.copy(text = WRONG))
    private fun JeopardyState.buzzes(seat: Seat, isRight: Boolean) = played(seat, buzz).says(seat, isRight)

    private fun JeopardyState.shows(seat: Seat = ann) = Jeopardy.view(this, seat).piles.flatMap { it.pieces }.filterIsInstance<Panel>()

    /** At the last clue, where Ann has $1,000, Bob $400 and Cat nothing. */
    private val last = dealt().let { it.copy(round = 2, gone = Jeopardy.clues.toSet(), before = listOf(1_000, 400, 0), phase = Phase.WAGERING, asked = setOf(ann, bob)) }

    private fun JeopardyState.wagered(vararg wagers: Pair<Seat, Int>) = wagers.fold(this) { now, (seat, sum) -> now.played(seat, wager(now.before[seat.index]).copy(text = "$sum")) }

    @Test
    fun whatEachHasIsToldByTheirNameToo() {
        val told = Jeopardy.view(last, ann).facts.filter { it.seats.isNotEmpty() }

        assertEquals(listOf("$1,000" to setOf(ann), "$400" to setOf(bob), "$0" to setOf(cat)), told.map { it.words to it.seats })
    }

    @Test
    fun aRightAnswerWinsWhatTheClueIsWorthAndPicksTheNext() {
        val won = dealt().played(ann, pick(1)).settled().buzzes(bob, isRight = true)
        assertEquals(listOf(0, 400, 0), won.scores)

        val next = won.settled()
        assertEquals(Phase.PICKING to bob, next.phase to next.picker)
        assertFalse(pick(1) in next.moves(bob))
        assertEquals(emptyList<Move>(), next.moves(ann))
    }

    @Test
    fun aWrongAnswerLosesAsMuchAndLetsTheOthersBuzzIn() {
        val wrong = dealt().played(ann, pick(1)).settled().buzzes(bob, isRight = false)
        assertEquals(listOf(0, -400, 0), wrong.scores)
        assertEquals(listOf(listOf(buzz), emptyList(), listOf(buzz)), seats(3).map { wrong.moves(it) })

        val all = wrong.buzzes(ann, isRight = false).buzzes(cat, isRight = false)
        assertEquals("nobody is left", Phase.SHOWN, all.phase)
        assertEquals("the same player picks again", ann, all.seen().played(ann, nextClue).picker)
    }

    @Test
    fun anAnswerThatComesTooLateIsAWrongOne() {
        val late = Jeopardy.timeUp(dealt().played(ann, pick(0)).settled().played(cat, buzz))

        assertEquals(listOf(0, 0, -200), late.scores)
        assertEquals(Phase.BUZZING, late.phase)
    }

    @Test
    fun aClueThatNobodyBuzzesInForIsShownAndCostsNothing() {
        val shown = Jeopardy.timeUp(dealt().played(ann, pick(0)).settled())

        assertEquals(1, shown.shows().count { it.words == shown.clue.answers.first() })
        assertEquals(dealt().copy(gone = setOf(0), notice = shown.settled().notice), shown.settled())
    }

    @Test
    fun nobodyCanBuzzInBeforeEveryoneHasHadTimeToReadAndLongerCluesGetLonger() {
        val reading = dealt().played(ann, pick(0))
        val (short, long) = listOf(18, 108).map { length -> Jeopardy.pause(reading.copy(round = 2, last = Category("", listOf(Clue("x".repeat(length), listOf("")))))) }

        assertNotNull(Jeopardy.onward(reading))
        assertEquals(2.5.seconds to 7.5.seconds, short to long)
    }

    @Test
    fun eachTimeTheLightComesOnTheRaceAndItsClockStartOver() {
        fun Match<JeopardyState>.settled(): Match<JeopardyState> = onward?.settled() ?: this
        fun Match<JeopardyState>.plays(seat: Seat, move: Move) = checkNotNull(play(seat, move, version))

        val first = Match.start(Jeopardy, 3, Rules.DEFAULT, seed = 1).let { it.plays(it.state.picker, pick(0)) }.settled()
        val again = first.plays(bob, buzz).plays(bob, answer.copy(text = WRONG))

        for (lit in listOf(first, again)) {
            assertTrue(lit.isRace)
            assertEquals(lit.version, lit.timerSince)
            assertEquals(lit.version, lit.timedFrom(cat, buzz))
        }
        assertFalse(first.plays(bob, buzz).isRace)
    }

    @Test
    fun onlyWhoeverFindsADailyDoublePlaysItForWhatTheyWager() {
        val found = dealt().copy(before = listOf(2_400, 0, 0)).played(ann, pick(DOUBLE))
        assertEquals(listOf(emptyList<Move>(), emptyList()), listOf(bob, cat).map { found.moves(it) })
        assertFalse("the clue is yet to be seen", found.shows().any { it.words == found.clue.text })

        val wrong = found.wagered(ann to 2_000).says(ann, isRight = false)
        assertEquals(Phase.SHOWN, wrong.phase)
        assertEquals(listOf(400, 0, 0), wrong.scores)
    }

    @Test
    fun aDailyDoubleIsForFiveDollarsUpToAllOfItOrTheMostThatAClueOfItsRoundIsWorth() {
        val poor = dealt().copy(before = listOf(-600, 0, 0)).played(ann, pick(DOUBLE))
        assertEquals(listOf(wager(1_000), wagerAll(1_000)), poor.moves(ann))
        assertEquals("Wager $5 to $1,000", Jeopardy.view(poor, ann).ask)

        val refused = poor.played(ann, wager(1_000).copy(text = "4"))
        assertEquals(Phase.WAGERING, refused.phase)
        assertEquals("It has to be $5 to $1,000", Jeopardy.view(refused, ann).ask)

        val rich = dealt().copy(round = 1, before = listOf(2_400, 0, 0)).played(ann, pick(DOUBLE))
        assertTrue(wagerAll(2_400) in rich.moves(ann))
    }

    @Test
    fun theSecondRoundIsWorthTwiceAsMuchAndWhoeverHasTheLeastStartsIt() {
        fun over(vararg before: Int) = dealt().copy(before = before.toList(), gone = Jeopardy.clues.toSet() - 1).played(ann, pick(1)).settled().buzzes(ann, isRight = true).settled()
        val over = over(600, 200, 400)

        assertEquals(1 to bob, over.round to over.picker)
        assertEquals("has the least, and picks first in the second round", over.notice?.text)
        assertEquals("is tied for the least, and picks first in the second round", over(600, 200, 200).notice?.text)
        assertEquals(Jeopardy.clues.toList(), over.moves(bob).map { move -> Jeopardy.clues.first { pick(it) == move } })
        assertEquals(listOf(400, 800, 1_200, 1_600, 2_000), (0..4).map(over::valueOf))
    }

    @Test
    fun theLastClueIsForThoseWithMoneyAndWithoutAnyoneThereIsNone() {
        val board = dealt().copy(round = 1, gone = Jeopardy.clues.toSet() - 1).played(ann, pick(1))

        val played = Jeopardy.timeUp(board.copy(before = listOf(1_000, 400, 0)).settled()).settled()
        assertEquals(last.copy(notice = played.notice), played)
        assertEquals(emptyList<Move>(), played.moves(cat))

        val broke = Jeopardy.timeUp(board.copy(before = listOf(0, -400, 0)).settled()).settled()
        assertEquals(outcomeOf(listOf(setOf(ann, cat), setOf(bob))), Jeopardy.outcome(broke))
    }

    @Test
    fun theAnswersToTheLastClueOpenFromTheLeastMoneyUpEachForItsOwnWager() {
        val sealed = last.wagered(ann to 300, bob to 400).settled().says(ann, isRight = false).says(bob, isRight = true)
        assertEquals(listOf(1_000, 400, 0), sealed.scores)

        val read = sealed.onward()
        assertEquals("not before everyone has read it", sealed.scores, read.scores)
        assertEquals(listOf(read.sealed[bob]), read.shows().map { it.words }.filter(read.sealed::containsValue))
        assertEquals(listOf(1_000, 800, 0), read.onward().scores)
        assertEquals(listOf(700, 800, 0), sealed.settled().scores)

        val over = sealed.settled().seen().played(cat, finish)
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann), setOf(cat))), Jeopardy.outcome(over))
    }

    @Test
    fun whoeverHasNoAnswerToTheLastClueInTimeLosesTheirWager() {
        val late = Jeopardy.timeUp(last.wagered(ann to 300, bob to 0).settled().says(ann, isRight = true)).settled()

        assertEquals(listOf(1_300, 400, 0), late.scores)
        assertTrue(late.shows().any { it.words == "No answer" })
    }

    @Test
    fun whoeverDoesNotWagerOnTheLastClueInTimeWagersNothing() {
        assertEquals(Phase.READING to mapOf(ann to 300, bob to 0), Jeopardy.timeUp(last.wagered(ann to 300)).run { phase to wagers })
    }

    @Test
    fun theTimeToAnswerTheLastClueIsNotWhatWasLeftOfTheTimeToWager() {
        val alone = Match.start(Jeopardy, 2, Rules.DEFAULT.with(Jeopardy.roundsOption, 1), seed = 1)
        val matches = generateSequence(alone) { match ->
            match.onward ?: match.able.firstOrNull()?.let { seat ->
                val moves = match.snapshot(seat).moves
                val move = match.state.run { if (answer in moves) right() else moves.first() }

                match.play(seat, if (move is Move.Write && move != match.state.right()) move.copy(text = "5") else move, match.version)
            }
        }
        val (wagering, answering) = listOf(Phase.WAGERING, Phase.ANSWERING).map { phase -> matches.first { it.state.isLast && it.state.phase == phase } }

        assertEquals(wagering.timer, answering.timer)
        assertEquals(answering.version, answering.timerSince)
    }

    @Test
    fun aWrongAnswerIsMadeRightByAnyoneButWhoeverGaveItWhichUndoesWhatCameAfter() {
        val shown = dealt().played(ann, pick(1)).settled().buzzes(bob, isRight = false).buzzes(cat, isRight = true)
        assertEquals(listOf(listOf(overrule(bob)), emptyList(), listOf(overrule(bob))), seats(3).map { shown.moves(it) })
        assertEquals("only after a while", listOf(listOf(nextClue, overrule(bob)), listOf(nextClue)), listOf(ann, bob).map { shown.seen().moves(it) })

        val overruled = shown.played(ann, overrule(bob))
        assertEquals(listOf(0, 400, 0), overruled.scores)
        assertEquals(bob, overruled.settled().picker)
    }

    @Test
    fun ofSeveralWrongAnswersEachCanBeMadeRight() {
        val shown = dealt().played(ann, pick(1)).settled().buzzes(bob, isRight = false).buzzes(cat, isRight = false)
        val late = Jeopardy.timeUp(shown)

        assertEquals(listOf(overrule(bob, isOnly = false), overrule(cat, isOnly = false)), late.moves(ann))
        assertEquals(listOf(0, -400, 400), late.played(ann, overrule(cat, isOnly = false)).scores)
    }

    @Test
    fun ofTheLastClueOnlyTheOverruledWagerTurns() {
        val shown = last.wagered(ann to 300, bob to 400).settled().says(ann, isRight = false).says(bob, isRight = true).settled()

        assertEquals(listOf(1_300, 800, 0), shown.played(cat, overrule(ann)).scores)
    }

    @Test
    fun nothingTellsWhichClueIsADailyDoubleUntilItIsPicked() {
        val match = Match.start(Jeopardy, 3, Rules.DEFAULT, seed = 1)

        assertAlikeWithoutAPeek(match, match.state.copy(doubles = listOf(setOf(7), setOf(8, 13))), "Daily Doubles")
    }

    @Test
    fun theWagersAndAnswersOfTheLastClueAreOnNoScreenUntilTheyOpen() {
        val (some, others) = listOf(300 to true, 1_000 to false).map { (wager, isRight) ->
            val wagered = last.wagered(ann to wager)
            val reading = wagered.wagered(bob to 400)
            val answered = reading.settled().says(ann, isRight)

            listOf(wagered, reading, reading.settled(), answered, answered.says(bob, isRight = true), answered.says(bob, isRight = true).onward())
        }

        for ((one, other) in some zip others) {
            for (seat in seats(3)) assertEquals(Jeopardy.view(one, seat) to one.moves(seat), Jeopardy.view(other, seat) to other.moves(seat))
        }
    }

    @Test
    fun whoeverIsTimedSeesAClockClearOfTheKeys() {
        val answering = dealt().played(ann, pick(0)).settled().played(bob, buzz)
        fun JeopardyState.clocks() = shows(bob).count { it.make == PanelMake.CLOCK }

        assertEquals(listOf(1, 1, 1), listOf(answering, last, last.wagered(ann to 300, bob to 400).settled()).map { it.clocks() })
        assertEquals("a Daily Double's wager has no limit", 0, dealt().played(ann, pick(DOUBLE)).clocks())
    }

    @Test
    fun theBoardLosesThePriceOfAClueThatIsGone() {
        val prices = dealt().copy(gone = setOf(0, 7)).shows().filter { it.make == PanelMake.PRICE }

        assertEquals(Jeopardy.clues.count() - 2, prices.size)
    }

    @Test
    fun everyClueCanBePlayed() {
        assertEquals(130 to 40, Category.all.size to Category.lasts.size)
        assertEquals("what a device remembers them by", 170, (Category.all.map { it.title } + Category.lasts.map { it.clues.single().text }).distinct().size)

        for ((categories, deep, longest) in listOf(Triple(Category.all, Category.DEEP, 110), Triple(Category.lasts, 1, 160))) {
            for ((title, clues) in categories) {
                assertTrue(title, title.length in 1..28 && title == title.uppercase() && clues.size == deep)
                // One that is longer would be too small to read on the board
                if (deep > 1) assertTrue(title, title.split(' ').all { it.length < 10 })

                for ((text, answers) in clues) {
                    assertTrue(text, text.length in 1..longest && answers.isNotEmpty() && answers.all { it.isNotBlank() && it.length <= answer.most })
                    // As the keys there are can write it
                    assertTrue(text, isAnswer(answers.first().uppercase().filter { it == ' ' || answer.takes(it) }, answers))
                }
            }
        }
    }

    private companion object {
        const val DOUBLE = 4
        const val WRONG = "ZZZZZZ"
    }
}
