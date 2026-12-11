package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.NumberTile
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TileColor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A rack of tiles, two sets and a place for another. */
@RunWith(AndroidJUnit4::class)
class TileTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val run = PileId("set1")
    private val group = PileId("set2")
    private val spare = PileId("set3")
    private val played = mutableListOf<Move>()

    private val plays = listOf(Move.Play(hand, listOf(0), run), Move.Play(hand, listOf(0, 1, 2), spare, most = 3), Move.Play(run, listOf(0, 1, 2), spare, most = 2))

    private fun show(moves: List<Move>) {
        fun pile(id: PileId, vararg tiles: NumberTile, layout: PileLayout = PileLayout.JOINED) = PileView(id, "Set", layout, tiles.toList(), kind = PieceKind.NUMBER_TILE)

        val view = TableView(
            listOf(
                pile(hand, NumberTile(TileColor.RED, 4), NumberTile(TileColor.BLUE, 8), NumberTile(TileColor.BLACK, 11), layout = PileLayout.SPREAD),
                pile(run, *Array(3) { NumberTile(TileColor.RED, it + 1) }),
                pile(group, *Array(3) { NumberTile(TileColor.entries[it], 9) }),
                pile(spare),
            ),
        )
        val seats = listOf(SeatUi(ann, "Ann", toAct = moves.isNotEmpty(), here = true), SeatUi(Seat(1), "Bea", toAct = moves.isEmpty(), here = false))

        compose.show { GameTable(TableUi(view, seats, mapOf(ann to moves)), onMove = { _, move -> played += move }) }
    }

    private fun onTile(pile: PileId, position: Int) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true)

    private fun middle(pile: PileId, position: Int) = onTile(pile, position).fetchSemanticsNode().boundsInRoot.center

    @Test
    fun aTileIsPickedAndASetTouchedToLayItThere() {
        show(plays)

        onTile(hand, 0).performClick()
        compose.onNodeWithTag(pileTag(run)).performClick()
        assertEquals(listOf(Move.Play(hand, listOf(0), run)), played)
    }

    @Test
    fun aTileIsDraggedToTheEndOfASet() {
        show(plays)

        compose.drag(middle(hand, 0), middle(run, 2) + Offset(onTile(run, 2).fetchSemanticsNode().size.width * 0.8f, 0f))
        assertEquals(listOf(Move.Play(hand, listOf(0), run)), played)
    }

    @Test
    fun aTileIsDroppedWhereTheFingerIsLifted() {
        show(plays)
        val (start, end) = middle(hand, 0) to middle(run, 2)

        compose.onRoot().performTouchInput { down(start) }
        compose.onRoot().performTouchInput { moveTo((start + end) / 2f) }
        compose.onRoot().performTouchInput {
            updatePointerTo(0, end)
            up()
        }
        assertEquals(listOf(Move.Play(hand, listOf(0), run)), played)
    }

    @Test
    fun aTileDraggedToTheBareTableStartsASet() {
        show(plays)

        compose.drag(middle(run, 0), middle(run, 0) - Offset(0f, onTile(run, 0).fetchSemanticsNode().size.height * 1.2f))
        assertEquals(listOf(Move.Play(run, listOf(0), spare, most = 2)), played)
    }

    @Test
    fun aTileDraggedToASetItCannotJoinStaysAndIsNotLeftPicked() {
        show(plays)

        compose.drag(middle(hand, 0), middle(group, 1))
        assertEquals(emptyList<Move>(), played)
        onTile(hand, 0).assertIsOff()
    }

    @Test
    fun aDragIsOnlyOfWhatIsDraggedWhateverElseIsPicked() {
        val lay = Move.Play(hand, listOf(0, 1, 2), spare, most = 3)
        show(listOf(lay, Move.Play(run, listOf(2), hand), Move.Play(run, listOf(2), spare)))

        onTile(run, 2).performClick()
        compose.drag(middle(hand, 0), middle(hand, 2) + Offset(5f, 0f))
        assertEquals(emptyList<Move>(), played)

        onTile(run, 2).performClick()
        compose.drag(middle(hand, 0), middle(group, 1) + Offset(0f, onTile(group, 1).fetchSemanticsNode().size.height * 1.5f))
        assertEquals(listOf(lay.copy(positions = listOf(0))), played)
    }

    @Test
    fun tilesAreMovedAboutARackWhoeverIsToPlay() {
        show(emptyList())
        val before = (0..2).map { middle(hand, it).x }

        compose.drag(middle(hand, 0), middle(hand, 2) + Offset(5f, 0f))
        assertEquals(before, listOf(1, 2, 0).map { middle(hand, it).x })
    }
}
