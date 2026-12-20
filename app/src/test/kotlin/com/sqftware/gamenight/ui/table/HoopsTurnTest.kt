package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Hoops
import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Test

class HoopsTurnTest {
    private fun assertNear(expected: Aloft, actual: Aloft) = listOf(expected.x to actual.x, expected.y to actual.y, expected.z to actual.z).forEach { (want, got) ->
        assertEquals("$actual", want, got, 0.01f)
    }

    @Test
    fun aBallIsDrawnTurnedAsItsHostSaysAndTheSameFromEitherEnd() {
        val still = Hoops.Ball(0, 0, 0)
        // A quarter turn counterclockwise as seen from above
        val turned = still.copy(turned = listOf(707, 0, 0, 707))

        assertNear(still.orientation(0).x.turned(PI.toFloat() / 2), turned.orientation(0).x)
        assertNear(still.orientation(0).y.turned(PI.toFloat() / 2), turned.orientation(0).y)
        assertNear(turned.orientation(0).x.turned(PI.toFloat()), turned.orientation(1).x)
        assertNear(still.orientation(0).x, still.copy(turned = listOf(0, 0)).orientation(0).x)
    }
}
