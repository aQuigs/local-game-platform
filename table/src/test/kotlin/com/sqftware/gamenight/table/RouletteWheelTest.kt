package com.sqftware.gamenight.table

import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouletteWheelTest {
    private val RouletteWheel.Strike.pocket get() = (before / 100f).roundToInt()

    @Test
    fun aBallThrownAtRandomHopsThenRattlesUntilItLiesInItsPocketWhileTheWheelIsStillOut() {
        for (strikes in thrown) {
            assertTrue("$strikes", strikes.first().at in 2_250..2_500 && strikes.last().at <= RouletteWheel.MILLIS - 800)
            assertTrue("$strikes", strikes.zipWithNext().all { (from, to) -> to.at > from.at })
            assertTrue("off both frets of its pocket: $strikes", strikes.last().before in -20..20)
        }
        assertEquals(thrown.size, thrown.toSet().size)
        assertTrue("from some ten strikes to some sixteen", thrown.map { it.size }.toSet().containsAll((10..16).toList()))
    }

    @Test
    fun theBallGoesToAnotherPocketOnlyOverTheFretBetween() {
        for (strikes in thrown) {
            assertTrue("$strikes", strikes.zipWithNext().all { (from, to) -> to.pocket == from.pocket || from.high >= 26 })
        }
    }

    @Test
    fun theBallMostlyGoesTheWayItRolledButSometimesBouncesBack() {
        val moves = thrown.flatMap { strikes -> strikes.zipWithNext { from, to -> to.pocket - from.pocket }.filter { it != 0 } }

        assertTrue("$moves", moves.count { it < 0 } > 1.5 * moves.count { it > 0 } && moves.count { it > 0 } > thrown.size / 2)
    }

    @Test
    fun aFewOfItsStrikesAreHopsAndTheRestRattles() {
        val hops = thrown.map { strikes -> 1 + strikes.dropLast(1).count { it.high >= RouletteWheel.HOP } }

        assertTrue("$hops", hops.average() in 3.5..7.0 && thrown.zip(hops) { strikes, hops -> strikes.size - hops }.average() > 5)
    }

    companion object {
        // Thrown once, rather than for each test, which JUnit makes the class anew for
        private val thrown = List(1_000) { RouletteWheel.thrown(Random(it)) }
    }
}
