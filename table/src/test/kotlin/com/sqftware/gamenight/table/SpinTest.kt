package com.sqftware.gamenight.table

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpinTest {
    private fun seen(turned: List<Int>, spin: List<Int> = Spun.STILL) = Ring.Marble(0, 0, turned = turned, spin = spin)

    /** A quarter turn counterclockwise as seen from above, and the same written the other way. */
    private val quarter = listOf(707, 0, 0, 707)
    private val opposite = quarter.map { -it }

    /** To the last digit, whichever way it is written. */
    private fun assertTurned(expected: List<Int>, from: Spun, to: List<Int>, by: Float) {
        val turned = spunBetween(from, seen(to), by)

        assertTrue("$turned for $expected", listOf(1, -1).any { way -> expected.zip(turned).all { (one, other) -> abs(one - way * other) <= 1 } })
    }

    @Test
    fun halfwayBetweenTwoTurnsIsHalfAsFarAndTheShortWayEvenWrittenTheOtherWay() {
        val eighth = listOf(924, 0, 0, 383)

        assertTurned(eighth, seen(Spun.MADE), quarter, 0.5f)
        assertTurned(eighth, seen(Spun.MADE), opposite, 0.5f)
        assertTurned(Spun.MADE, seen(Spun.MADE), quarter, 0f)
    }

    @Test
    fun whatIsTurnedTheSameInTwoViewsDoesNotTurnBetweenEvenWrittenTheOtherWay() {
        for (by in listOf(0.25f, 0.5f, 0.75f)) for (same in listOf(quarter, opposite)) assertTurned(quarter, seen(quarter), same, by)
    }

    // At 70 radians a second about the upright, it turns 4.62 radians in a tick, which the shortest way is 1.66 backward
    @Test
    fun whatSpinsFastTurnsOnForwardBetweenViewsWhereTheShortestWayIsBackward() {
        val ahead = listOf(-673, 0, 0, 740)
        val spinning = seen(Spun.MADE, spin = listOf(0, 0, 700))

        assertTurned(listOf(404, 0, 0, 915), spinning, ahead, 0.5f)
        assertTurned(Spun.MADE, spinning, ahead, 0f)
        assertTurned(ahead, spinning, ahead, 1f)
        assertTurned(quarter, seen(quarter, spin = listOf(0, 300, 0)), opposite, 0.5f)
    }

    @Test
    fun whatAnotherDeviceSaysThatMakesNoSenseIsLeftOut() {
        val senseless = seen(listOf(0, 0), spin = listOf(5))

        assertEquals(null, Quaternion.of(senseless.turned))
        assertEquals(Vector3.NONE, senseless.spins)
        assertEquals(quarter, spunBetween(senseless, seen(quarter), 0.5f))
    }

    @Test
    fun aBallThatSlidesIsTurnedByTheFloorUntilItRolls() {
        val ball = Round(0.01)
        val down = Vector3(0.0, 0.0, -1.0)
        val speed = Vector3(1.4, 0.0, 0.0)
        var spins = Vector3.NONE

        repeat(100) { spins += ball.spunBy(down, ball.surface(down, speed, spins), most = 0.01) }

        assertEquals("as a wheel that rolls to the right", 140.0, spins.y, 1e-6)
        assertEquals(0.0, ball.surface(down, speed, spins).length, 1e-9)
    }

    @Test
    fun aBallThatSlidesIsSlowedByWhatTurnsItToFiveSeventhsOfItsSpeed() {
        val ball = Round(0.01)
        val down = Vector3(0.0, 0.0, -1.0)
        var speed = Vector3(1.4, 0.0, 0.0)
        var spins = Vector3.NONE

        repeat(100) {
            val spun = ball.spunBy(down, ball.surface(down, speed, spins), most = 0.01)
            spins += spun
            speed += ball.spedBy(down, spun)
        }

        assertEquals(1.0, speed.x, 1e-6)
        assertEquals(100.0, spins.y, 1e-6)
    }
}
