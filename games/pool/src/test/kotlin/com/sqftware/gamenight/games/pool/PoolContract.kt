package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Cueing
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What every game of pool holds to, whatever its balls are for, and a hand to play it with. */
abstract class PoolContract<T : Kept>(private val game: Pool<T>) : GameContract<PoolState<T>>(game) {
    protected val ann = Seat(0)
    protected val bob = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    /** A ball that waits before the upper right pocket, and where from the cue ball sends it straight in. */
    protected val atPocket = Vector(0.45, 1.0)
    protected val straight = Vector(0.15, 0.61)
    protected val away = Vector(-0.3, 0.2)

    /** In the way of a shot from [straight] at what waits [atPocket], which it knocks in. */
    protected val between = Vector(0.32, 0.83)
    protected val footSpot = Vector(0.0, PoolTable.FOOT_SPOT)

    /** The break, as if [balls] were all there is of the rack. */
    protected fun breaking(vararg balls: Pair<Int, Vector>, rules: Rules = Rules.DEFAULT) = game.lying(straight, *balls, rules = rules).copy(isBreak = true)

    protected fun PoolState<T>.at(ball: Int) = balls.single { it.number == ball }.at

    protected fun PoolState<T>.hold(cue: PoolCue) = game.play(this, seat, Move.Hold(game.board, cue))

    protected fun PoolState<T>.shoot(ball: Int, fast: Int = 1750, above: Int = 0) = with(game) { this@shoot.shoot(ball, Pocket.UPPER_RIGHT, fast, above) }

    protected fun PoolState<T>.settled() = game.settled(this)

    protected fun PoolState<T>.sink(ball: Int) = shoot(ball).settled()

    /** With follow, so that the cue ball goes in after it. */
    protected fun PoolState<T>.scratch(ball: Int) = shoot(ball, above = 450).settled()

    protected fun PoolState<T>.breaks(fast: Int) = hold(cue.copy(fast = fast)).settled()

    protected fun PoolState<T>.say(words: Move.Say) = game.play(this, seat, words)

    protected val PoolState<T>.table get() = game.view(this, seat).piles.single().pieces.last() as PoolTable

    protected val PoolState<T>.pocketed get() = game.start(2, rules, 1).left - left.toSet()

    @Test
    fun noTwoBallsOfARackTouch() {
        for (seed in 1L..20L) {
            val balls = game.start(2, Rules.DEFAULT, seed).balls

            for (ball in balls) for (other in balls - ball) assertTrue((ball.at - other.at).length > 2 * PoolTable.BALL)
        }
    }

    @Test
    fun aShotThatDrivesNothingToACushionIsAFoulUnlessThatIsNoTableScratch() {
        fun soft(rules: Rules) = game.lying(Vector(0.0, 0.0), 3 to Vector(0.0, 0.2), 9 to away, rules = rules).run { hold(cue.copy(toward = 0, fast = 200)) }.settled()

        assertEquals("fouls: drives no ball to a cushion", soft(Rules.DEFAULT).foul)
        val fine = soft(Rules.DEFAULT.with(Pool.cushionOption, false))
        assertNull(fine.foul)
        assertEquals(bob, fine.seat)
        assertNull(fine.inHand)
    }

    @Test
    fun aCrookedPushCountsAsTheHouseRuleHasIt() {
        fun astray(rules: Rules) = PoolView.off(Vector(0.0, 0.0), Vector(0.0, 100.0), Vector(20.0, 0.0), game.start(2, rules, 1).table.strays)

        assertEquals(listOf(20.0, 5.0, 0.0), listOf(Rules.DEFAULT, Rules.DEFAULT.with(Pool.strayOption, Cueing.LOW), Rules.DEFAULT.with(Pool.strayOption, Cueing.OFF)).map(::astray))
    }

    @Test
    fun aBallFrozenToACushionHasToLeaveItToCount() {
        val frozen = Vector(0.0, PoolTable.LONG / 2 - reach())
        val soft = game.lying(frozen - Vector(0.0, 0.2), 3 to frozen, 9 to away).run { hold(cue.copy(toward = 0, fast = 240)) }.settled()

        assertEquals("fouls: drives no ball to a cushion", soft.foul)
    }

    @Test
    fun aScratchGivesTheCueBallToTheOther() {
        val scratched = game.lying(straight, 3 to atPocket, 9 to away).scratch(3)

        assertEquals("scratches", scratched.foul)
        assertEquals(bob to Reach.ANYWHERE, scratched.seat to scratched.inHand)
        assertTrue(scratched.balls.none { it.number == 0 })
    }

    @Test
    fun aCueIsOnlyHeldAsItCanBe() {
        val state = game.lying(straight, 3 to atPocket, 9 to away)
        val wrong = listOf(state.cue.copy(seat = bob), state.cue.copy(toward = 360_000), state.cue.copy(drawn = 1001), state.cue.copy(fast = PoolCue.SLOWEST - 1), state.cue.copy(fast = PoolCue.FASTEST + 1), state.cue.copy(aside = 400, above = 400), state.cue.copy(pocket = 6))
        for (cue in wrong) assertEquals("$cue", state, state.hold(cue))

        val inHand = state.copy(inHand = Reach.BEHIND_LINE, balls = state.balls.drop(1))
        assertEquals("on another ball", inHand.copy(inHand = Reach.ANYWHERE), inHand.copy(inHand = Reach.ANYWHERE).run { hold(cue.copy(x = 4500, y = 10_000)) })
        assertEquals("past the line", inHand, inHand.run { hold(cue.copy(x = 0, y = 0)) })
        assertEquals("off the table", inHand, inHand.run { hold(cue.copy(x = 6000, y = -9000)) })
    }

    @Test
    fun aCueBallInHandIsPutDownClearOfTheOthers() {
        val balls = game.start(2, Rules.DEFAULT, 1).table.copy(inHand = Reach.ANYWHERE)
        val at = balls.holding(Vector(0.0, 0.65))

        assertTrue(balls.isFree(at))
        assertTrue("$at", (at - Vector(0.0, 0.65)).length < 0.15)
    }
}
