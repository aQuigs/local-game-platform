package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DominoTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val start = PileId("start")
    private val left = PileId("left")
    private val right = PileId("right")
    private val boneyard = PileId("boneyard")
    private val played = mutableListOf<Move>()

    private fun playing(position: Int, to: PileId) = Move.Play(hand, listOf(position), to)

    private fun show(toLeft: List<Domino>, toRight: List<Domino>, vararg moves: Move, first: List<Domino> = listOf(Domino(6, 6))) {
        fun pile(id: PileId, layout: PileLayout, tiles: List<Domino?>, label: String = "", place: PilePlace = PilePlace.AtSeat) = PileView(id, label, layout, tiles, place, kind = PieceKind.DOMINO)

        val view = TableView(
            listOf(
                pile(hand, PileLayout.SPREAD, listOf(Domino(6, 5), Domino(2, 1)), "Hand"),
                pile(PileId("hand", Seat(1)), PileLayout.SPREAD, List(7) { null }, "Hand"),
                pile(start, PileLayout.STACK, first),
                pile(left, PileLayout.CHAIN, toLeft, place = PilePlace.Around(start, Direction.LEFT)),
                pile(right, PileLayout.CHAIN, toRight, place = PilePlace.Around(start, Direction.RIGHT)),
                pile(boneyard, PileLayout.STACK, List(14) { null }, "Boneyard"),
            ),
        )
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false))

        compose.show { GameTable(TableUi(view, seats, mapOf(ann to moves.toList())), onMove = { _, move -> played += move }) }
    }

    private fun tile(pile: PileId, position: Int) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true)

    private fun middle(pile: PileId, position: Int = 0) = tile(pile, position).fetchSemanticsNode().boundsInRoot.center

    @Test
    fun aTileThatFitsBothEndsGoesToTheOneThatIsTouchedByAnyOfItsTiles() {
        val long = generateSequence(Domino(6, 5)) { Domino(it.second, 11 - it.second) }.take(8).toList()
        show(toLeft = listOf(Domino(6, 4)), toRight = long, playing(0, left), playing(0, right))

        compose.onNodeWithText("Pick a tile").assertIsDisplayed()
        tile(hand, 0).performClick()
        compose.onNodeWithText("Tap where it goes").assertIsDisplayed()
        tile(left, 0).performClick()
        tile(right, 2).performClick()
        tile(right, 7).performClick()

        assertEquals(listOf(playing(0, left), playing(0, right), playing(0, right)), played)
    }

    @Test
    fun theFirstTileOnASideGoesToItsPlaceThere() {
        show(toLeft = emptyList(), toRight = listOf(Domino(6, 4)), playing(0, left), playing(0, right))

        tile(hand, 0).performClick()
        compose.onNodeWithTag(pileTag(left)).performClick()

        assertEquals(listOf(playing(0, left)), played)
    }

    @Test
    fun aTileIsDraggedToTheEndWhereItGoes() {
        show(toLeft = listOf(Domino(6, 3)), toRight = listOf(Domino(6, 4), Domino(4, 1)), playing(0, left), playing(0, right))

        compose.drag(middle(hand), middle(right, 1))
        assertEquals(listOf(playing(0, right)), played)
    }

    @Test
    fun aTileIsDraggedToTheOtherEnd() {
        show(toLeft = listOf(Domino(6, 3)), toRight = listOf(Domino(6, 4), Domino(4, 1)), playing(0, left), playing(0, right))

        compose.drag(middle(hand), middle(left))
        assertEquals(listOf(playing(0, left)), played)
    }

    @Test
    fun theFirstTileIsDraggedToItsPlace() {
        show(toLeft = emptyList(), toRight = emptyList(), playing(0, start), first = emptyList())

        compose.drag(middle(hand), compose.onNodeWithTag(pileTag(start)).fetchSemanticsNode().boundsInRoot.center)
        assertEquals(listOf(playing(0, start)), played)
    }

    @Test
    fun everyTileIsReadOut() {
        show(toLeft = listOf(Domino(6, 3)), toRight = listOf(Domino(6, 4), Domino(4, 1)), playing(0, left))

        for (words in listOf("Domino with 6 and 6", "Domino with 6 and 3", "Domino with 2 and 1", "Boneyard, 14 dominoes")) {
            compose.onNodeWithContentDescription(words, substring = true).assertExists(words)
        }
        // Each by itself, since a side that was read out as one thing would lie over all of the other
        compose.onNodeWithContentDescription("Domino with 4 and 1").assertContentDescriptionEquals("Domino with 4 and 1")
    }

    @Test
    fun aLineGoesToTheRightAndADoubleLiesAcrossIt() {
        show(toLeft = emptyList(), toRight = listOf(Domino(6, 4), Domino(4, 4)))

        fun bounds(pile: PileId, position: Int) = tile(pile, position).fetchSemanticsNode().boundsInRoot
        val (first, along, across) = listOf(bounds(start, 0), bounds(right, 0), bounds(right, 1))

        assertTrue("$first $along $across", first.right <= along.left && along.right <= across.left)
        assertTrue("$along", along.width > along.height)
        assertTrue("$across", across.height > across.width)
    }
}
