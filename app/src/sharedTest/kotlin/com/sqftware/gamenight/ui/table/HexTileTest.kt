package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Two six-sided tiles, the second lower and half a tile to the right, so that the corners of their places overlap, and an empty place to the right of that, before another tile. */
@RunWith(AndroidJUnit4::class)
class HexTileTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val upper = PileId("upper")
    private val lower = PileId("lower")
    private val empty = PileId("empty")
    private val other = PileId("other")
    private val played = mutableListOf<Move>()

    private fun moving(from: PileId) = Move.Play(from, listOf(0), empty)

    private fun show(movable: List<PileId> = listOf(upper, lower, other)) {
        fun place(id: PileId, column: Int, row: Int, vararg tiles: Token) = PileView(id, "", PileLayout.STACK, tiles.toList(), bare(column, row, 2, 4), kind = PieceKind.HEX_TILE)
        val (bee, ant) = listOf(0, 4).map { Token(TokenSheet.HIVETILES.picture(it), "Tile $it") }

        compose.show { GameTable(TableUi(TableView(listOf(place(upper, 0, 0, bee), place(lower, 1, 3, ant), place(empty, 3, 3), place(other, 5, 3, ant))), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to movable.map(::moving))), { _, move -> played += move }) }
    }

    /** So many columns and rows from the top left corner of the upper tile's place. */
    private fun at(column: Float, row: Float): Offset = compose.onNodeWithTag(pileTag(upper)).fetchSemanticsNode().run { positionInRoot + Offset(size.width * column / 2, size.height * row / 4) }

    private fun tap(at: Offset) = compose.onRoot().performTouchInput { click(at) }

    /** Either side of the edge where the two tiles meet, both within the places of both. */
    private val onUpper get() = at(1.25f, 3.25f)
    private val onLower get() = at(1.75f, 3.75f)
    private val onEmpty get() = at(4f, 5f)

    @Test
    fun aTapWherePlacesOverlapIsForTheTileThatLiesThere() {
        show()

        for ((at, tile) in listOf(onUpper to upper, onLower to lower)) {
            tap(at)
            tap(onEmpty)
            assertEquals(moving(tile), played.last())
        }
    }

    @Test
    fun aTapOnATileThatCannotMoveIsNotForTheOneBesideIt() {
        show(movable = listOf(lower, other))

        tap(onUpper)
        tap(onEmpty)

        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aDragFromWherePlacesOverlapTakesTheTileThatLiesThere() {
        show()

        compose.drag(onUpper, onEmpty)
        compose.drag(onLower, onEmpty)

        assertEquals(listOf(moving(upper), moving(lower)), played)
    }
}
