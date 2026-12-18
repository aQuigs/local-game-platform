package com.sqftware.gamenight.games.labyrinth

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LabyrinthTest : GameContract<LabyrinthState>(Labyrinth) {
    // Each game rolls balls for thousands of ticks
    override val seeds = 1L..2L
    override val statsBeyondRandomPlay = setOf("Finishes")

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun Board.after(ticks: Int) = (1..ticks).fold(this) { board, _ -> board.rolled(0.05) }

    private fun holeNumbered(vararg numbers: Int) = Layout.holes.indexOfFirst { it.numbers == numbers.toList() }

    private fun over(hole: Int, along: Double, by: Double = 1.0) = Board(Layout.holes[hole].at + Vector(by, 0.0), along = along)

    private fun rolling(vararg boards: Board, rounds: Int = 1) = LabyrinthState(rounds, boards.toList(), count = 0)

    private val home = Board(Vector(266.0, 130.0), along = Layout.line.length - 18, ahead = -Move.Tilt.MOST)

    @Test
    fun everyHoleHasANumberAndEveryNumberButTheFinishAHole() {
        assertTrue(Layout.holes.none { it.numbers.isEmpty() })
        assertEquals((1 until FINISH).toList(), Layout.holes.flatMap { it.numbers }.distinct().sorted())
    }

    @Test
    fun aBallStillRollingMayHavePassedEachNumberInTurn() {
        val alongs = (0 until Layout.line.length.toInt()).map { it.toDouble() } + Layout.line.length

        assertEquals((0..FINISH).toList(), alongs.map(Layout::passed).distinct())
    }

    @Test
    fun aBallLiesStillOnTheLevelAndRollsTheFasterTheSteeperTheTilt() {
        val rolled = listOf(0, -100, -1000).map { Board(aside = it).after(9).at.x }

        assertEquals(Layout.line.start.x, rolled[0], 0.0)
        assertTrue("a small tilt starts it", rolled[1] < Layout.line.start.x - 1)
        // So it would cross the board, 276 mm, in under a second
        assertEquals(58.0, Layout.line.start.x - rolled[2], 1.0)
    }

    @Test
    fun aBallThatHitsAWallBouncesBackWithAThirdOfItsSpeedAndIsHeard() {
        val hit = Board(Vector(187.5, 170.5), speed = Vector(0.0, -1000.0)).rolled(0.05)

        assertTrue("never into it, nor through", hit.at.y > 155.5 + WALL + 6.0)
        assertEquals(0.35, hit.speed.y / 1000, 0.01)
        assertEquals(1, hit.knocks)
    }

    @Test
    fun aBallOverAHoleIsDrawnInAndScoresItsNumber() {
        val hole = holeNumbered(19)

        listOf(1.0, -5.0, 5.0).forEach { assertEquals(19, over(hole, 704.0, by = it).after(10).score) }
        assertNull("one past its edge stays", over(hole, 704.0, by = 8.0).after(10).hole)
        assertEquals("fell in at 19", Labyrinth.view(rolling(over(hole, 704.0).rolled(0.05)), ann).piles.single().label)
    }

    @Test
    fun aHoleTheLinePassesTwiceScoresTheNumberForHowFarAlongTheBallHadGot() {
        val hole = holeNumbered(2, 22)

        assertEquals(listOf(2, 22), listOf(106.0, 783.0).map { over(hole, it).rolled(0.05).score })
    }

    @Test
    fun aBallThatReachesTheEndScores60() {
        val reached = home.after(5)

        assertTrue(reached.isHome)
        assertEquals(60, reached.score)
        assertEquals("made it to 60", Labyrinth.view(rolling(reached), ann).piles.single().label)
    }

    @Test
    fun eachRoundStartsWithACountOf3ThenGo() {
        val counted = generateSequence(Labyrinth.start(2, Rules.DEFAULT, seed = 0)) { Labyrinth.onward(it) }.toList()

        assertEquals(listOf("3", "2", "1", "Go!"), counted.map { Labyrinth.view(it, ann).notice?.text })
        assertEquals(listOf(emptyList(), listOf(Move.Tilt(Labyrinth.pile(ann)))), listOf(counted[2], counted[3]).map { state -> Labyrinth.choices(state, ann).map { it.move } })
    }

    @Test
    fun oneWhoseBallIsInOrHomeWaitsOnTheOthers() {
        val state = rolling(Board(hole = holeNumbered(19)), home.after(5), Board())

        assertEquals(listOf("Waiting on {2}", "Waiting on {2}", ""), (0..2).map { Labyrinth.view(state, Seat(it)).ask })
    }

    @Test
    fun aRoundEndsOnceEveryBallIsInOrHomeThenTheNextIsCountedInWithEveryBallSetAtTheStartAfresh() {
        val over = Labyrinth.timeUp(rolling(over(holeNumbered(19), 704.0), home.after(5), rounds = 3))
        val next = checkNotNull(Labyrinth.onward(over))

        assertEquals(listOf(listOf(19, 60)), over.scores)
        assertEquals("Round 1: {0} 19, {1} 60", Labyrinth.view(over, ann).notice?.text)
        assertNull(Labyrinth.outcome(over))
        assertEquals(LabyrinthState(3, listOf(Board(), Board()), round = 1, scores = over.scores), next)
        assertEquals(listOf(0, 1), listOf(over, next).map { state -> (Labyrinth.view(state, ann).piles[bob.index].pieces.single() as Maze).round })
    }

    @Test
    fun afterTwoMinutesABallStillRollingScoresTheLastNumberItPassed() {
        val late = rolling(Board(Vector(34.5, 157.8), along = 250.0), home.after(5)).copy(ticks = LONGEST - 1)

        assertEquals("at 5", Labyrinth.view(late, ann).piles.first().label)
        assertEquals(listOf(listOf(5, 60)), Labyrinth.timeUp(late).scores)
    }

    @Test
    fun theHighestTotalWins() {
        val played = rolling(Board(), Board(), rounds = 3).copy(round = 2, scores = listOf(listOf(60, 9), listOf(3, 30), listOf(12, 30)))

        assertEquals(wonBy(setOf(ann)), Labyrinth.outcome(played))
    }

    @Test
    fun aBallThatReachesTheEndIsAFinishAndItsRoundIsItsBest() {
        val game = object : Game<LabyrinthState> by Labyrinth {
            override fun start(players: Int, rules: Rules, seed: Long) = rolling(home, over(holeNumbered(19), 704.0))
        }
        val over = generateSequence(Match.start(game, players = 2, Rules.DEFAULT, seed = 0)) { it.timeUp() }.first { it.outcome != null }
        val results = checkNotNull(over.results())

        assertEquals(listOf(1, 0), results.line("Finishes"))
        assertEquals(listOf(60, 19), results.line("Best round"))
    }
}
