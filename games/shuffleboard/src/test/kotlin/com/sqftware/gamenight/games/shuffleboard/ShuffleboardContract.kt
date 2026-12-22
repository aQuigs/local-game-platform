package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the tests of every shuffleboard have in common: Ann's side and Bob's, and how to lay out disks and push them, from so far [behind] the limit of a push. */
abstract class ShuffleboardContract(protected val game: Shuffleboard, private val behind: Int) : GameContract<ShuffleState>(game) {
    protected val ann = Seat(0)
    protected val bob = Seat(1)
    protected val bed = game.bed
    protected val end = bed.long

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** Ann's side first, and of the bed's first color, with nothing slid yet. */
    protected fun fresh(players: Int = 2) = game.start(players, Rules.DEFAULT, seed = 1).copy(first = 0, opened = 0).let { game.teamed(it, List(players) { seat -> seat % 2 }) }

    protected fun push(fast: Int, toward: Int = 0, from: Int = Move.Shoot.ALONG / 2, twist: Int = 0) = Move.Shoot(game.board, toward, fast, from, behind, twist)

    /** Once all that a push set sliding has stopped. */
    protected fun ShuffleState.pushed(move: Move.Shoot, by: Seat = shooter()) = generateSequence(game.play(this, by, move)) { it.takeIf { it.step == Step.SLIDE }?.let(game::onward) }.last()

    /** As if these had been slid, and were stopping where they lie. */
    protected fun ShuffleState.lying(vararg disks: Slider) = lying(disks.toList(), Step.SLIDE)

    /** Once a round in which these lay has been scored. */
    protected fun ShuffleState.scoredWith(vararg disks: Slider) = checkNotNull(game.onward(checkNotNull(game.onward(lying(*disks)))))

    /** The disk just pushed with [move], as it sets off. */
    protected fun ShuffleState.setOff(move: Move.Shoot) = game.play(this, shooter(), move).last

    /** A disk so far [short] of the far end of the bed, and so far [across] from its middle. */
    protected fun at(side: Int, short: Double, across: Double = 0.0) = Slider(side, Vector(across, end - short))

    // Both screens take one that goes half a meter from one view to the next for one put elsewhere
    @Test
    fun theHardestPushIsSeenToSlide() {
        val fastest = fresh().setOff(push(Move.Flick.FASTEST)).speed.length

        assertTrue("$fastest m/s", fastest * TICK < 0.5)
    }

    @Test
    fun aPushStartsClearOfTheDisksThatWaitHoweverFarItIsDrawnBack() {
        val waiting = fresh().disks.drop(1).filter { it.down == 0.0 }
        val places = 0 until Move.Shoot.ALONG step 9

        for (from in places) for (behind in places) {
            val at = bed.letGo(from, behind)
            assertTrue("$at", waiting.all { (it.at - at).length >= 2 * bed.radius })
        }
    }
}
