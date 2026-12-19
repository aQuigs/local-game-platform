package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HoopsTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val id = PileId("board")
    private val pull = Move.Pull(id)
    private val played = mutableListOf<Pair<Seat, Move.Pull>>()

    /** With a ball on each lever, seen from [here]'s end. */
    private fun show(offered: Move.Pull?, here: Seat = ann) = compose.show {
        val loaded = listOf(Hoops.Ball(0, -353, 99, Hoops.BallState.CUP), Hoops.Ball(0, 353, 99, Hoops.BallState.CUP))
        val view = TableView(listOf(PileView(id, "Board", PileLayout.STACK, listOf(Hoops(loaded)), kind = PieceKind.HOOPS)), holdsTaps = false)
        val seats = listOf(ann to "Ann", bob to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == here && offered != null, here = seat == here) }

        GameTable(TableUi(view, seats, offered?.let { mapOf(here to listOf(it)) }.orEmpty()), onMove = { seat, move -> played += seat to move as Move.Pull })
    }

    private fun drag(move: Move.Pull) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        val (from, to) = pulledFor(move, width.toFloat())

        down(from)
        moveTo(to)
        up()
    }

    @Test
    fun aLeverDrawnDownAndAsideShootsAsHardAndAsFarAsideAsItWasPulled() {
        show(pull)
        drag(Move.Pull(id, turn = -80, far = 600))

        val (seat, move) = played.single()
        assertEquals(ann, seat)
        assertEquals("$move", 600f, move.far.toFloat(), 15f)
        assertEquals("$move", -80f, move.turn.toFloat(), 5f)
    }

    @Test
    fun aLeverDrawnStraightDownFromOffItsMiddleShootsStraight() {
        show(pull)
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            val (from, to) = pulledFor(Move.Pull(id, far = 600), width.toFloat())
            val off = Offset(width * 0.02f, 0f)

            down(from + off)
            moveTo(to + off)
            up()
        }

        val move = played.single().second
        assertEquals(0, move.turn)
        assertEquals("$move", 600f, move.far.toFloat(), 15f)
    }

    // The cup, a little below the pivot, follows the finger: a fifth as far aside as down turns it about nine degrees
    @Test
    fun aLeverDrawnDownAndToTheLeftTurnsClockwiseAsItsCupFollowsTheFinger() {
        show(pull)
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            val (from, to) = pulledFor(Move.Pull(id, far = 600), width.toFloat())

            down(from)
            moveTo(to - Offset(0.2f * (to.y - from.y), 0f))
            up()
        }

        val move = played.single().second
        assertTrue("$move", move.turn in 75..105)
    }

    @Test
    fun aLeverTurnsNoFartherThanItSwivelsAndIsPressedNoFartherThanAllTheWay() {
        show(pull)
        drag(Move.Pull(id, turn = 400, far = 1500))

        val move = played.single().second
        assertEquals(150, move.turn)
        assertEquals(1000, move.far)
    }

    @Test
    fun aLeverBarelyPressedLetsGoWithoutAShot() {
        show(pull)
        drag(Move.Pull(id, far = 40))

        assertEquals(emptyList<Pair<Seat, Move.Pull>>(), played)
    }

    @Test
    fun theSecondSeatPullsItsOwnLeverFromItsOwnEnd() {
        show(pull, here = bob)
        drag(Move.Pull(id, turn = 50, far = 500))

        val (seat, move) = played.single()
        assertEquals(bob, seat)
        assertEquals("$move", 500f, move.far.toFloat(), 15f)
        assertEquals("$move", 50f, move.turn.toFloat(), 5f)
    }

    @Test
    fun aSeatNotOfferedThePullCannotGrabItsLever() {
        show(null)
        drag(Move.Pull(id, far = 600))

        assertEquals(emptyList<Pair<Seat, Move.Pull>>(), played)
    }
}
