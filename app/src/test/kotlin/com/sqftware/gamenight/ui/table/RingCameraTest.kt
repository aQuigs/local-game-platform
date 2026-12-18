package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The court's camera on a picture as large as a phone's. */
class RingCameraTest {
    private val ann = Seat(0)
    private val size = Size(1000f, 1700f)
    private val shot = Ring.Shot(0, -15_335, toward = 0)

    // Near the far side of the court, beyond the ring
    private val far = Ring.Marble(0, 17_000)

    private fun ring(isRolling: Boolean) = Ring(listOf(far.copy(isRolling = isRolling), Ring.Marble(0, 2_000, ann, shot, isRolling = isRolling)), ann)

    private fun CourtCamera.shows(marble: Ring.Marble) = shows(Aloft(marble.at.x.toFloat(), marble.at.y.toFloat(), 0f))

    @Test
    fun aMarbleRollingFarOffIsKeptInSightAndTheCameraStaysBackUntilTheShotIsSeen() {
        val pulled = Pulled()
        val behind = Sight(Offset(shot.at.x.toFloat(), shot.at.y.toFloat()), 0f, Aiming)

        val rolling = ring(isRolling = true).look(ann, size, pulled)

        assertFalse(CourtCamera(behind, size).shows(far))
        assertTrue(CourtCamera(rolling, size).shows(far))
        assertEquals(rolling, ring(isRolling = false).look(ann, size, pulled))
    }
}
