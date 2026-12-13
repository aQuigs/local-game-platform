package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Test

private val STEP = 10.milliseconds

class HandlingReaderTest {
    private val reader = HandlingReader()
    private var now = Duration.ZERO

    private fun steps(lasting: Duration) = generateSequence(Duration.ZERO) { it + STEP }.takeWhile { it < lasting }

    /** By so many degrees in all. */
    private fun turn(degrees: Int, lasting: Duration = 200.milliseconds) = steps(lasting).mapNotNull {
        now += STEP
        reader.turning(now, across = 0.0, around = degrees * 1000.0 / lasting.inWholeMilliseconds)
    }.toList()

    /** Back and forth so many times. */
    private fun shake(swings: Int, force: Double = 20.0) = (1..swings).flatMap { swing ->
        steps(100.milliseconds).mapNotNull {
            now += STEP
            reader.moving(now, listOf(if (swing % 2 == 0) force else -force, 0.0, 0.0))
        }
    }

    private fun rest(lasting: Duration) = steps(lasting).flatMap {
        now += STEP
        listOfNotNull(reader.turning(now, 0.0, 0.0), reader.moving(now, listOf(0.0, 0.0, 0.0)))
    }.toList()

    @Test
    fun aTwistCountsOnceAndNotAsItIsTurnedBack() {
        assertEquals(listOf(Handled.TWISTED), turn(70) + rest(100.milliseconds) + turn(-70) + rest(300.milliseconds))
        assertEquals(listOf(Handled.TWISTED), turn(70))
    }

    @Test
    fun eitherWayIsATwist() = assertEquals(listOf(Handled.TWISTED), turn(-70))

    @Test
    fun aDeviceThatIsSlowlyTiltedIsNotTwisted() = assertEquals(emptyList<Handled>(), turn(70, lasting = 5_000.milliseconds))

    @Test
    fun aShakeCountsOnceUntilItIsStill() {
        assertEquals(listOf(Handled.SHAKEN), shake(9))

        rest(900.milliseconds)
        assertEquals(listOf(Handled.SHAKEN), shake(4))
    }

    @Test
    fun aKnockOrAGentleSwayIsNoShake() = assertEquals(emptyList<Handled>(), shake(2) + rest(900.milliseconds) + shake(9, force = 5.0))

    @Test
    fun whatTurnsAsItIsShakenIsNotTwisted() {
        shake(4)

        assertEquals(emptyList<Handled>(), turn(60))
    }
}
