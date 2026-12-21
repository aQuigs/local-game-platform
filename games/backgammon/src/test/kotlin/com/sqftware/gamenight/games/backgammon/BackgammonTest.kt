package com.sqftware.gamenight.games.backgammon

import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgammonTest : GameContract<BackgammonState>(Backgammon) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private val toThree = Rules.DEFAULT.with(Backgammon.pointsOption, 3)
    private val withCube = toThree.with(Backgammon.cubeOption, true)

    /** A game takes far more moves at random than anyone would make. */
    override val seeds = 1L..2L

    /** Each seat's checkers, as how many are on which of its own points, and the rest of the fifteen off. */
    private fun position(anns: Map<Int, Int>, bobs: Map<Int, Int>) = Position(
        listOf(anns, bobs).map { placed -> List(BAR + 1) { point -> if (point == OFF) 15 - placed.values.sum() else placed[point] ?: 0 } },
    )

    /** Ann's turn, once they have rolled. */
    private fun turn(first: Int, second: Int, anns: Map<Int, Int>, bobs: Map<Int, Int> = mapOf(1 to 2), rules: Rules = Rules.DEFAULT): BackgammonState {
        val dice = listOf(first, second)

        return Backgammon.start(2, rules, seed = 1).copy(position = position(anns, bobs), turn = ann, dice = dice, stage = Stage.Moving(if (first == second) dice + dice else dice))
    }

    private val rolling = turn(1, 2, anns = mapOf(1 to 2), rules = withCube).copy(stage = Stage.Rolling)

    private fun BackgammonState.make(seat: Seat, move: Move) = Backgammon.making(this, seat, move)

    private fun BackgammonState.move(from: Int, to: Int): BackgammonState =
        make(ann, Backgammon.legalMoves(this, ann).single { it is Move.Play && it.from == Backgammon.pile(ann, from) && it.to == Backgammon.pile(ann, to) })

    /** Ann's moves, each as the points it is from and to. */
    private fun BackgammonState.moves(): Set<Pair<Int, Int>> {
        val points = (OFF..BAR).associateBy { Backgammon.pile(ann, it) }

        return Backgammon.legalMoves(this, ann).filterIsInstance<Move.Play>().mapTo(mutableSetOf()) { points.getValue(it.from) to points.getValue(it.to) }
    }

    @Test
    fun eachSeatThrowsADieAndTheHigherGoesFirstWithBoth() {
        val start = Backgammon.start(2, Rules.DEFAULT, seed = 1)
        assertEquals(listOf(Move.Roll(Backgammon.die(ann))), Backgammon.legalMoves(start, ann))

        val thrown = start.make(bob, Move.Roll(Backgammon.die(bob)))
        assertEquals(emptyList<Move>(), Backgammon.legalMoves(thrown, bob))
        assertEquals(Notice("rolls a ${thrown.dice[1]}", bob), thrown.said)

        val both = thrown.copy(dice = listOf(3, 5), stage = Stage.Opening(setOf(ann, bob)))
        val opened = checkNotNull(Backgammon.onward(both))
        assertEquals(bob, opened.turn)
        assertEquals(listOf(3, 5), opened.left)
        assertEquals(Notice("goes first", bob), opened.said)
    }

    @Test
    fun aTieIsThrownAgain() {
        val tied = Backgammon.start(2, Rules.DEFAULT, seed = 1).copy(dice = listOf(4, 4), stage = Stage.Opening(setOf(ann, bob)))

        assertEquals(Stage.Opening(), Backgammon.onward(tied)?.stage)
    }

    @Test
    fun bothSeatsSeeTheirOwnHomeAtTheRightOfTheNearSide() {
        val start = Backgammon.start(2, Rules.DEFAULT, seed = 1)

        for ((seat, color) in listOf(ann, bob) zip PieceColor.entries) {
            val cells = Backgammon.view(start, seat).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { (it.column to it.row) to pile } }.toMap()

            assertEquals(28, cells.size)
            assertEquals(List(5) { Checker(color) }, cells.getValue(7 to 1).pieces)
            assertEquals(List(2) { Checker(color) }, cells.getValue(12 to 0).pieces)
            assertEquals(Backgammon.pile(seat, OFF), cells.getValue(13 to 1).id)
        }
    }

    @Test
    fun aCheckerGoesByEitherDieOrByBothWhereItCanStopBetween() {
        assertEquals(setOf(20 to 17, 20 to 15, 20 to 12), turn(3, 5, anns = mapOf(20 to 1)).moves())
        // Bob holds Ann's 17, and then her 15 as well
        assertEquals(setOf(20 to 15, 20 to 12), turn(3, 5, anns = mapOf(20 to 1), bobs = mapOf(8 to 2)).moves())
        assertEquals(emptySet<Pair<Int, Int>>(), turn(3, 5, anns = mapOf(20 to 1), bobs = mapOf(8 to 2, 10 to 2)).moves())
    }

    @Test
    fun doublesAreFourMoves() {
        val rolled = turn(2, 2, anns = mapOf(20 to 1))
        assertEquals(setOf(20 to 18, 20 to 16, 20 to 14, 20 to 12), rolled.moves())

        val moved = rolled.move(20, 14)
        assertEquals(listOf(2), moved.left)
        assertEquals(setOf(0), Backgammon.view(moved, ann).piles.single { it.id == Backgammon.dice }.faded)
    }

    @Test
    fun aCheckerAloneIsHitAndGoesToTheBar() {
        val rolled = turn(3, 5, anns = mapOf(20 to 1, 10 to 1), bobs = mapOf(across(17) to 1))
        val hit = rolled.move(20, 17)

        assertEquals(position(anns = mapOf(17 to 1, 10 to 1), bobs = mapOf(BAR to 1)), hit.position)
        assertEquals(Notice("moves 20 to 17, and hits!", ann), hit.said)
    }

    @Test
    fun aCheckerThatCouldHitOrNotOnItsWayGoesOneDieAtATime() {
        // By the 3 it would hit Bob on Ann's 17, and by the 5 pass him by
        assertEquals(setOf(20 to 17, 20 to 15), turn(3, 5, anns = mapOf(20 to 1), bobs = mapOf(across(17) to 1)).moves())
    }

    @Test
    fun oneOnTheBarComesInBeforeAnyOtherMoves() {
        val rolled = turn(3, 5, anns = mapOf(BAR to 1, 10 to 1), bobs = mapOf(5 to 2))
        assertEquals(setOf(BAR to 22, BAR to 17), rolled.moves())

        assertEquals(setOf(22 to 17, 10 to 5), rolled.move(BAR, 22).moves())
    }

    @Test
    fun aTurnWithNoMoveInItPassesOnceItsDiceAreSeen() {
        val shut = (1..HOME).associateWith { 2 }
        val rolled = Backgammon.play(rolling.copy(position = position(mapOf(BAR to 1), shut), cube = null), ann, Move.Roll(Backgammon.dice))
        assertTrue(rolled.said.text, rolled.said.text.endsWith(", and can't move"))

        val passed = checkNotNull(Backgammon.onward(rolled))
        assertEquals(listOf(Move.Roll(Backgammon.dice)), Backgammon.legalMoves(passed, bob))
    }

    @Test
    fun bothDiceAreUsedIfTheyCanBe() {
        // Only the checker on 8 can use the 6, so it cannot be the one that uses the 1
        val rolled = turn(1, 6, anns = mapOf(20 to 1, 8 to 1), bobs = mapOf(across(14) to 2, across(13) to 2, across(1) to 2))

        assertEquals(setOf(20 to 19, 8 to 2), rolled.moves())
    }

    @Test
    fun ofTwoDiceOfWhichOnlyOneCanBeUsedItIsTheHigher() {
        // After either, Bob is in the way of the other
        val rolled = turn(2, 5, anns = mapOf(20 to 1), bobs = mapOf(across(13) to 2))

        assertEquals(setOf(20 to 15), rolled.moves())
    }

    @Test
    fun checkersAreBorneOffOnlyOnceAllAreHome() {
        assertEquals(setOf(6 to 5, 6 to 1, 7 to 6, 7 to 2, 7 to 1), turn(1, 5, anns = mapOf(6 to 1, 7 to 1)).moves())
        assertEquals(setOf(6 to 1, 6 to OFF, 5 to OFF), turn(5, 6, anns = mapOf(6 to 2, 5 to 2)).moves())
    }

    @Test
    fun aDieThatShowsMoreBearsOffOnlyTheFarthest() {
        assertEquals(setOf(4 to OFF), turn(6, 5, anns = mapOf(4 to 2, 2 to 2)).moves())
        assertEquals(setOf(4 to 1), turn(3, 3, anns = mapOf(4 to 4, 2 to 2)).moves())
    }

    @Test
    fun movesAreTakenBackUntilTheirPlayerIsDone() {
        val rolled = turn(3, 5, anns = mapOf(20 to 2))
        val once = rolled.move(20, 17)
        val twice = once.move(20, 15)

        assertEquals(listOf(Backgammon.takeBack, Backgammon.done), Backgammon.legalMoves(twice, ann))
        assertEquals(once, twice.make(ann, Backgammon.takeBack))
        assertEquals(rolled, once.make(ann, Backgammon.takeBack))
        assertEquals(rolled, rolled.move(20, 12).make(ann, Backgammon.takeBack))
        assertEquals(bob, twice.make(ann, Backgammon.done).turn)
    }

    @Test
    fun whereCheckersWentIsToldAndMarkedUntilTheNextRoll() {
        fun BackgammonState.marked() = Backgammon.view(this, bob).piles.filter { it.glow.isNotEmpty() }.map { it.id }.toSet()
        val moved = turn(3, 5, anns = mapOf(BAR to 1, 4 to 1)).move(BAR, 22).move(22, 17).make(ann, Backgammon.done)

        assertEquals(Notice("moves bar to 17", ann), moved.said)
        assertEquals(setOf(Backgammon.pile(ann, 17)), moved.marked())
        assertEquals(emptySet<PileId>(), moved.make(bob, Move.Roll(Backgammon.dice)).marked())
        assertEquals("moves 5 off, 6 to 3", turn(3, 5, anns = mapOf(6 to 2, 5 to 2)).move(5, OFF).move(6, 3).said.text)
    }

    @Test
    fun theFirstToBearOffAllOfItsCheckersWins() {
        val won = turn(3, 5, anns = mapOf(1 to 1)).move(1, OFF)

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Backgammon.outcome(won))
        assertEquals(Notice("wins", ann), won.said)
    }

    @Test
    fun aGammonIsWorthTwoAndABackgammonThree() {
        fun points(bobs: Map<Int, Int>) = turn(3, 5, anns = mapOf(1 to 1), bobs = bobs, rules = toThree).move(1, OFF).scores.getValue(setOf(ann))

        assertEquals(1, points(mapOf(24 to 14)))
        assertEquals(2, points(mapOf(18 to 15)))
        assertEquals(3, points(mapOf(6 to 14, 19 to 1)))
        assertEquals(3, points(mapOf(6 to 14, BAR to 1)))
    }

    @Test
    fun theLastGameOfSeveralIsSaidToWinThemAll() {
        val won = turn(3, 5, anns = mapOf(1 to 1), bobs = mapOf(BAR to 15), rules = toThree).move(1, OFF)

        assertEquals(Notice("wins the game", ann), Backgammon.view(won, bob).notice)
    }

    @Test
    fun aGameOfSeveralIsFollowedByAnotherThatEitherSetsUp() {
        val won = turn(3, 5, anns = mapOf(1 to 1), rules = toThree).move(1, OFF)
        assertNull(Backgammon.outcome(won))
        assertEquals(Notice("wins, for 1 point", ann), won.said)

        val next = won.make(bob, Backgammon.nextGame)
        assertEquals(Position.START, next.position)
        assertEquals(listOf(Fact("Score", "1", setOf(ann)), Fact("Score", "0", setOf(bob))), Backgammon.view(next, ann).facts.filter { it.label == "Score" })
    }

    @Test
    fun aDoubleIsOfferedBeforeRollingAndWhoeverAcceptsOffersTheNext() {
        val offered = rolling.make(ann, Backgammon.double)
        assertEquals(emptyList<Move>(), Backgammon.legalMoves(offered, ann))

        val accepted = offered.make(bob, Backgammon.accept)
        assertEquals(Cube(2, bob), accepted.cube)
        assertEquals(listOf(Move.Roll(Backgammon.dice)), Backgammon.legalMoves(accepted, ann))
        assertEquals(listOf(Backgammon.double, Move.Roll(Backgammon.dice)), Backgammon.legalMoves(accepted.copy(turn = bob), bob))
    }

    @Test
    fun aDoubleRefusedLosesTheGameForWhatItWasWorth() {
        val twice = rolling.copy(cube = Cube(2, ann)).make(ann, Backgammon.double)

        assertEquals(mapOf(setOf(ann) to 2, setOf(bob) to 0), twice.make(bob, Backgammon.giveUp).scores)
    }

    @Test
    fun theSeatWaitingSetsAsideTheRollThatStartsItsTurnUnlessItCouldDoubleThenInstead() {
        val roll = listOf(Move.Roll(Backgammon.dice))
        val moving = turn(3, 1, anns = mapOf(6 to 2))

        assertEquals(listOf(emptyList(), roll), listOf(ann, bob).map { seat -> Backgammon.premoves(moving, seat).map { it.first } })
        assertTrue(roll.single() in Backgammon.legalMoves(moving.copy(turn = bob, stage = Stage.Rolling), bob))
        assertEquals(emptyList<Move>(), Backgammon.premoves(moving.copy(cube = Cube()), bob))
        assertEquals(roll, Backgammon.premoves(moving.copy(cube = Cube(2, ann)), bob).map { it.first })
        assertEquals(emptyList<Move>(), Backgammon.premoves(rolling.make(ann, Backgammon.double), bob))
    }

    @Test
    fun theCubeIsLeftOutOfOneGameOnceASeatIsAPointShort() {
        val won = turn(3, 5, anns = mapOf(1 to 1), bobs = mapOf(18 to 15), rules = withCube).move(1, OFF)
        val short = won.make(ann, Backgammon.nextGame)
        assertNull(short.cube)

        val after = short.copy(stage = Stage.Over, scores = mapOf(setOf(ann) to 2, setOf(bob) to 1)).make(ann, Backgammon.nextGame)
        assertEquals(Cube(), after.cube)
        assertNull(Backgammon.start(2, Rules.DEFAULT.with(Backgammon.cubeOption, true), seed = 1).cube)
    }

    @Test
    fun aHitThatIsTakenBackDoesNotCountAndAGammonDoes() {
        fun moving(from: Int, to: Int) = ann to Move.Play(Backgammon.pile(ann, from), listOf(0), Backgammon.pile(ann, to))

        val last = turn(1, 2, anns = mapOf(3 to 1), bobs = mapOf(23 to 1, 1 to 14))
        val results = Backgammon.results(last, players = 2, moving(3, 2), ann to Backgammon.takeBack, moving(3, 2), moving(2, OFF))

        assertEquals(listOf(1, 0), results.line("Checkers hit"))
        assertEquals(listOf(1, 0), results.line("Gammons won"))
    }

    @Test
    fun whoeverResignsLosesTheGameForWhatItIsPlayedFor() {
        val late = rolling.copy(position = position(mapOf(OFF to 1, 1 to 2), mapOf(1 to 2)), cube = Cube(stakes = 2))
        val resigned = Backgammon.matchFrom(late, players = 2).resigning(listOf(ann))

        assertEquals(mapOf(setOf(ann) to 0, setOf(bob) to 2), resigned.state.scores)
        assertEquals(Notice("wins as {0} resigns, for 2 points", bob), resigned.snapshot(ann).view.notice)
        assertEquals(listOf(Backgammon.nextGame), resigned.snapshot(ann).moves)
    }

    @Test
    fun theOtherSeatMayPlayOnForAGammonThatCountsForMore() {
        val early = rolling.copy(position = Position.START)
        val asked = Backgammon.matchFrom(early, players = 2).resigning(listOf(ann))
        assertEquals(listOf(emptyList(), listOf(Backgammon.playOn, Backgammon.accept)), seats(2).map { asked.snapshot(it).moves })
        assertEquals(1, checkNotNull(asked.play(bob, Backgammon.accept, asked.version)).state.scores.getValue(setOf(bob)))

        val goesOn = checkNotNull(asked.play(bob, Backgammon.playOn, asked.version))
        assertEquals("nobody asks twice in a turn", emptyList<Seat>(), goesOn.mayResign)
        assertTrue(Move.Roll(Backgammon.dice) in goesOn.snapshot(ann).moves)

        val last = early.copy(scores = mapOf(setOf(ann) to 0, setOf(bob) to 2))
        assertEquals("with a point to go", wonBy(setOf(bob)), Backgammon.matchFrom(last, players = 2).resigning(listOf(ann)).outcome)
    }
}
