package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import kotlin.math.atan2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RingTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val id = PileId("ring")
    private val played = mutableListOf<Pair<Seat, Move.Shoot>>()
    private val rack = listOf(Ring.Marble(0, 0)) + listOf(1 to 1, 1 to -1, -1 to -1, -1 to 1).flatMap { (x, y) -> (1..3).map { Ring.Marble(x * it * 539, y * it * 539) } }

    private var ring by mutableStateOf(Ring(rack))

    private fun show(first: Ring, offered: Move.Shoot?) {
        ring = first
        compose.show { Shown(offered) }
    }

    @Composable
    private fun Shown(offered: Move.Shoot?) {
        val view = TableView(listOf(PileView(id, "13 marbles in the ring", PileLayout.STACK, listOf(ring), kind = PieceKind.RING)), holdsTaps = false)
        val seats = listOf(ann to "Ann", bob to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == ring.shooting, here = seat == ann) }

        GameTable(TableUi(view, seats, offered?.let { mapOf(ann to listOf(it)) }.orEmpty()), onMove = { seat, move -> played += seat to move as Move.Shoot })
    }

    /** From the shooter as its player sees it, or from high on the court, so far right and down in thousandths of the court's width, in so many [millis]. */
    private fun swipe(right: Float, down: Float, fromShooter: Boolean = true, millis: Long = 100) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        val from = Offset(centerX, height * if (fromShooter) ShooterDown else 0.3f)

        swipe(from, from + Offset(right, down) * (width / 1000f), durationMillis = millis)
    }

    private fun shot(): Move.Shoot {
        val (seat, move) = played.single()

        assertEquals(ann, seat)
        return move
    }

    /** The way from [from], so far around the line from the north, to the middle, as a shot is aimed. */
    private fun toward(from: Int) = (Ring.onLine(from) * -1.0).let { Move.Shoot.toward(atan2(it.x, it.y)) }

    @Test
    fun aFlickUpFromTheShooterShootsItFromTheSouthOfTheLineAtTheMiddleAsFastAsTheFingerWentUp() {
        show(Ring(rack, ann), Move.Shoot(id, from = 0))
        swipe(right = 0f, down = -300f)

        val move = shot()
        assertEquals(500, move.from)
        assertEquals(0, move.toward)
        assertEquals("$move", 3_000f, move.fast.toFloat(), 400f)
    }

    @Test
    fun aCrookedFlickVeersOffTheAimAsFarAsTheFingerIsSeenToGoOverTheCourt() {
        show(Ring(rack, ann), Move.Shoot(id, from = 0))
        swipe(right = 60f, down = -300f)

        // One in five to the right, on a court seen from 20 degrees over it, so three times as deep as it looks
        assertEquals("${shot()}", 39f, shot().toward.toFloat(), 3f)
        assertEquals("${shot()}", 3_060f, shot().fast.toFloat(), 400f)
    }

    @Test
    fun aFlickToTheLeftVeersLeftOfAnAimThatWasTurned() {
        show(Ring(rack + Ring.Marble(0, -6_000, ann), ann), Move.Shoot(id))
        swipe(right = -300f, down = 0f, fromShooter = false)
        swipe(right = 0f, down = -300f)
        swipe(right = -60f, down = -300f)

        val (straight, crooked) = played.map { it.second.toward }
        assertEquals("$played", straight - 39f, crooked.toFloat(), 3f)
    }

    @Test
    fun aFlickWhileTheCourtStillSwingsAroundToTheNextAimGoesAlongThatAim() {
        show(Ring(listOf(Ring.Marble(0, 0), Ring.Marble(0, -6_000, ann)), ann), Move.Shoot(id))
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { ring = Ring(listOf(Ring.Marble(0, 0), Ring.Marble(-6_000, 0, ann)), ann) }
        compose.mainClock.advanceTimeBy(100)
        swipe(right = 0f, down = -300f)

        assertEquals("east", 900f, shot().toward.toFloat(), 1f)
    }

    @Test
    fun draggingTheCourtTurnsTheAimTheOtherWay() {
        show(Ring(rack, ann), Move.Shoot(id, from = 0))
        swipe(right = 300f, down = 0f, fromShooter = false)
        swipe(right = 0f, down = -300f)

        assertTrue("${shot()}", shot().toward in 3_400 until 3_600)
    }

    @Test
    fun draggingTheShooterSlidesItAroundTheLineStillAimedAtTheMiddle() {
        show(Ring(rack, ann), Move.Shoot(id, from = 0))
        swipe(right = 300f, down = 0f)
        swipe(right = 0f, down = -300f)

        val move = shot()
        assertTrue("$move", checkNotNull(move.from) in 400 until 500)
        assertEquals("$move", toward(move.from!!), move.toward)
    }

    @Test
    fun aSlowDragOfTheShooterSlidesItToo() {
        show(Ring(rack, ann), Move.Shoot(id, from = 0))
        // Each step of it moves the shooter less than a thousandth of the way around
        swipe(right = 300f, down = 0f, millis = 3_000)
        swipe(right = 0f, down = -300f)

        val move = shot()
        assertTrue("$move", checkNotNull(move.from) in 400 until 500)
        // Aimed from where it is shot from, which is where it was drawn
        assertEquals("$move", toward(move.from!!), move.toward)
    }

    @Test
    fun aShotFromWhereTheShooterStoppedStartsAimedAtTheNearestMarble() {
        val near = Ring.Marble(-1_000, -2_000)
        show(Ring(listOf(near) + rack.drop(1) + Ring.Marble(0, -6_000, ann), ann), Move.Shoot(id))
        swipe(right = 0f, down = -300f)

        val move = shot()
        assertNull(move.from)
        assertEquals(Move.Shoot.toward(atan2(-1_000.0, 4_000.0)).toFloat(), move.toward.toFloat(), 2f)
    }

    @Test
    fun draggingAShooterThatCannotSlideSidewaysShootsNothing() {
        show(Ring(rack + Ring.Marble(0, -6_000, ann), ann), Move.Shoot(id))
        swipe(right = 300f, down = -40f)

        assertEquals(emptyList<Pair<Seat, Move.Shoot>>(), played)
    }

    @Test
    fun nobodyShootsWhoIsNotOffered() {
        show(Ring(rack + Ring.Marble(0, -6_000, bob), bob), null)
        swipe(right = 0f, down = -300f)

        assertEquals(emptyList<Pair<Seat, Move.Shoot>>(), played)
    }
}
