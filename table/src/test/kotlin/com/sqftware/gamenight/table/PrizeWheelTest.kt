package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrizeWheelTest {
    private fun wheel(turned: Int, isOnEdge: Boolean = false) = PrizeWheel(List(20) { Wedge("$it", WedgeColor.RED) }, turned = turned, isOnEdge = isOnEdge)

    @Test
    fun itsPinsPassSlowerAndSlowerUntilItStops() {
        for (turned in listOf(8, 50, 96, 600)) {
            val wheel = wheel(turned)
            val apart = wheel.hits.zipWithNext { one, next -> next - one }

            // But for what is lost to whole milliseconds
            assertTrue("$turned: $apart", apart.zipWithNext().all { (one, next) -> next >= one - 1 })
            assertTrue(wheel.hits.last() < wheel.millis)
        }
    }

    @Test
    fun eachPinIsHeardButForThoseTooFastToTellApart() {
        assertEquals(8 * PrizeWheel.PINS, wheel(turned = 8).hits.size)
        assertEquals(8, wheel(turned = 8, isOnEdge = true).hits.size)
        assertTrue(wheel(turned = 600).hits.size < 80)
    }

    @Test
    fun oneAtRestIsNotHeard() = assertEquals(emptyList<Int>(), wheel(turned = 0).hits)
}
