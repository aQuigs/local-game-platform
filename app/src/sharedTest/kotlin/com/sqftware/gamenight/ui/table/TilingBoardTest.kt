package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Polyomino.I5
import com.sqftware.gamenight.table.Polyomino.L4
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TileSet
import com.sqftware.gamenight.table.Tiling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TilingBoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val id = PileId("board")
    private val lay = Move.Lay(id, 0, listOf(L4, I5))
    private val played = mutableListOf<Move>()

    private var tiling by mutableStateOf(Tiling(20, listOf(TileSet(Dye.BLUE, ann, listOf(L4, I5)), TileSet(Dye.YELLOW, bob, listOf(I5))), turn = 0))
    private var offered by mutableStateOf(listOf<Move>(lay))

    private fun show() = compose.show {
        val view = TableView(listOf(PileView(id, "Board", PileLayout.STACK, listOf(tiling), kind = PieceKind.TILING)), holdsTaps = false, hidesMoves = true, ask = if (offered.isEmpty()) "" else "Lay a piece")
        val seats = listOf(ann to "Ann", bob to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == ann && offered.isNotEmpty(), here = seat == ann) }

        GameTable(TableUi(view, seats, mapOf(ann to offered)), onMove = { _, move -> played += move })
    }

    /** Touches the board, whose [TilingPlan] has the tray of [near] under Ann's hand. */
    private fun touch(near: Int = 0, block: TouchInjectionScope.(TilingPlan) -> Unit) {
        compose.onNodeWithTag(pileTag(id)).performTouchInput { block(TilingPlan(tiling, near, home = 0, Size(width.toFloat(), height.toFloat()), this)) }
        compose.waitForIdle()
    }

    private fun TilingPlan.inTray(set: Int) = trays[set].run { corner(tiling.sets[set].left.first()) + Offset(unit, unit) / 2f }

    private fun TilingPlan.middleOf(x: Int, y: Int) = grid.corner(x, y) + Offset(grid.unit, grid.unit) / 2f

    /** Where what is held would go, once it is placed. */
    private fun placed(): Laid = tap("Place").let { checkNotNull((played.removeLast() as Move.Lay).laid) }

    private fun tap(button: String) = compose.onNodeWithText(button).performClick()

    @Test
    fun aPieceDraggedFromItsTrayIsHeldOverTheFingerUntilItIsPlaced() {
        show()
        touch {
            down(it.inTray(0))
            moveTo(it.middleOf(10, 14))
            up()
        }

        val held = placed()
        assertEquals(L4 to 0, held.shape to held.set)
        assertTrue("$held", 10 in held.x..held.x + held.columns && held.y + held.rows <= 14)
        assertEquals("a try that is refused leaves it where it is", held, placed())
    }

    @Test
    fun aTouchOfWhatIsHeldTurnsItAndOneElsewhereMovesItThere() {
        show()
        touch { click(it.inTray(0)) }
        touch { click(it.middleOf(5, 5)) }
        val held = placed()
        assertTrue("$held", held.squares.any { it.column in 4..6 && it.row in 4..6 })

        touch { click(it.middleOf(5, 5)) }
        assertEquals(held.turned(), placed())
        tap("Turn")
        tap("Flip")
        assertEquals(held.turned().turned().flipped(), placed())

        touch {
            down(it.middleOf(5, 5))
            moveBy(Offset(it.grid.unit * 4, it.grid.unit * 3))
            up()
        }
        assertEquals(held.turned().turned().flipped().run { copy(x = x + 4, y = y + 3) }, placed())
    }

    @Test
    fun aPieceTurnedByAnotherFingerAsItIsDraggedStaysTurnedAndWithTheFirst() {
        show()
        touch { click(it.inTray(0)) }
        touch { click(it.middleOf(5, 5)) }
        val held = placed()

        touch {
            down(0, it.middleOf(5, 5))
            moveBy(0, Offset(it.grid.unit * 4, 0f))
        }
        compose.onNodeWithText("Turn").performSemanticsAction(SemanticsActions.OnClick)
        touch {
            moveBy(0, Offset(it.grid.unit * 2, 0f))
            down(1, it.middleOf(15, 15))
            up(0)
            moveBy(1, Offset(it.grid.unit * 2, 0f))
            up(1)
        }
        assertEquals(held.turned().run { copy(x = x + 6) }, placed())
    }

    @Test
    fun aPieceTurnedAtAnEdgeComesBackToWhereItWas() {
        show()
        touch { click(it.trays[0].corner(I5) + Offset(it.trays[0].unit, it.trays[0].unit) / 2f) }
        touch { click(it.middleOf(19, 10)) }
        tap("Turn")
        val held = placed()
        assertEquals(1, held.columns)
        touch { click(it.middleOf(19, 10)) }
        val turned = listOf("Turn", "Turn", "Turn", "Turn").map { tap(it).run { placed() } }

        assertEquals("$turned", listOf(15, 19, 15, 19), turned.map { it.x })
    }

    @Test
    fun aPassIsNotOfferedBesideTurnUntilThePieceIsPutBack() {
        offered = listOf(lay, Move.Say("Pass"))
        show()
        touch { click(it.inTray(0)) }
        compose.onNodeWithText("Pass").assertDoesNotExist()

        touch { click(it.inTray(0)) }
        tap("Pass")
        assertEquals(listOf(Move.Say("Pass")), played)
    }

    @Test
    fun theTraysOfOthersLieInTurnFromTheOneNearAndStayThereAsAnotherIsLookedAt() {
        val all = tiling.copy(sets = List(4) { TileSet(Dye.BLUE, Seat(it), listOf(I5)) })
        fun across(near: Int) = TilingPlan(all, near, home = 2, Size(300f, 600f), Density(1f)).trays.withIndex().filter { it.index != near }.sortedBy { it.value.box.left }.map { it.index }

        assertEquals(listOf(3, 0, 1), across(near = 2))
        assertEquals(listOf(3, 2, 1), across(near = 0))
    }

    @Test
    fun aTouchOfWhereItCameFromPutsItBack() {
        show()
        touch { click(it.inTray(0)) }
        touch { click(it.inTray(0)) }

        compose.onNodeWithText("Place").assertDoesNotExist()
    }

    @Test
    fun aTouchOfAnotherTrayBringsItNearToBeLookedAtOnly() {
        show()
        touch { click(it.trays[1].box.center) }
        touch(near = 1) { click(it.inTray(1)) }
        compose.onNodeWithText("Place").assertDoesNotExist()

        touch(near = 1) { click(it.trays[0].box.center) }
        touch { click(it.inTray(0)) }
        assertEquals(L4, placed().shape)
    }

    @Test
    fun aPieceIsHeldThroughTheTurnsOfOthersAndPlacedOnlyInItsOwn() {
        show()
        touch { click(it.inTray(0)) }
        offered = emptyList()
        compose.onNodeWithText("Place").assertIsNotEnabled()
        compose.onNodeWithText("Lay a piece").assertDoesNotExist()

        offered = listOf(lay)
        compose.onNodeWithText("Place").assertIsEnabled()
        compose.onNodeWithText("Lay a piece").assertExists()
        tiling = tiling.laying(placed())
        compose.onNodeWithText("Place").assertDoesNotExist()
    }

    @Test
    fun aPieceIsPlacedByTalkBackToo() {
        val move = lay.with(Laid(0, L4, lie = 6, x = 12, y = 3))
        show()
        compose.makeByTouch(move)

        assertEquals(listOf<Move>(move), played)
    }
}
