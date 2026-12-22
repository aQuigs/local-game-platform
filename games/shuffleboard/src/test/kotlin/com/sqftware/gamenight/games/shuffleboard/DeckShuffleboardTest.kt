package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckShuffleboardTest : GameContract<ShuffleState>(DeckShuffleboard) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val game = DeckShuffleboard
    private val bed = Lane.Bed.COURT
    private val end = bed.long
    private val foot = 0.3048

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** Ann's side yellow and first, with nothing shot yet. */
    private fun fresh(players: Int = 2) = game.start(players, Rules.DEFAULT, seed = 1).copy(first = 0, opened = 0).let { game.teamed(it, List(players) { seat -> seat % 2 }) }

    private fun push(fast: Int, toward: Int = 0, from: Int = Move.Shoot.ALONG / 2, behind: Int = 0) = Move.Shoot(game.board, toward, fast, from, behind)

    /** Once all that a push set sliding has stopped. */
    private fun ShuffleState.pushed(move: Move.Shoot, by: Seat = shooter()) = generateSequence(game.play(this, by, move)) { it.takeIf { it.step == Step.SLIDE }?.let(game::onward) }.last()

    /** As if so many discs had been shot and lay there. */
    private fun ShuffleState.lying(vararg discs: Slider) = copy(disks = discs.toList() + disks.drop(discs.size), slid = discs.size, step = Step.SLIDE, before = disks)

    /** Once a frame in which these lay at its end has been scored. */
    private fun ShuffleState.scoredWith(vararg discs: Slider) = checkNotNull(game.onward(checkNotNull(game.onward(lying(*discs)))))

    /** A disc so far from the far baseline. */
    private fun at(side: Int, back: Double, across: Double = 0.0) = Slider(side, Vector(across, end - back))

    /** Seven discs that score nothing and lie out of the way, and then [last]. */
    private fun frame(last: Slider) = (List(7) { at(it % 2, DEAD_LINE - 0.2 - it * 0.2, 0.6) } + last).toTypedArray()

    @Test
    fun aDiscSlowsAsOnAConcreteCourtAndAnOrdinaryPushFromFiveFeetStopsNearTheTenAt() {
        val stopped = fresh().pushed(push(2_500))
        val disc = stopped.last

        assertEquals(Step.STOPPED, stopped.step)
        assertTrue("${disc.at}", end - disc.at.y in 2 * foot..13 * foot)
        assertEquals(0.0, disc.down, 0.0)
    }

    @Test
    fun aSoftPushIsShortOfTheDeadLineAndAHardOneLeavesTheCourtAndBothComeOffIntoTheAlley() {
        val short = fresh().pushed(push(400))
        assertEquals("is short of the dead line, so the disc comes off", short.said?.text)
        assertEquals(bed.deep, short.disks[0].down, 0.0)

        val long = fresh().pushed(push(9_000))
        assertEquals("sends a disc off the end", long.said?.text)
        assertEquals(bed.deep, long.disks[0].down, 0.0)
    }

    @Test
    fun aDiscPushedAsideFallsIntoTheAlley() {
        val aside = fresh().pushed(push(2_500, toward = Move.Shoot.toward(0.5), from = Move.Shoot.ALONG - 1))

        assertEquals("puts a disc in the alley", aside.said?.text)
        assertTrue(aside.falls > 0)
    }

    @Test
    fun aDiscScoresTheZoneItIsWhollyInAndNothingOnALine() {
        val clear = bed.radius + LINE / 2 + 0.001
        val lying = listOf(0.25 to 0.2, 0.9 to 0.2, 1.8 to 0.2, 2.6 to 0.0, 1.5 * foot + clear to 0.2, 1.5 * foot + clear - 0.002 to 0.2, 4.5 * foot to 0.2, 3.4 to 0.0, 0.05 to 0.2)

        assertEquals(listOf(-10, 7, 8, 10, 7, 0, 0, 0, 0), lying.map { (back, across) -> game.worth(at(0, back, across)) })
        assertEquals("on the center line", 0, game.worth(at(0, 0.9, 0.05)))
        assertEquals("over the side of the triangle", 0, game.worth(at(0, 2.6, 0.12)))
        assertEquals("the kitchen's triangle is no line", -10, game.worth(at(0, 0.25, 0.0)))
    }

    @Test
    fun aDiscTouchingTheDeadLineStaysAndOneWhollyPastTheFarBaselineIsDead() {
        val reach = bed.radius + LINE / 2

        assertEquals(listOf(false, true, false, true), listOf(DEAD_LINE + reach - 0.001, DEAD_LINE + reach + 0.001, -reach + 0.001, -reach - 0.001).map { game.isDead(at(0, it)) })
    }

    @Test
    fun bothSidesScoreEveryFrameAndTheLeadChangesEveryFrameInSingles() {
        val scored = fresh().scoredWith(at(0, 2.6), at(1, 1.8, -0.2), at(0, 0.9, 0.3), at(1, 0.25, -0.5), *frame(at(0, 0.9, -0.3)).drop(4).toTypedArray())

        assertEquals(Step.SCORED, scored.step)
        assertEquals(listOf(24, -2), scored.sides.map(scored.scores::getValue))
        assertEquals("Yellow scores 10 + 7 + 7 = 24 and black scores 8 − 10 = −2", scored.said?.text)

        val next = checkNotNull(game.onward(scored))
        assertEquals(1, next.round)
        assertEquals(bob, next.shooter())
        assertEquals("yellow waits on the left at the foot", listOf(true, false), listOf(0, 1).map { side -> next.disks.filter { it.side == side }.all { it.at.x < 0 } })
    }

    @Test
    fun partnersKeepTheLeadForTwoFramesAndShootFromTheirOwnEnd() {
        val leads = generateSequence(fresh(4)) { state -> game.onward(state.scoredWith(*frame(at(0, 3.5))))?.takeIf { it.round < 4 } }.toList()

        assertEquals(listOf(0, 0, 1, 1), leads.map { it.first })
        assertEquals(listOf(0, 2, 1, 3), leads.map { it.shooter(it.first).index })
    }

    @Test
    fun theFirstSideToTheTargetWithMoreWins() {
        val scored = fresh().copy(scores = mapOf(setOf(ann) to 70, setOf(bob) to 60)).scoredWith(*frame(at(0, 2.6)))

        assertEquals(wonBy(listOf(ann)), game.outcome(scored))
        assertNull(game.onward(scored))
    }

    @Test
    fun aTieAtTheTargetIsPlayedOnForTwoMoreFramesAndThenTheHigherWins() {
        val tied = fresh().copy(scores = mapOf(setOf(ann) to 65, setOf(bob) to 75)).scoredWith(*frame(at(0, 2.6)))
        assertEquals("It's a tie at 75, so play another two frames", tied.said?.text)
        assertNull(game.outcome(tied))

        val ahead = checkNotNull(game.onward(tied)).scoredWith(*frame(at(1, 2.6)))
        assertEquals(listOf(75, 85), ahead.sides.map(ahead.scores::getValue))
        assertNull("not until two frames are over", game.outcome(ahead))

        val over = checkNotNull(game.onward(ahead)).scoredWith(at(0, 2.6), *frame(at(1, 0.25, -0.5)).drop(1).toTypedArray())
        assertEquals(wonBy(listOf(ann)), game.outcome(over))
    }
}
