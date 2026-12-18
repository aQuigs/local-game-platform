package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Gravity
import com.sqftware.gamenight.platform.TestGravity
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Wording
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.cos
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
class MazeTest {
    @get:Rule
    val compose = createComposeRule()

    private val seats = listOf("Ann", "Bob", "Cat").mapIndexed { at, name -> Seat(at) to name }
    private val ann = Seat(0)
    private fun board(seat: Seat) = PileId("board", seat)
    private val tilt = Move.Tilt(board(ann))
    private val played = mutableListOf<Move.Tilt>()

    /** Ann's at the start, Bob's on its way and Cat's fallen in. */
    private fun show(here: Seat? = ann, gravity: Gravity? = null, offered: Boolean = true, ask: String = "") {
        val mazes = listOf(Maze(1500, 2180), Maze(800, 1900), Maze(570, 1850, hole = 2))

        compose.show {
            val view = TableView(mazes.mapIndexed { at, maze -> PileView(board(Seat(at)), listOf("at the start", "at 27", "fell in at 9")[at], PileLayout.STACK, listOf(maze), kind = PieceKind.MAZE) }, holdsTaps = false, ask = ask)
            val ui = TableUi(view, seats.map { (seat, name) -> SeatUi(seat, name, toAct = true, here = seat == here) }, if (offered && here != null) mapOf(here to listOf(Move.Tilt(board(here)))) else emptyMap())

            CompositionLocalProvider(LocalGravity provides gravity, LocalWording provides Wording(names = seats.map { it.second })) {
                GameTable(ui, onMove = { _, move -> played += move as Move.Tilt })
            }
        }
    }

    private fun width(seat: Seat) = compose.onNodeWithTag(pileTag(board(seat))).fetchSemanticsNode().size.width

    private fun left(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left

    private fun press(tilt: Move.Tilt) = compose.onNodeWithTag(pileTag(tilt.pile)).performTouchInput { down(pressedFor(tilt, visibleSize.toSize())) }

    private fun letGo() = compose.onNodeWithTag(pileTag(board(ann))).performTouchInput { up() }

    private fun after(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    private fun assertLastSent(aside: Int, ahead: Int) {
        val last = played.last()

        assertEquals("$played", aside.toFloat(), last.aside.toFloat(), 2f)
        assertEquals("$played", ahead.toFloat(), last.ahead.toFloat(), 2f)
    }

    @Test
    fun yourOwnBoardIsLargeUnderTheOthersEachWithHowFarItGot() {
        show()

        assertTrue(width(ann) > 2.5 * width(Seat(1)))
        compose.onNodeWithText("at the start").assertExists()
        compose.onNodeWithText("at 27").assertExists()
        compose.onNodeWithText("fell in at 9").assertExists()
    }

    @Test
    fun oneWhoseBallIsInIsToldWhoTheyWaitOn() {
        show(here = Seat(2), ask = "Waiting on {0} and {1}")

        compose.onNodeWithText("Waiting on Ann and Bob").assertExists()
        compose.onNodeWithText("Press and hold to tilt the board").assertDoesNotExist()
    }

    @Test
    fun theOthersBoardsLieInTurnFromYoursAsTheirNamesOverThemDo() {
        val others = listOf(Seat(2), ann)
        show(here = Seat(1))

        assertEquals(others, others.sortedBy { left(seatTag(it)) })
        assertEquals(others, others.sortedBy { left(pileTag(board(it))) })
    }

    @Test
    fun oneWithNoSeatSeesEveryBoardAlike() {
        show(here = null)

        val widths = (0..2).map { width(Seat(it)) }

        assertTrue("$widths", widths.max() - widths.min() <= 1)
        compose.onNodeWithText("Ann\nat the start").assertExists()
    }

    @Test
    fun aBoardPressedAndHeldTiltsTowardTheFingerAndLevelsOnceLetGo() {
        show()
        compose.onNodeWithText("Press and hold to tilt the board").assertExists()
        press(tilt.copy(aside = 600, ahead = -400))
        after(200)
        assertLastSent(600, -400)

        letGo()
        after(200)
        assertEquals(Move.Tilt(board(ann)), played.last())
    }

    @Test
    fun aPhoneTiltsTheBoardFromHowItWasHeldAsTheRoundStarted() {
        val gravity = TestGravity()
        val (seven, thirty) = listOf(7.0, 30.0).map { Math.toRadians(it) }
        gravity.up.value = Gravity.Up(0f, 0.8f, 0.6f)
        show(gravity = gravity)
        compose.onNodeWithText("Tilt your phone to roll the ball").assertExists()

        // Its right edge 7 degrees down, which is about a third of the way
        gravity.up.value = Gravity.Up(-sin(seven).toFloat(), 0.8f * cos(seven).toFloat(), 0.6f * cos(seven).toFloat())
        after(200)
        assertLastSent(349, 0)

        // Its top 30 degrees toward its player, which is past all the way
        gravity.up.value = Gravity.Up(0f, (0.8 * cos(thirty) + 0.6 * sin(thirty)).toFloat(), (0.6 * cos(thirty) - 0.8 * sin(thirty)).toFloat())
        after(200)
        assertLastSent(0, -1000)
    }

    @Test
    fun aPhoneTiltIsSentWithinAFrameOfBeingRead() {
        val gravity = TestGravity()
        val seven = Math.toRadians(7.0)
        gravity.up.value = Gravity.Up(0f, 0.8f, 0.6f)
        show(gravity = gravity)
        // Past the times the level it started at is sent again
        after(2500)

        gravity.up.value = Gravity.Up(-sin(seven).toFloat(), 0.8f * cos(seven).toFloat(), 0.6f * cos(seven).toFloat())
        after(16)
        assertLastSent(349, 0)
    }

    @Test
    fun aTiltIsSentTwiceMoreASecondApartForOneLostOnTheWayThenNoMore() {
        show()
        press(tilt.copy(aside = 1000))
        after(1500)
        assertEquals(listOf(1000, 1000), played.map { it.aside }.dropWhile { it == 0 })

        after(3000)
        assertEquals(listOf(1000, 1000, 1000), played.map { it.aside }.dropWhile { it == 0 })
    }

    @Test
    fun nothingTiltsTheBoardWhileItIsNotOffered() {
        show(offered = false)
        press(tilt.copy(aside = 1000))
        after(500)

        assertEquals(emptyList<Move.Tilt>(), played)
    }
}
