package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Hoops
import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Test

class HoopsTurnTest {
    private val molded = listOf(1000, 0, 0, 0)

    /** A quarter turn counterclockwise as seen from above, and the same written the other way. */
    private val quarter = listOf(707, 0, 0, 707)
    private val opposite = quarter.map { -it }

    private fun assertNear(expected: Aloft, actual: Aloft) = listOf(expected.x to actual.x, expected.y to actual.y, expected.z to actual.z).forEach { (want, got) ->
        assertEquals("$actual", want, got, 0.01f)
    }

    @Test
    fun halfwayBetweenTwoTurnsIsHalfAsFarAndTheShortWayRoundEvenWrittenTheOtherWay() {
        val eighth = listOf(924, 0, 0, 383)

        assertEquals(eighth, turnBetween(molded, quarter, 0.5f))
        assertEquals(eighth, turnBetween(molded, opposite, 0.5f))
        assertEquals(molded, turnBetween(molded, quarter, 0f))
    }

    @Test
    fun betweenTwoViewsOfABallTurnedTheSameItDoesNotTurnEvenWrittenTheOtherWay() {
        val turned = Hoops.Ball(0, 0, 0, turned = quarter)

        for (by in listOf(0.25f, 0.5f, 0.75f)) {
            assertEquals(quarter, turnBetween(quarter, quarter, by))
            assertEquals(quarter, turnBetween(quarter, opposite, by))
        }
        assertNear(turned.orientation(0).x, turned.copy(turned = opposite).orientation(0).x)
        assertNear(turned.orientation(0).y, turned.copy(turned = opposite).orientation(0).y)
    }

    // At 70 radians a second about the upright, it turns 4.62 radians in a tick, which the shortest way round is 1.66 backward
    @Test
    fun aBallThatSpinsFastTurnsOnForwardBetweenViewsWhereTheShortestWayIsBackward() {
        val ahead = listOf(-673, 0, 0, 740)
        val spin = listOf(0, 0, 700)

        assertEquals(listOf(404, 0, 0, 915), spunBetween(molded, ahead, spin, 0.5f))
        assertEquals(molded, spunBetween(molded, ahead, spin, 0f))
        assertEquals(ahead, spunBetween(molded, ahead, spin, 1f))
        assertEquals(quarter, spunBetween(quarter, opposite, listOf(0, 300, 0), 0.5f))
    }

    @Test
    fun aBallIsDrawnTurnedAsItsHostSaysAndTheSameFromEitherEnd() {
        val still = Hoops.Ball(0, 0, 0)
        val turned = still.copy(turned = quarter)

        assertNear(still.orientation(0).x.turned(PI.toFloat() / 2), turned.orientation(0).x)
        assertNear(still.orientation(0).y.turned(PI.toFloat() / 2), turned.orientation(0).y)
        assertNear(turned.orientation(0).x.turned(PI.toFloat()), turned.orientation(1).x)
        assertNear(still.orientation(0).x, still.copy(turned = listOf(0, 0)).orientation(0).x)
    }
}
