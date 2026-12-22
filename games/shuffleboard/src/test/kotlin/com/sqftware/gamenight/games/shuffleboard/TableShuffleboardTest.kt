package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TableShuffleboardTest : GameContract<ShuffleState>(TableShuffleboard) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val game = TableShuffleboard
    private val bed = Lane.Bed.TABLE
    private val end = bed.long
    private val middle = Move.Shoot.ALONG / 2

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** Ann's side first, with nothing slid yet. */
    private fun fresh(players: Int = 2) = game.start(players, Rules.DEFAULT, seed = 1).copy(first = 0).let { game.teamed(it, List(players) { seat -> seat % 2 }) }

    private fun push(fast: Int, toward: Int = 0, from: Int = middle, behind: Int = Move.Shoot.ALONG - 1) = Move.Shoot(game.board, toward, fast, from, behind)

    /** Once all that a push set sliding has stopped. */
    private fun ShuffleState.pushed(move: Move.Shoot, by: Seat = shooter()) = generateSequence(game.play(this, by, move)) { it.takeIf { it.step == Step.SLIDE }?.let(game::onward) }.last()

    /** As if so many weights had been slid and lay there. */
    private fun ShuffleState.lying(vararg weights: Slider) = copy(disks = weights.toList() + disks.drop(weights.size), slid = weights.size, step = Step.SLIDE, before = disks)

    private fun at(side: Int, along: Double, across: Double = 0.0) = Slider(side, Vector(across, along))

    @Test
    fun aWeightSlowsEvenlyAndAMediumPushStopsInTheScoringZones() {
        val stopped = fresh().pushed(push(2_500))
        val weight = stopped.last

        assertEquals(Step.STOPPED, stopped.step)
        assertTrue("${weight.at}", weight.at.y in end - 1.8..end - 0.1)
        assertEquals(0.0, weight.at.x, 1e-3)
        assertEquals(0.0, weight.down, 0.0)
    }

    @Test
    fun aHardPushFallsOffTheEndIntoTheGutterAndSoftOneIsTakenOffShortOfTheFoulLine() {
        val off = fresh().pushed(push(9_000))
        assertEquals(bed.deep, off.last.down, 0.0)
        assertEquals("puts a weight in the gutter", off.said?.text)

        val short = fresh().pushed(push(300))
        assertEquals("is short of the foul line, so the weight comes off", short.said?.text)
        assertEquals(bed.deep, short.disks[0].down, 0.0)
    }

    @Test
    fun aWeightScoresTheZoneItIsWhollyInAndFourHangingOverTheEnd() {
        val r = bed.radius
        assertEquals(listOf(4, 3, 2, 2, 1, 1, 0), listOf(end - r / 2, end - 0.1, end - 6 * 0.0254 - r - 0.001, end - 6 * 0.0254 - r + 0.001, end - 0.5, end - 1.79, end - 1.81).map { worth(at(0, it)) })
        assertEquals(0, worth(at(0, end - 0.1).copy(down = bed.deep)))
    }

    @Test
    fun onlyTheSideNearestTheEndScoresForWhatIsAheadOfTheOthersBest() {
        assertEquals(listOf(3), scoring(listOf(at(0, end - 0.1), at(1, end - 0.25), at(0, end - 1.0))).map(::worth))
        assertEquals(listOf(4, 2), scoring(listOf(at(1, end - 0.01), at(1, end - 0.25), at(0, end - 1.0))).map(::worth))
        assertEquals(emptyList<Int>(), scoring(listOf(at(0, 1.0), at(1, 2.0))))
    }

    @Test
    fun aRoundIsScoredOnceAllEightAreSlidAndWhoeverScoredGoesFirstNext() {
        val near = List(6) { at(it % 2, 1.0 + it * 0.1, 0.1) }
        val last = fresh().lying(*(near + at(1, end - 0.1) + at(0, end - 0.5)).toTypedArray())

        val stopped = checkNotNull(game.onward(last))
        assertEquals(Step.STOPPED, stopped.step)
        val scored = checkNotNull(game.onward(stopped))
        assertEquals(Step.SCORED, scored.step)
        assertEquals(listOf(0, 3), scored.sides.map(scored.scores::getValue))
        assertEquals(Seat(1), scored.said?.seat)
        assertEquals("scores 3", scored.said?.text)

        val next = checkNotNull(game.onward(scored))
        assertEquals(Step.AIM, next.step)
        assertEquals(bob, next.shooter())
        assertEquals(1, next.round)
    }

    @Test
    fun nobodyScoringChangesTheHammer() {
        val last = fresh().lying(*List(8) { at(it % 2, 2.0 + it * 0.1) }.toTypedArray())
        val scored = checkNotNull(game.onward(checkNotNull(game.onward(last))))

        assertEquals("Nobody scores this round", scored.said?.text)
        assertEquals(1, scored.first)
    }

    @Test
    fun theFirstSideToFifteenWins() {
        val last = fresh().copy(scores = mapOf(setOf(ann) to 13, setOf(bob) to 14)).lying(*(List(7) { at(it % 2, 1.0 + it * 0.1) } + at(1, end - 0.1)).toTypedArray())
        val scored = checkNotNull(game.onward(checkNotNull(game.onward(last))))

        assertEquals(wonBy(listOf(bob)), game.outcome(scored))
        assertNull(game.onward(scored))
    }

    @Test
    fun partnersStandAtOppositeEndsSoThatOneOfEachSideSlidesARound() {
        val four = fresh(4)
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), listOf(four, four.copy(round = 1)).map { state -> listOf(state.shooter(0), state.shooter(1)).map { it.index } })
        assertEquals(listOf(game.shoot), game.legalMoves(fresh(), ann))
        assertEquals(emptyList<Move>(), game.legalMoves(fresh(), bob))
    }

    @Test
    fun aWeightThatHitsAnotherHeadOnStopsAndSendsItOn() {
        val struck = fresh().lying(at(0, 4.0)).copy(step = Step.AIM).pushed(push(2_500))

        assertTrue(struck.strikes > 0)
        assertTrue("${struck.disks.take(2).map { it.at }}", struck.disks[0].at.y > struck.disks[1].at.y + 0.3)
    }
}
