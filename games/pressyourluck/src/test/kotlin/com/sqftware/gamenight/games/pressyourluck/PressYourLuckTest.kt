package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PressYourLuckTest : GameContract<LuckState>(PressYourLuck) {
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    private val start = PressYourLuck.start(3, Rules.DEFAULT, seed = 1).run {
        copy(questions = questions.map { Question("What do bees make?", listOf("HONEY"), listOf(listOf("SILK"), listOf("WAX PAPER", "PAPER"))) })
    }

    private fun LuckState.played(seat: Seat, move: Move) = PressYourLuck.play(this, seat, move)

    private fun LuckState.onward() = checkNotNull(PressYourLuck.onward(this))

    private fun LuckState.typed(text: String) = played(ann, PressYourLuck.buzz).played(ann, PressYourLuck.answer.copy(text = text))

    private fun LuckState.picked(seat: Seat, answer: String) = played(seat, PressYourLuck.pick(answers.indexOf(answer)))

    private fun LuckState.spins() = contestants.map { it.spins }

    /** Ann is up, with $1,200 and two spins, before Bea and Cy. */
    private fun up(ann: Contestant = Contestant(money = 1_200, earned = 2), bea: Contestant = Contestant(money = 500), cy: Contestant = Contestant(money = 900)) =
        start.copy(phase = Phase.READY, turn = this.ann, line = start.seats, contestants = listOf(ann, bea, cy))

    /** Once the board that Ann runs has been stopped on the first that is [wanted]. */
    private fun LuckState.stoppedOn(wanted: (Slide) -> Boolean): LuckState {
        val running = played(ann, PressYourLuck.spin)

        return generateSequence(0) { it + 60 }.map { running.played(ann, PressYourLuck.stop.copy(after = it)) }.first { wanted(checkNotNull(it.slide)) }
    }

    @Test
    fun whatEachHasIsToldByTheirNameTooAndInACrowdTheirSpins() {
        fun told(players: Int) = PressYourLuck.start(players, Rules.DEFAULT, seed = 1).run {
            PressYourLuck.view(copy(contestants = contestants.map { Contestant(money = 1_200, earned = 2) }), ann).facts.filter { ann in it.seats }.map { it.words }
        }

        assertEquals(listOf("$1,200"), told(3))
        assertEquals(listOf("$1,200", "Spins 2"), told(21))
    }

    @Test
    fun buzzingInWithTheRightAnswerEarnsThreeSpinsAndPickingItOne() {
        val told = start.typed("HONEY").picked(bea, "HONEY").picked(cy, "SILK")

        assertEquals(Phase.TOLD, told.phase)
        assertEquals(listOf(3, 1, 0), told.spins())
    }

    @Test
    fun aWrongAnswerIsOneOfThoseToPickFrom() {
        val asked = start.typed("NECTAR")

        assertEquals(3, asked.answers.size)
        assertTrue("NECTAR" in asked.answers && "HONEY" in asked.answers)
        assertEquals(listOf(0, 1, 0), asked.picked(bea, "HONEY").picked(cy, "NECTAR").spins())
    }

    @Test
    fun everyonePicksWhenNobodyBuzzesIn() {
        val asked = PressYourLuck.timeUp(start)

        assertEquals(start.seats.toSet(), asked.awaited)
        assertEquals(listOf(1, 1, 0), asked.picked(ann, "HONEY").picked(bea, "HONEY").picked(cy, "SILK").spins())
    }

    @Test
    fun theOthersMayAcceptAnAnswerThatTheAppDoesNotKnow() {
        val told = start.typed("RUNNY GOLD").picked(bea, "RUNNY GOLD").picked(cy, "HONEY")
        val accepted = told.played(cy, PressYourLuck.accept(ann))

        assertEquals(listOf(0, 0, 1), told.spins())
        assertEquals(listOf(3, 1, 1), accepted.spins())
        assertTrue(PressYourLuck.legalMoves(told, ann).isEmpty())
        assertTrue(PressYourLuck.legalMoves(accepted, bea).isEmpty())
    }

    @Test
    fun nobodyIsAskedAboutAnAnswerThatTheAppKnows() {
        for (typed in listOf("HONEY", "SILK", "PAPER")) assertTrue(PressYourLuck.legalMoves(start.typed(typed).picked(bea, "HONEY").picked(cy, "HONEY"), bea).isEmpty())
    }

    @Test
    fun whoeverBuzzesInButSaysNothingEarnsNothingAndTheOthersPick() {
        val asked = PressYourLuck.timeUp(start.played(ann, PressYourLuck.buzz))

        assertEquals(setOf(bea, cy), asked.awaited)
        assertEquals(listOf(0, 1, 0), asked.picked(bea, "HONEY").picked(cy, "SILK").spins())
    }

    private fun lineOf(round: Int, ann: Contestant, bea: Contestant, cy: Contestant) =
        start.copy(round = round, at = start.perRound - 1, phase = Phase.TOLD, answers = listOf("HONEY"), contestants = listOf(ann, bea, cy)).onward().line

    @Test
    fun whoeverHasTheFewestSpinsGoesFirstInTheFirstRound() {
        assertEquals(listOf(bea, cy, ann), lineOf(round = 0, Contestant(earned = 3), Contestant(earned = 1), Contestant(earned = 2)))
        assertEquals(listOf(bea, ann, cy), lineOf(round = 0, Contestant(earned = 3), Contestant(earned = 1), Contestant(earned = 3)))
    }

    @Test
    fun whoeverHasTheLeastMoneyGoesFirstInTheSecondAndOfThoseWhoeverHasTheFewestSpins() {
        assertEquals(listOf(cy, ann, bea), lineOf(round = 1, Contestant(300, earned = 1), Contestant(900, earned = 1), Contestant(100, earned = 5)))
        assertEquals(listOf(bea, cy, ann), lineOf(round = 1, Contestant(earned = 4), Contestant(earned = 1), Contestant(earned = 3)))
    }

    @Test
    fun whoeverHasSpinsSetsTheFirstAsideForTheirTurnAtTheBoard() {
        val waiting = up(bea = Contestant(earned = 1), cy = Contestant())

        assertEquals(listOf(emptyList(), listOf(Premove(PressYourLuck.spin)), emptyList()), start.seats.map { PressYourLuck.premoves(waiting, it) })
        assertTrue("before the board", start.seats.all { PressYourLuck.premoves(start.copy(contestants = waiting.contestants), it).isEmpty() })
    }

    @Test
    fun whoeverHasNoSpinsIsPassedOver() {
        val last = start.copy(at = start.perRound - 1, phase = Phase.TOLD, answers = listOf("HONEY"), contestants = listOf(Contestant(earned = 2), Contestant(), Contestant(earned = 3)))

        assertEquals(ann, last.onward().turn)
    }

    @Test
    fun whatThePlayersOwnScreenShowedAsTheyStoppedItIsTheirs() {
        val running = up().played(ann, PressYourLuck.spin)

        for (after in 0..SlideBoard.LONGEST step 730) {
            val landed = running.played(ann, PressYourLuck.stop.copy(after = after))
            val square = running.board.litAt(after)

            assertEquals(square, landed.landed)
            assertEquals(Slide.of(running.board.slides[square][running.board.slideAt(square, after)]), landed.slide)
        }
    }

    @Test
    fun aTimeThatNoScreenCouldHaveShownCountsAsTheLongest() {
        val running = up().played(ann, PressYourLuck.spin)

        assertEquals(PressYourLuck.timeUp(running), running.played(ann, PressYourLuck.stop.copy(after = Int.MAX_VALUE)))
        assertEquals(running.played(ann, PressYourLuck.stop), running.played(ann, PressYourLuck.stop.copy(after = -5)))
    }

    @Test
    fun theLightGoesAnotherWayEachTimeEvenWhereTheGameWasCutShortAsItRan() {
        val first = up().played(ann, PressYourLuck.spin)
        val resumed = PressYourLuck.resumed(first)
        val again = resumed.played(ann, PressYourLuck.stop).copy(phase = Phase.READY).played(ann, PressYourLuck.spin)

        assertEquals(3, listOf(first, resumed, again).map { state -> List(40) { state.board.litAt(it * SlideBoard.JUMP) } }.toSet().size)
        assertEquals(first.contestants to 1, resumed.run { contestants to spun })
        assertEquals(up(), PressYourLuck.resumed(up()))
    }

    @Test
    fun theLightRunsByATimerThatEveryScreenIsShown() {
        val running = up().played(ann, PressYourLuck.spin)

        assertEquals(SlideBoard.LONGEST.milliseconds, PressYourLuck.timer(running))
        assertTrue(PressYourLuck.showsTimer(running))
    }

    @Test
    fun cashAndPrizesAreKeptAndASpinIsAdded() {
        val cash = up().stoppedOn { it.isCash && it.hasSpin }
        val prize = up().stoppedOn { it in Slide.prizes.first() }

        assertEquals(Contestant(1_200 + checkNotNull(cash.slide).worth, earned = 2), cash[ann])
        assertEquals(Contestant(1_200 + checkNotNull(prize.slide).worth, earned = 1), prize[ann])
    }

    @Test
    fun anotherPrizeComesUpInPlaceOfOneThatIsWon() {
        val won = up().stoppedOn { it in Slide.prizes.first() }
        val prizes = Slide.prizes.first().map { it.picture }

        fun LuckState.prizes() = board.slides.flatten().filter { it in prizes }
        assertFalse(checkNotNull(won.slide).picture in won.onward().prizes())
        assertEquals(won.prizes().size, won.onward().prizes().size)
    }

    @Test
    fun aWhammyTakesEverythingAndSpinsThatWerePassedBecomeTheirOwn() {
        val hit = up(ann = Contestant(money = 1_200, earned = 1, passed = 3)).stoppedOn { it.isWhammy }

        assertEquals(1_200, hit.taken)
        assertEquals(Contestant(earned = 3, whammies = 1), hit[ann])
        assertEquals(ann, hit.onward().turn)
        assertTrue(PressYourLuck.pass(3, cy) in PressYourLuck.legalMoves(hit.onward(), ann))
    }

    @Test
    fun aFourthWhammyPutsAPlayerOutWithTheSpinsTheyHadLeft() {
        val third = up(ann = Contestant(money = 1_200, earned = 3, whammies = 2)).stoppedOn { it.isWhammy }
        val fourth = up(ann = Contestant(money = 1_200, earned = 3, whammies = 3)).stoppedOn { it.isWhammy }

        assertFalse(third[ann].isOut)
        assertEquals(2, third[ann].spins)
        assertTrue(fourth[ann].isOut)
        assertEquals(0, fourth[ann].spins)
        assertEquals(listOf(bea, cy), fourth.stillIn)
    }

    @Test
    fun spinsArePassedToWhoeverHasTheMostOfTheOthers() {
        val behind = up()
        val ahead = up(ann = Contestant(money = 5_000, earned = 2))

        assertEquals(listOf(PressYourLuck.pass(2, cy), PressYourLuck.spin), PressYourLuck.legalMoves(behind, ann))
        assertEquals(listOf(PressYourLuck.pass(2, cy), PressYourLuck.spin), PressYourLuck.legalMoves(ahead, ann))
    }

    @Test
    fun whoeverPassesSpinsPicksWhichOfThoseWhoAreTiedGetsThem() {
        val tied = up(cy = Contestant(money = 500))
        val passing = tied.played(ann, PressYourLuck.passing(2))

        assertEquals(listOf(PressYourLuck.passing(2), PressYourLuck.spin), PressYourLuck.legalMoves(tied, ann))
        assertEquals(listOf(PressYourLuck.give(bea), PressYourLuck.give(cy)), PressYourLuck.legalMoves(passing, ann))
        assertEquals(listOf(0, 0, 2), passing.played(ann, PressYourLuck.give(cy)).spins())
    }

    @Test
    fun spinsPassedHaveToBeTakenAndAreTakenFirst() {
        val passed = up(cy = Contestant(money = 900, earned = 2)).played(ann, PressYourLuck.pass(2, cy))

        assertEquals(cy to Contestant(money = 900, earned = 2, passed = 2), passed.turn to passed[cy])
        assertEquals(listOf(PressYourLuck.spin), PressYourLuck.legalMoves(passed, cy))
        assertEquals(Contestant(money = 900, earned = 2, passed = 1), passed.played(cy, PressYourLuck.spin)[cy])
    }

    @Test
    fun aSpinWonOnOneThatWasPassedIsTheirOwn() {
        val won = up(ann = Contestant(money = 1_200, passed = 2)).stoppedOn { it.isCash && it.hasSpin }

        assertEquals(1 to 1, won[ann].run { earned to passed })
    }

    @Test
    fun spinsPassedToSomeoneWhoHadTheirTurnAreTakenBeforeTheNextInLinePlays() {
        val passed = up(ann = Contestant(money = 1_200), bea = Contestant(money = 500, earned = 3), cy = Contestant(money = 900, earned = 1)).copy(turn = bea).played(bea, PressYourLuck.pass(3, ann))

        assertEquals(ann, passed.turn)
        assertEquals(cy, up(ann = Contestant(money = 1_200, passed = 1), cy = Contestant(money = 900, earned = 1)).stoppedOn { it.isCash && !it.hasSpin }.onward().turn)
    }

    @Test
    fun spinsPassedToSomeoneYetToPlayWaitForTheirTurn() {
        assertEquals(bea, up(bea = Contestant(money = 500, earned = 1)).played(ann, PressYourLuck.pass(2, cy)).turn)
    }

    @Test
    fun whoeverIsTheLastInTheGameMayStop() {
        val out = Contestant(whammies = 4)
        val alone = up(bea = out, cy = out)

        assertEquals(listOf(PressYourLuck.stay, PressYourLuck.spin), PressYourLuck.legalMoves(alone, ann))
        assertEquals(1_200 to 0, alone.played(ann, PressYourLuck.stay)[ann].run { money to spins })
    }

    @Test
    fun bigBucksAndTheArrowsThatPointOneWayMoveTheLightByThemselves() {
        for ((name, square) in mapOf("Big Bucks" to 4, "Go Back Two Spaces" to 4, "Advance Two Spaces" to 13)) {
            val hit = up().stoppedOn { it.name == name }
            val moved = hit.onward()

            assertTrue(PressYourLuck.legalMoves(hit, ann).isEmpty())
            assertEquals(square - 1, moved.landed)
            assertEquals(hit[ann].money + checkNotNull(moved.slide).worth, moved[ann].money)
        }
    }

    /** The second round, which comes once nobody has any spins left. */
    private fun second() = up(ann = Contestant(money = 1_200, earned = 1)).stoppedOn { it.isCash && !it.hasSpin }.onward().copy(phase = Phase.READY, turn = ann, contestants = up().contestants)

    @Test
    fun theirPlayerPicksWhereTheOthersGo() {
        for (hit in listOf(up().stoppedOn { it.name == "Move One Space" }, second().stoppedOn { it.name == "Move One Space" }, second().stoppedOn { it.name == "Pick a Corner" })) {

            assertNull(PressYourLuck.onward(hit))
            assertEquals(hit.ways.map(PressYourLuck::goTo), PressYourLuck.legalMoves(hit, ann))
            assertEquals(hit.ways.last(), hit.played(ann, PressYourLuck.goTo(hit.ways.last())).landed)
        }
    }

    @Test
    fun theMostMoneyWinsAndATieIsShared() {
        val done = up().copy(round = 1, phase = Phase.DONE, contestants = listOf(Contestant(1_200), Contestant(500), Contestant(1_200)))

        assertEquals(listOf(listOf(ann, cy), listOf(bea)), checkNotNull(PressYourLuck.outcome(done)).places.map { it.toList() })
    }

    @Test
    fun theBoardsAreTheShowsOwn() {
        val moves = mapOf("Move One Space" to setOf(-1, 1), "Go Back Two Spaces" to setOf(-2), "Advance Two Spaces" to setOf(2))

        for (board in Slide.boards) {
            assertEquals(listOf(3), board.map { it.size }.distinct())
            assertEquals(9, board.flatten().count { it?.isWhammy == true })
            board.forEachIndexed { square, slides ->
                for (slide in slides.filterNotNull()) moves[slide.name]?.let { steps -> assertEquals(steps.map { (square + it).mod(SlideBoard.SQUARES) }.toSet(), slide.goesTo.toSet()) }
            }
        }
        assertEquals(listOf(1_500, 5_000), Slide.boards.map { board -> board[3].maxOf { checkNotNull(it).worth } })
        assertEquals(listOf(15, 15), Slide.prizes.map { it.size })
    }

    @Test
    fun everyQuestionHasARightAnswerAndTwoWrongOnes() {
        assertTrue(Question.all.size >= 150)
        assertEquals(Question.all.size, Question.all.distinctBy { it.asked }.size)
        for (question in Question.all) assertEquals(question.asked, 2, question.wrong.size)
    }

    @Test
    fun everyAnswerIsTakenForItselfHoweverItIsPut() {
        for (question in Question.all) for (ways in listOf(question.right) + question.wrong) for (way in ways) assertEquals(question.asked, ways.first(), question.known(way))
    }

    @Test
    fun aSlipIsForgivenButNoOtherAnswerIsOne() {
        val stars = Question.all.first { "ASTRONOMER" in it.right }

        assertEquals(listOf("ASTRONOMER", "ASTRONOMER", "ASTROLOGER", null), listOf("ASTRONOMER", "ASTRONMER", "ASTROLOGER", "BAKER").map(stars::known))
    }
}
