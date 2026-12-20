package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.table.Move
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

        assertFalse(behind.camera(size).shows(far))
        assertTrue(rolling.camera(size).shows(far))
        assertEquals(rolling, ring(isRolling = false).look(ann, size, pulled))
    }

    @Test
    fun aShotIsWatchedAlongTheWayItWasAimedByWhoeverMadeItAndAlongTheWayItWentByOthers() {
        val veered = Ring(listOf(Ring.Marble(0, 0, ann, shot.copy(toward = 50))), ann)

        assertEquals(0.02f, veered.look(ann, size, Pulled(), aimed = 0.02f).toward)
        assertEquals(Move.Shoot.radians(50).toFloat(), veered.look(Seat(1), size, Pulled(), aimed = 0.02f).toward)
    }

    @Test
    fun aMarbleBesideTheCameraOrBehindItIsNotInThePictureHoweverMuchOfItsEdgesCounts() {
        val camera = Sight(Offset(0f, 1.2f), 0f, Aiming).camera(size)

        for (y in listOf(-1.5f, -1.7f)) assertFalse("$y", camera.shows(Aloft(0.1f, y, 0f), clear = -0.06f))
        assertTrue(camera.shows(Aloft(0f, 1.2f, 0f), clear = -0.06f))
    }
}
