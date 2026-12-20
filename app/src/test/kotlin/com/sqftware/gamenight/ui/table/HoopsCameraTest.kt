package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Hoops.Companion.HALF_LONG
import com.sqftware.gamenight.table.Hoops.Companion.HALF_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Y
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Z
import com.sqftware.gamenight.table.Hoops.Companion.TRAY_END
import com.sqftware.gamenight.table.Hoops.Companion.TRAY_LOW
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import org.junit.Assert.assertEquals
import org.junit.Test

/** The board's camera sees the toy where tools/hothoops.html draws it, as its #numbers view prints, in pixels of its #phone view. */
class HoopsCameraTest {
    private fun at(x: Number, y: Number, z: Number) = Aloft(x.toFloat(), y.toFloat(), z.toFloat())

    private fun assertSeen(expected: Offset, at: Aloft) = HoopsCamera.see(at).let { seen ->
        assertEquals("$at", expected.x, seen.x, 0.5f)
        assertEquals("$at", expected.y, seen.y, 0.5f)
    }

    @Test
    fun theRimTheCupsAndTheTrayCornersAreSeenWhereThePicturesHaveThem() {
        val cup = Hoops.CUP_HIGH.toFloat()

        assertSeen(Offset(360f, 451.48f), at(0, -RIM_Y, RIM_Z))
        assertSeen(Offset(360f, 970.54f), at(0, -Hoops.HINGE - Hoops.CUP_OUT, cup))
        assertSeen(Offset(360f, 366.82f), at(0, Hoops.HINGE + Hoops.CUP_OUT, cup))
        assertSeen(Offset(171.93f, 947.52f), at(-HALF_WIDE + WALL, -HALF_LONG + WALL, TRAY_LOW))
        assertSeen(Offset(531.37f, 832.47f), at(HALF_WIDE - WALL, -TRAY_END, Hoops.floor(TRAY_END.toDouble())))
    }
}
