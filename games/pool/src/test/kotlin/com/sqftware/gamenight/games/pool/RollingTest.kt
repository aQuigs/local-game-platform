package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val R = PoolTable.BALL

/** Balls against what was measured of real ones, or follows from the laws that they obey. */
class RollingTest {
    private fun rolling(number: Int, at: Vector, speed: Vector, side: Double = 0.0) = Ball(number, at, speed, Vector3(-speed.y / R, speed.x / R, side))

    private fun List<Ball>.untilStill() = generateSequence(this) { balls -> balls.takeIf { it.any(Ball::isMoving) }?.rolled()?.balls }

    private fun List<Ball>.ball(number: Int) = first { it.number == number }

    /** How fast, and at how many degrees from the cushion, a ball leaves that comes to it so, on the table of the paper, with a nose at 1.4 radii. */
    private fun cushioned(degrees: Double, top: Double = 1.0, side: Double = 0.0): Pair<Double, Double> {
        val way = (degrees * PI / 180).let { Vector(cos(it), sin(it)) }
        val ball = Ball(0, Vector.NONE, way, Vector3(-way.y * top / R, way.x * top / R, side / R))
        val off = ball.cushioned(Vector(0.0, 1.0), high = 1.4, sliding = 0.212).speed

        return off.length to atan2(-off.y, off.x) * 180 / PI
    }

    /** Figures 9 and 10 of Mathavan, Jackson and Parkin (2010), read off its plots. */
    @Test
    fun aCushionSendsABallBackAsFastAsItWasMeasuredTo() {
        assertEquals("rolling", 0.912, cushioned(90.0).first, 0.01)
        assertEquals("sliding", 0.838, cushioned(90.0, top = 0.0).first, 0.01)
        assertEquals("with draw", 0.867, cushioned(90.0, top = -1.0).first, 0.01)
        assertEquals("rolling, at an angle", 0.848, cushioned(40.0).first, 0.01)
    }

    @Test
    fun sideSpinTurnsTheWayOffACushion() {
        assertEquals(90.0, cushioned(90.0).second, 0.1)
        val (one, other) = cushioned(90.0, side = 1.0).second to cushioned(90.0, side = -1.0).second

        assertEquals("both ways alike", 180.0, one + other, 0.1)
        assertEquals(14.0, abs(one - 90), 1.0)
    }

    @Test
    fun aBallStruckInItsMiddleSlidesThenRollsAtFiveSeventhsOfItsSpeed() {
        val path = listOf(Ball(0, Vector(0.0, -1.0), Vector(0.0, 1.4))).untilStill().map { it.single() }
        val rolls = path.first { abs(it.speed.y / R + it.spins.x) < 0.01 }

        assertEquals(1.4 * 5 / 7, rolls.speed.length, 0.02)
        assertEquals("stops for good", Vector.NONE, path.last().speed)
    }

    /** Dr. Dave's TP 3.1: a ball that stops dead sends the other off at right angles to its own way, less what they rub. */
    @Test
    fun aSlidingBallThatHitsAnotherLeavesItAtARightAngle() {
        val from = Vector(0.0, 0.0)
        // Half a ball aside, a cut of 30 degrees
        val other = Vector(R, 2 * R * cos(PI / 6) + 0.05)
        val roll = listOf(Ball(0, from, Vector(0.0, 3.0)), Ball(1, other)).rolled().balls
        val (one, next) = roll.ball(0).speed to roll.ball(1).speed

        val between = (atan2(next.x, next.y) - atan2(one.x, one.y)) * 180 / PI
        assertEquals(90.0, between, 6.0)
        // Thrown up to some 5 degrees from the line between them, by what they rub
        assertEquals(30.0, atan2(next.x, next.y) * 180 / PI, 5.0)
    }

