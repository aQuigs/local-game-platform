package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dartboard
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.FingerSpot
import com.sqftware.gamenight.table.FingerSpots
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FingerSpotsTest {
    @get:Rule
    val compose = createComposeRule()

    private val pile = PileId("fingers")
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val played = mutableListOf<Move>()
    private var down by mutableStateOf(emptySet<Seat>())

    /** The table of [here], whose host takes every finger that is put down or let go. */
    private fun show(here: Seat, seats: List<Seat>, under: Piece? = null) = compose.show {
        val spots = FingerSpots(seats.zip(listOf(Dye.YELLOW, Dye.BLUE)) { seat, dye -> FingerSpot(seat, seat in down, dye.takeIf { under == null }, y = if (under != null) 500 else if (dye == Dye.YELLOW) 740 else 260) })
        val view = TableView(listOf(PileView(pile, "Fingers", PileLayout.STACK, listOfNotNull(under, spots), kind = PieceKind.FINGER_SPOTS)))
        val moves = if (here in seats) listOf(Move.Touch(pile, seats.indexOf(here), isDown = here !in down)) else emptyList()

        GameTable(
            TableUi(view, listOf(ann, bea).map { SeatUi(it, if (it == ann) "Ann" else "Bea", toAct = it == here, here = it == here) }, mapOf(here to moves)),
            onMove = { seat, move ->
                played += move
                down = if ((move as Move.Touch).isDown) down + seat else down - seat
            },
        )
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) = compose.onNodeWithTag(pileTag(pile)).performTouchInput(block)

    /** A point of the board, in its own thousandths. */
    private fun TouchInjectionScope.at(x: Int, y: Int) = Offset(x.toFloat(), y.toFloat()) * (width / FingerSpots.WIDE.toFloat())

    @Test
    fun aFingerIsDownWhileItIsOnItsSpot() {
        show(ann, listOf(ann, bea))

        touch { down(at(500, 260)) }
        compose.waitForIdle()
        assertEquals(emptyList<Move>(), played)

        touch {
            up()
            down(at(500, 740))
            moveTo(at(540, 760))
        }
        compose.waitForIdle()
        assertEquals(listOf(Move.Touch(pile, 0)), played)

        touch { moveTo(at(800, 740)) }
        compose.waitForIdle()
        assertEquals(listOf(Move.Touch(pile, 0), Move.Touch(pile, 0, isDown = false)), played)
        touch { up() }
    }

    @Test
    fun onesOwnSpotIsTheNearerOfTwo() {
        show(bea, listOf(ann, bea))

        touch {
            down(at(500, 740))
            up()
        }
        compose.waitForIdle()
        assertEquals(Move.Touch(pile, 1), played.first())
    }

    @Test
    fun whoeverHasNoSpotTouchesNothing() {
        show(bea, listOf(ann), Dartboard())

        touch {
            down(at(500, 500))
            up()
        }
        compose.waitForIdle()
        assertEquals(emptyList<Move>(), played)
    }
}
