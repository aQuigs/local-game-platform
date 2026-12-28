package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.games.peggame.PegGame
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A piece as large as its place, as a ship three squares long, and a boat of two, lying under a row of six they can go to. */
@RunWith(AndroidJUnit4::class)
class ModelTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val ship = PileId("ship", ann)
    private val boat = PileId("boat", ann)
    private val squares = List(6) { PileId("$it", ann) }
    private val turn = Move.Flip(ship, ship, "Turn")
    private val plays = squares.map { Move.Play(ship, listOf(0), it) }
    private val sailing = squares.map { Move.Play(boat, listOf(0), it) }
    private val played = mutableListOf<Move>()

    private fun show() = compose.show {
        val holes = squares.mapIndexed { column, id -> PileView(id, "", PileLayout.STACK, emptyList(), PilePlace.Cell(column, 0, Shade.GRID), kind = PieceKind.MODEL) }
        val models = listOf(ship to 3, boat to 2).mapIndexed { at, (id, long) -> PileView(id, id.name, PileLayout.STACK, listOf(Token(TokenSheet.FLEET.picture(4 + 4 * at), id.name)), PilePlace.Cell(4 * at, 1, Shade.BARE, columns = long), kind = PieceKind.MODEL) }

        GameTable(TableUi(TableView(holes + models), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to plays + sailing + turn)), onMove = { _, move -> played += move })
    }

    @Test
    fun aTouchOnOneThatNothingIsPlayedFromIsForWhatItStandsInFrontOf() {
        val paper = PileId("paper")
        val touch = Move.PointAt(paper, 0)
        val prop = PileView(PileId("prop"), "", PileLayout.STACK, listOf(Token(TokenSheet.STAGEPROPS.picture(0), "Candle")), bare(44, 44, 32, 32), kind = PieceKind.MODEL)
        val view = TableView(listOf(Panel(PanelMake.TORN_PAPER).at(bare(40, 40, 40, 40), paper, "Paper"), prop), board = PrintedBoard.THEATER_RED)

        compose.show { GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to listOf(touch))), onMove = { _, move -> played += move }) }
        compose.onNodeWithContentDescription("Candle", useUnmergedTree = true).performClick()

        compose.runOnIdle { assertEquals(listOf<Move>(touch), played) }
    }

    @Test
    fun oncePutDownItGoesOnFromUnderTheFinger() {
        val lake = PileId("lake")
        val flight = flightTag(PiecePlace(lake, 0))
        fun table(isPlayed: Boolean) = TableView(listOf(ship to !isPlayed, lake to isPlayed).mapIndexed { row, (id, isThere) ->
            PileView(id, "", PileLayout.STACK, listOfNotNull(Token(TokenSheet.FLEET.picture(4), "ship").takeIf { isThere }), PilePlace.Cell(0, 5 * row, Shade.BARE, columns = 3), kind = PieceKind.MODEL)
        })
        var isPlayed by mutableStateOf(false)
        compose.show { GameTable(TableUi(table(isPlayed), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to listOf(Move.Play(ship, listOf(0), lake)).filter { !isPlayed })), onMove = { _, _ -> isPlayed = true }) }
        val (tray, there) = bounds(ship) to bounds(lake)

        compose.mainClock.autoAdvance = false
        compose.drag(tray.center, there.center)
        val ys = generateSequence { compose.mainClock.advanceTimeByFrame() }.take(40).filter { compose.shows(hasTestTag(flight)) }
            .map { compose.onNodeWithTag(flight, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y }.toList()
        assertTrue(isPlayed)
        assertFalse(ys.isEmpty())
        assertTrue("$ys of ${tray.center.y} to ${there.center.y}", ys.all { it > (tray.center.y + there.center.y) / 2 })
    }

    @Test
    fun onABoardOfPrintedSpacesAPickedOneIsMarkedAlongItsOwnEdge() {
        val set = Match.start(PegGame, players = 1, Rules.DEFAULT, seed = 1).run { checkNotNull(play(ann, snapshot(ann).moves.first(), version)) }.snapshot(ann)
        val tee = PileId("31", ann)
        compose.show { GameTable(TableUi(set.view, listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to set.moves)), onMove = { _, _ -> }) }
        val (head, left, right) = bounds(tee).deflate(2f).run { listOf(topCenter, bottomLeft, bottomRight) }
        fun seen() = compose.pixels().let { pixels -> listOf(head, left, right).map { (x, y) -> pixels[x.toInt(), y.toInt()] } }
        val before = seen()

        compose.onNodeWithTag(pileTag(tee)).performClick()
        assertEquals("Only over its head, not at the corners of its cell", listOf(true, false, false), seen().zip(before) { now, then -> now != then })
    }

    private fun bounds(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).fetchSemanticsNode().boundsInRoot

    @Test
    fun itFillsItsPlaceWhateverItsShape() {
        show()
        val (model, square) = bounds(ship) to bounds(squares[0])

        assertEquals(3f, model.width / square.width, 0.1f)
        assertEquals(1f, model.height / square.height, 0.1f)
    }

    @Test
    fun heldByItsFarEndItIsDroppedWhereItsFirstPartGoesNotUnderTheFinger() {
        show()
        val held = bounds(ship).run { Offset(right - width / 8, center.y) }
        val square = bounds(squares[0])

        compose.drag(held, held + Offset(square.width * 1.1f, -square.height))
        assertEquals(listOf(plays[1]), played)
    }

    @Test
    fun itIsDroppedWhereTheFingerLiftedThoughItWasNotSeenToGetThere() {
        show()
        val square = bounds(squares[0])
        val held = bounds(ship).run { Offset(left + width / 6, center.y) }

        // Not at once, for the table to be drawn with it picked
        compose.onRoot().performTouchInput { down(held) }
        compose.onRoot().performTouchInput { moveBy(Offset(0f, -viewConfiguration.touchSlop * 2)) }
        compose.onRoot().performTouchInput {
            updatePointerTo(0, held + Offset(square.width, -square.height))
            up()
        }
        compose.runOnIdle { assertEquals(listOf(plays[1]), played) }
    }

    @Test
    fun touchedAgainOnceItIsPickedItTurnsAndSaysSo() {
        show()

        compose.onNodeWithTag(pileTag(ship)).performClick()
        assertTrue(compose.shows("Tap it again to turn it"))
        compose.onNodeWithText("Turn").assertExists()
        compose.onNodeWithTag(pileTag(ship)).performClick()
        assertEquals(listOf<Move>(turn), played)
    }
}