    @Test
    fun followRollsOnDrawComesBackAndStunStopsDead() {
        fun after(top: Double): Double {
            val balls = listOf(Ball(0, Vector(0.0, -0.3), Vector(0.0, 2.0), Vector3(-top * 2.0 / R, 0.0, 0.0)), Ball(1, Vector(0.0, 0.0)))

            // By the time the other comes to the end of the table
            return balls.untilStill().takeWhile { it.ball(1).at.y < 0.9 }.last().ball(0).at.y + 2 * R
        }

        assertTrue("follow ${after(1.0)}", after(1.0) > 0.15)
        assertTrue("draw ${after(-1.2)}", after(-1.2) < -0.05)
        assertEquals("stun", 0.0, after(-0.3), 0.03)
    }

    @Test
    fun aBallStraightAtAPocketFallsAndOneAtItsCornerRattles() {
        val toward = (Pocket.UPPER_RIGHT.mouth - Vector(0.2, 0.4)).to(1.0)
        val end = listOf(rolling(3, Vector(0.2, 0.4), toward * 1.5)).untilStill().last()
        assertEquals("gone from the table", emptyList<Ball>(), end)

        // At the tip of a cushion, far too fast
        val tip = Edges[1].to
        val aside = (tip - Vector(0.0, 0.0)).to(1.0)
        val left = listOf(rolling(3, Vector(0.0, 0.0), aside * 4.0)).untilStill().last()
        assertEquals(1, left.size)
    }

    @Test
    fun ballsThatMeetTwiceAsFastAreHeardTwiceAsLoud() {
        fun loud(fast: Double) = listOf(rolling(0, Vector.NONE, Vector(0.0, fast)), Ball(3, Vector(0.0, 2 * R + 0.001))).rolled().hits.single { it.on == PoolTable.On.BALL }.loud.toDouble()

        assertEquals(25.0, loud(1.0), 1.0)
        assertEquals(50.0, loud(2.0), 1.0)
    }

    /** Not as it slides around in it, nor with a crack for each ball of a rack. */
    @Test
    fun aPocketIsHeardAtItsWallAndAsTheBallLandsAndABreakAsOneCrack() {
        fun List<Ball>.heard() = generateSequence(rolled()) { roll -> roll.takeIf { it.balls.any(Ball::isMoving) }?.balls?.rolled() }.flatMap { it.hits }.toList()

        fun knocks(from: Vector, toward: Vector) = listOf(rolling(3, from, (toward - from).to(2.0))).heard().count { it.on == PoolTable.On.POCKET }

        assertEquals("into its middle", 2, knocks(Pocket.UPPER_RIGHT.at - Vector(0.5, 0.5), Pocket.UPPER_RIGHT.at))
        assertEquals("around its wall", 1, knocks(Vector(0.2, 0.4), Pocket.UPPER_RIGHT.mouth))

        val broken = EightBall.racked(1) + Ball(0, Vector(0.0, PoolTable.HEAD_STRING), Vector(0.0, 8.5))
        assertEquals(1, broken.heard().count { it.on == PoolTable.On.RACK })
    }

    @Test
    fun noBallEverLeavesTheTableButByAPocketNorLiesInAnother() {
        for (seed in 1L..20L) {
            val balls = EightBall.racked(seed) + Ball(0, Vector(0.05 * (seed % 7 - 3), PoolTable.HEAD_STRING - 0.1), Vector(0.0, 8.5).spun((seed % 5 - 2) * 0.01))
            val all = balls.untilStill().onEach { now ->
                for (ball in now.filter { it.isOnTable }) assertTrue("$seed: $ball", abs(ball.at.x) < PoolTable.WIDE / 2 + 0.05 && abs(ball.at.y) < PoolTable.LONG / 2 + 0.05)
            }.toList()
            val lying = all.last()

            assertTrue("$seed: ${all.size * TICK} s", all.size * TICK in 3.0..25.0)
            for (i in lying.indices) for (j in 0 until i) assertTrue("$seed", (lying[i].at - lying[j].at).length > 2 * R - 1e-6)
        }
    }
}
