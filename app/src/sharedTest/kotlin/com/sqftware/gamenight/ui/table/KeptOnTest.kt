package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeptOnTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val button = PileId("button")
    private val coin = PileId("coin")
    private val played = mutableListOf<Move>()
    private var isDown by mutableStateOf(false)
    private var isPaused by mutableStateOf(false)
    private var above by mutableStateOf(0.dp)

    /** A board with a [button] for a finger to be kept on, over a [coin] to point at. */
    private fun show() = compose.show {
        fun token(id: PileId, row: Int, picture: Int) = PileView(id, id.name, PileLayout.STACK, listOf(Token(TokenSheet.DOOMEDTOKENS.picture(picture), id.name)), PilePlace.Cell(0, row, shade = Shade.BARE), kind = PieceKind.TOKEN)
        val view = TableView(listOf(token(button, 0, 25), token(coin, 1, 2)))
        val moves = if (isPaused) emptyList() else listOf(Move.Touch(button, 0, isDown = !isDown), Move.PointAt(coin, 0))

        Column {
            Spacer(Modifier.height(above))
            GameTable(
                TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to moves)),
                onMove = { _, move ->
                    played += move
                    if (move is Move.Touch) isDown = move.isDown
                },
            )
        }
    }

    private fun on(pile: PileId) = compose.onNodeWithTag(pileTag(pile), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        compose.onRoot().performTouchInput(block)
        compose.waitForIdle()
    }

    @Test
    fun aFingerKeptOnAPileLeavesTheOthersToPlay() {
        show()
        val (kept, other) = on(button) to on(coin)

        touch { down(0, kept) }
        assertEquals(listOf(Move.Touch(button, 0)), played)

        touch {
            down(1, other)
            up(1)
        }
        assertEquals(listOf(Move.Touch(button, 0), Move.PointAt(coin, 0)), played)

        touch { up(0) }
        assertEquals(Move.Touch(button, 0, isDown = false), played.last())
    }

    @Test
    fun aFingerThatSlidesOffHasLetGo() {
        show()
        val kept = on(button)

        touch {
            down(kept)
            moveBy(Offset(5f, 5f))
        }
        assertEquals(1, played.size)

        touch { moveTo(Offset(kept.x, height - 1f)) }
        assertEquals(Move.Touch(button, 0, isDown = false), played.last())
        touch { up() }
        assertEquals(2, played.size)
    }

    @Test
    fun aFingerStaysWhereItIsAsTheBoardMovesUnderIt() {
        show()
        val kept = on(button)
        touch { down(kept) }

        above = 150.dp
        compose.waitForIdle()
        assertTrue("the board has not moved", on(button).y > kept.y + 100)
        touch { moveBy(Offset(2f, 2f)) }

        assertEquals(listOf(Move.Touch(button, 0)), played)
        touch { up() }
        assertEquals(2, played.size)
    }

    @Test
    fun aFingerThatStaysThroughAPauseIsStillThere() {
        show()
        val kept = on(button)
        touch { down(kept) }

        isPaused = true
        compose.waitForIdle()
        isPaused = false
        compose.waitForIdle()

        assertEquals(listOf(Move.Touch(button, 0)), played)
        touch { up() }
        assertEquals(2, played.size)
    }

    @Test
    fun aFingerPutThereInAPauseIsHeardOnceItIsOver() {
        show()
        val kept = on(button)
        touch { down(kept) }
        isPaused = true
        compose.waitForIdle()
        touch {
            up()
            down(kept)
        }
        assertEquals("while it is paused", 1, played.size)

        // The host asks for every finger again
        isDown = false
        isPaused = false
        compose.waitForIdle()
        assertEquals(List(2) { Move.Touch(button, 0) }, played)
    }
}
