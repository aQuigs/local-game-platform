package com.sqftware.gamenight.exact

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Run on Java and on iOS: whatever comes of the same numbers is the same on both, to the last bit. `ExactTest` has what that is. */
class AlikeEverywhereTest {
    @Test
    fun theSameNumbersComeToTheSame() {
        val random = Random(1)
        var all = 0L

        repeat(200_000) {
            val x = random.nextDouble(-50.0, 50.0)
            val y = random.nextDouble(-50.0, 50.0)

            for (each in doubleArrayOf(sin(x), cos(x), sin(x * 1e6), atan(x), asin(x / 50), exp(x), ln(y * y), hypot(x, y), atan2(y, x), pow(y * y, x / 10))) all = all * 31 + each.toRawBits()
        }

        assertEquals(-8096805695633768318, all)
    }
}
