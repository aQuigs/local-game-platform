package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Dye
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
class AlleyTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val id = PileId("board")
    private val push = Move.Shoot(id, from = 0, behind = 0)
    private val played = mutableListOf<Pair<Seat, Move.Shoot>>()

    private fun show(offered: Move.Shoot?) = compose.show {
        val alley = Alley(emptyList(), listOf(Dye.RED, Dye.BLUE, Dye.RED, Dye.BLUE), listOf(120, 80))
        val view = TableView(listOf(PileView(id, "Board", PileLayout.STACK, listOf(alley), kind = PieceKind.ALLEY)), holdsTaps = false)
        val seats = listOf(ann to "Ann", bob to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = (seat == ann) == (offered != null), here = seat == ann) }

        GameTable(TableUi(view, seats, offered?.let { mapOf(ann to listOf(it)) }.orEmpty()), onMove = { seat, move -> played += seat to move as Move.Shoot })
    }

    /** A finger so far across the board and from so far along it to another, in millimeters, in so many [millis]. */
    private fun swipe(across: Float, from: Float, to: Float, millis: Long = 100) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        swipe(alleyAt(across, from) * width.toFloat(), alleyAt(across, to) * width.toFloat(), durationMillis = millis)
    }

    @Test
    fun aPushUpTheRightAlleySendsThePuckTheWayAndAsFastAsTheFingerWentFromWhereItWasLetGo() {
        show(push)
        swipe(across = -60f, from = 60f, to = 200f)
        assertEquals("not from the left alley", emptyList<Pair<Seat, Move.Shoot>>(), played)

        swipe(across = 60f, from = 60f, to = 200f)
        val (seat, move) = played.single()
        assertEquals(ann, seat)
        // 60 mm from the rib, on a foul line that a puck's middle keeps to from 16.5 mm to 109
        assertEquals("$move", 470f, checkNotNull(move.from).toFloat(), 3f)
        // Let go 200 mm from the near wall, which a puck's middle keeps to from 13.5 mm to the foul line at 262
        assertEquals("$move", 250f, checkNotNull(move.behind).toFloat(), 5f)
        assertTrue("$move", move.toward < 20 || move.toward > Move.Shoot.AROUND - 20)
        // 140 mm in a tenth of a second, of the 300 mm the board is drawn across
        assertEquals("$move", 4_667f, move.fast.toFloat(), 700f)
    }

    @Test
    fun aFingerThatReachesTheFoulLineStillHoldingThePuckSendsNothing() {
        show(push)
        swipe(across = 60f, from = 60f, to = 320f)

        assertEquals(emptyList<Pair<Seat, Move.Shoot>>(), played)
    }

    @Test
    fun aSeatNotOfferedThePushCannotPickUpAPuck() {
        show(null)
        swipe(across = 60f, from = 60f, to = 200f)

        assertEquals(emptyList<Pair<Seat, Move.Shoot>>(), played)
    }
}
