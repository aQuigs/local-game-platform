package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.games.catan.Catan
import com.sqftware.gamenight.games.catan.Phase as CatanPhase
import com.sqftware.gamenight.games.catan.Resource
import com.sqftware.gamenight.games.clue.Clue
import com.sqftware.gamenight.games.clue.ClueState
import com.sqftware.gamenight.games.clue.Deck
import com.sqftware.gamenight.games.clue.Mansion
import com.sqftware.gamenight.games.clue.Room
import com.sqftware.gamenight.games.concentration.Concentration
import com.sqftware.gamenight.games.life.Career
import com.sqftware.gamenight.games.life.Home
import com.sqftware.gamenight.games.life.Life
import com.sqftware.gamenight.games.life.LifeState
import com.sqftware.gamenight.games.life.Player as Driver
import com.sqftware.gamenight.games.life.Policy
import com.sqftware.gamenight.games.life.Salary
import com.sqftware.gamenight.games.life.Stock
import com.sqftware.gamenight.games.life.Task
import com.sqftware.gamenight.games.life.Tile
import com.sqftware.gamenight.games.monopoly.Board as Streets
import com.sqftware.gamenight.games.monopoly.Debt
import com.sqftware.gamenight.games.monopoly.Desk
import com.sqftware.gamenight.games.monopoly.DrawPile
import com.sqftware.gamenight.games.monopoly.Holding
import com.sqftware.gamenight.games.monopoly.Monopoly
import com.sqftware.gamenight.games.monopoly.MonopolyState
import com.sqftware.gamenight.games.monopoly.Phase
import com.sqftware.gamenight.games.popparade.PopParade
import com.sqftware.gamenight.games.risk.Army
import com.sqftware.gamenight.games.risk.Phase as RiskPhase
import com.sqftware.gamenight.games.risk.Reserve
import com.sqftware.gamenight.games.risk.Risk
import com.sqftware.gamenight.games.risk.RiskCard
import com.sqftware.gamenight.games.risk.RiskState
import com.sqftware.gamenight.games.risk.Route
import com.sqftware.gamenight.games.risk.Territory
import com.sqftware.gamenight.games.sorry.Sorry
import com.sqftware.gamenight.games.whosit.Question
import com.sqftware.gamenight.games.whosit.Role
import com.sqftware.gamenight.games.whosit.Whosit
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Frame as Stand
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Rider
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.touchPiece
import com.sqftware.gamenight.touchPile
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.pieces.spoken
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Checkers moved by touch on a board as wide as backgammon's, which is told only what lies in its cells and which moves are legal. */
@RunWith(AndroidJUnit4::class)
class BoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Move>()
    private var phone by mutableStateOf(DpSize(360.dp, 640.dp))
    private var allHere by mutableStateOf(false)
    private var fontScale by mutableStateOf(1f)

    private fun cell(column: Int, row: Int) = PileId("$column,$row")

    private fun pile(column: Int, row: Int, checkers: Int) =
        PileView(cell(column, row), "Point $column", PileLayout.COLUMN, List(checkers) { Checker(PieceColor.WHITE) }, PilePlace.Cell(column, row, Shade.LIGHT), kind = PieceKind.CHECKER)

    private val dice = PileView(PileId("dice"), "", PileLayout.ROW, listOf(Die(1), Die(2)), kind = PieceKind.DIE)

    /** A board with a point for each number of checkers, from the far left, and the rest of it empty. */
    private fun show(moves: List<Move> = emptyList()) = compose.show {
        val seats = seats(2).map { SeatUi(it, "Player ${it.index}", toAct = it.index == 0, here = allHere || it.index == 0) }
        val piles = (0..1).flatMap { row -> (0..13).map { column -> pile(column, row, checkers = if (row == 0) column else 0) } }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
            GameTable(TableUi(TableView(piles + dice, facts = seats.map { Fact("White", seats = setOf(it.seat)) }), seats, mapOf(seats.first().seat to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp))
        }
    }

    @Test
    fun aPieceTallerThanItIsWideFillsItsCellAtEitherEndOfTheBoard() {
        val rows = 0..3
        val piles = rows.map { row -> PileView(cell(0, row), "", PileLayout.STACK, listOf(Portrait(Person.entries[row])), PilePlace.Cell(0, row, Shade.RED_TRAY), kind = PieceKind.PORTRAIT) }
        compose.show { GameTable(TableUi(TableView(piles), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), emptyMap()), onMove = { _, _ -> }) }

        for (row in rows) {
            val inIt = compose.onNodeWithTag(pieceTag(cell(0, row), 0), useUnmergedTree = true).getUnclippedBoundsInRoot()

            assertEquals("row $row", onCell(0, row).getUnclippedBoundsInRoot().top.value, inIt.top.value, 1f)
        }
    }

    @Test
    fun aTrayAcrossTheTableIsSeenOverTheBoardOnASmallPhone() {
        val mine = List(25) { PileView(cell(it % 5, it / 5), "", PileLayout.STACK, listOf(Portrait(Person.ALEX, Stand.RED)), PilePlace.Cell(it % 5, it / 5, Shade.RED_TRAY), kind = PieceKind.PORTRAIT) }
        val seats = seats(2).map { SeatUi(it, "Player ${it.index}", toAct = it.index == 0, here = it.index == 0) }
        val card = PileView(PileId("card", Seat(1)), "", PileLayout.STACK, listOf(null), kind = PieceKind.PORTRAIT)
        val theirs = PileView(PileId("tray", Seat(1)), "9 flipped down", PileLayout.ROW, List(24) { Portrait(person = null, Stand.BLUE, isUp = it > 8) }, kind = PieceKind.TRAY)

        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
                GameTable(TableUi(TableView(mine + card + theirs, Notice("Ask"), seats.map { Fact("Faces up", "15", setOf(it.seat)) }), seats, emptyMap()), onMove = { _, _ -> }, Modifier.padding(8.dp))
            }
        }

        val tray = compose.onNodeWithContentDescription("9 flipped down").getUnclippedBoundsInRoot()
        val corner = onCell(0, 0).getUnclippedBoundsInRoot()

        assertTrue("$tray is too low to make out", tray.bottom - tray.top >= 48.dp)
        assertTrue("$tray is over $corner", tray.bottom <= corner.top)
        assertTrue("$corner is too narrow to touch", corner.right - corner.left >= 44.dp)

        // As in a split screen, which has no height for it
        phone = DpSize(400.dp, 250.dp)
        onCell(0, 0).assertExists()
    }

    private fun onCell(column: Int, row: Int) = compose.onNodeWithTag(pileTag(cell(column, row)))

    @Test
    fun aTouchAnywhereInACellPicksItsTopPieceAndOneOnAnotherMovesItThere() {
        val moves = listOf(2, 4).map { Move.Play(cell(3, 0), listOf(2), cell(it, 1)) }
        show(moves)

        onCell(3, 0).performTouchInput { click(bottomCenter) }
        compose.onNodeWithTag(pieceTag(cell(3, 0), 2)).assertIsOn()

        onCell(4, 1).performClick()
        assertEquals(listOf(moves.last()), played)
    }

    private fun drag(from: Pair<Int, Int>, to: Pair<Int, Int>) = compose.drag(onCell(from.first, from.second).bounds().center, onCell(to.first, to.second).bounds().center)

    private fun SemanticsNodeInteraction.bounds() = fetchSemanticsNode().boundsInRoot

    @Test
    fun aPieceDraggedToAnotherCellMovesThere() {
        val moves = listOf(2, 4).map { Move.Play(cell(3, 0), listOf(2), cell(it, 1)) }
        show(moves)

        drag(3 to 0, 4 to 1)
        assertEquals(listOf(moves.last()), played)
    }

    @Test
    fun aPieceDraggedToWhereItCannotGoOrThatCannotMoveStaysWhereItWas() {
        show(listOf(Move.Play(cell(3, 0), listOf(2), cell(4, 1))))
        fun top(column: Int) = compose.onNodeWithTag(pieceTag(cell(column, 0), column - 1), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val before = listOf(5, 9).map(::top)

        drag(3 to 0, 9 to 1)
        drag(5 to 0, 4 to 1)
        drag(9 to 0, 3 to 1)
        assertEquals(emptyList<Move>(), played)
        assertEquals(before, listOf(5, 9).map(::top))
    }

    @Test
    fun aPieceDraggedToWhereItCannotGoIsNotLeftPicked() {
        show(listOf(3, 5).map { Move.Play(cell(it, 0), listOf(it - 1), cell(4, 1)) })

        drag(3 to 0, 9 to 1)
        compose.onNodeWithTag(pieceTag(cell(3, 0), 2)).assertIsOff()
    }

    @Test
    fun aPieceDraggedWhileAnotherIsPickedSwapsWithWhereItIsDropped() {
        val (a, b, c) = (0..2).map { pile(it, 0, checkers = 1) }
        val swaps = listOf(a to b, a to c, b to c).map { (one, other) -> Move.Swap(one.id, 0, other.id, 0) }
        compose.show { GameTable(TableUi(TableView(listOf(a, b, c)), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to swaps)), onMove = { _, made -> played += made }) }

        onCell(0, 0).performClick()
        drag(1 to 0, 2 to 0)
        assertEquals(listOf<Move>(swaps.last()), played)
    }

    @Test
    fun aCardDraggedOffASquaredUpPileOnABoardGoesWithTheFinger() {
        val stack = PileView(cell(0, 0), "", PileLayout.STACK, cards("3C 4D 5H"), PilePlace.Cell(0, 0, Shade.BARE))
        val space = PileView(cell(4, 4), "", PileLayout.STACK, emptyList(), PilePlace.Cell(4, 4, Shade.BARE))
        compose.show { GameTable(TableUi(TableView(listOf(stack, space)), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to listOf(Move.Play(stack.id, listOf(2), space.id)))), onMove = { _, _ -> }) }
        fun top() = compose.onNodeWithTag(pieceTag(stack.id, 2), useUnmergedTree = true).bounds().left
        val start = onCell(0, 0).bounds().center
        val before = top()

        compose.onRoot().performTouchInput { down(start) }
        for (step in 1..2) compose.onRoot().performTouchInput { moveTo(start + Offset(50f * step, 0f)) }
        compose.waitForIdle()
        val dragged = top()
        compose.onRoot().performTouchInput { up() }

        assertEquals(before + 100f, dragged, 2f)
    }

    /** So many cards spread in a cell with room for three, of which all but the last can go to a space under it. */
    private fun showSpread(count: Int): List<Move> {
        val spread = PileView(cell(0, 0), "", PileLayout.SPREAD, cards("3C 4D 5H 6S 7C 8D 9H 10S JC QD").take(count), PilePlace.Cell(0, 0, Shade.BARE, columns = 3))
        val space = PileView(cell(0, 1), "", PileLayout.STACK, emptyList(), PilePlace.Cell(0, 1, Shade.BARE))
        val moves = (0..<count - 1).map { Move.Play(spread.id, listOf(it), space.id) }
        shown = TableUi(TableView(listOf(spread, space)), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves))
        compose.waitForIdle()

        return moves
    }

    private var shown by mutableStateOf<TableUi?>(null)

    private fun showTables() = compose.show { shown?.let { GameTable(it, onMove = { _, made -> played += made }) } }

    private fun onCard(position: Int) = compose.onNodeWithTag(pieceTag(cell(0, 0), position), useUnmergedTree = true)

    /** The middle of what the next card leaves in sight of this one. */
    private fun inSight(position: Int) = onCard(position).bounds().let { Offset((it.left + onCard(position + 1).bounds().left) / 2, it.center.y) }

    @Test
    fun moreCardsThanFitInACellLieOnEachOtherAndAreAsWideAsAFew() {
        showTables()
        showSpread(3)
        val few = onCard(0).bounds()
        assertTrue("$few is over the next", few.right <= onCard(1).bounds().left)

        showSpread(10)
        val (spread, all) = onCell(0, 0).bounds() to (0..9).map { onCard(it).bounds() }
        all.forEach { assertEquals(few.width, it.width, 1f) }
        assertTrue("$all is not all in $spread", all.first().left >= spread.left && all.last().right <= spread.right)
        val shown = all.zipWithNext { one, next -> next.left - one.left }
        assertEquals("as much of each shows", shown.min(), shown.max(), 1f)
    }

    @Test
    fun eachOfTheCardsOnEachOtherInACellIsPickedAndDraggedByWhatShowsOfIt() {
        showTables()
        val moves = showSpread(10)

        compose.onRoot().performTouchInput { click(inSight(8)) }
        onCard(8).assertIsOn()
        compose.onRoot().performTouchInput { click(inSight(4)) }
        onCard(4).assertIsOn()
        onCell(0, 1).performClick()

        compose.drag(inSight(2), onCell(0, 1).bounds().center)
        assertEquals(listOf(moves[4], moves[2]), played)
    }

    @Test
    fun aTouchOnACardInACellThatCannotBePlayedIsNotForAnotherOfThem() {
        showTables()
        showSpread(3)

        onCard(2).performTouchInput { click(center) }
        for (position in 0..1) onCard(position).assertIsOff()
        compose.drag(onCard(2).bounds().center, onCell(0, 1).bounds().center)
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aTouchInACellThatNothingCanBeDoneWithIsNotForTheOneBesideIt() {
        show(listOf(2, 4).map { Move.Play(cell(3, 0), listOf(2), cell(it, 1)) })
        onCell(3, 0).performClick()

        for (column in listOf(1, 3, 5)) {
            onCell(column, 1).performTouchInput { click(center) }
        }
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aCellIsReadOutWithHowManyPiecesItHolds() {
        show()

        onCell(5, 0).assertContentDescriptionContains("Point 5, 5 checkers")
    }

    @Test
    fun aTouchAnywhereInAColumnOfAnUprightBoardDropsAPieceThereOntoThoseBelow() {
        val seat = Seat(0)
        val discs = PileView(PileId("discs", seat), "", PileLayout.STACK, List(9) { Checker(PieceColor.RED) }, kind = PieceKind.CHECKER)
        val columns = (0..6).map { PileView(cell(it, 0), "Column $it", PileLayout.COLUMN, List(it) { Checker(PieceColor.RED) }, PilePlace.Cell(it, 0, Shade.HOLES, rows = 6), kind = PieceKind.CHECKER) }
        val moves = (0..5).map { Move.Play(discs.id, listOf(8), cell(it, 0)) }

        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
                GameTable(TableUi(TableView(columns + discs), seats(2).map { SeatUi(it, "", toAct = it == seat, here = it == seat) }, mapOf(seat to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp))
            }
        }

        for (column in listOf(0, 5)) {
            onCell(column, 0).performTouchInput { click(topCenter + Offset(0f, 5f)) }
        }
        assertEquals(listOf(moves[0], moves[5]), played)

        val column = onCell(4, 0).getUnclippedBoundsInRoot()
        val pieces = (0..3).map { compose.onNodeWithTag(pieceTag(cell(4, 0), it), useUnmergedTree = true).getUnclippedBoundsInRoot() }
        val row = column.height / 6
        pieces.forEachIndexed { index, piece -> assertTrue("$index at $piece, in $column", piece.top > column.bottom - row * (index + 1) && piece.bottom < column.bottom - row * index) }
    }

    /** A slanted board with a tower of so many blocks in each of these cells, the lowest of which may be [tall]. */
    private fun showSlanted(towers: Map<Pair<Int, Int>, Int>, moves: List<Move> = emptyList(), tall: Boolean = false) = compose.show {
        val seat = Seat(0)
        val piles = (0..5).flatMap { row ->
            (0..4).map { PileView(cell(it, row), "Square $it $row", PileLayout.STACK, List(towers[it to row] ?: 0) { at -> Block(PieceColor.WHITE, isTall = tall && at == 0) }, PilePlace.Cell(it, row, Shade.SHEET), kind = PieceKind.BLOCK) }
        }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
            GameTable(TableUi(TableView(piles), seats(2).map { SeatUi(it, "", toAct = it == seat, here = it == seat) }, mapOf(seat to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp))
        }
    }

    private fun onBlock(column: Int, row: Int, position: Int) = compose.onNodeWithTag(pieceTag(cell(column, row), position), useUnmergedTree = true)

    @Test
    fun aSlantedBoardIsSmallerFarAwayAndItsTowersStandUp() {
        showSlanted(mapOf((2 to 3) to 3))

        val (far, near) = listOf(0, 5).map { onCell(2, it).getUnclippedBoundsInRoot() }
        assertTrue("$far, $near", far.width < near.width && far.height < near.height)

        val tops = (0..2).map { onBlock(2, 3, it).getUnclippedBoundsInRoot().top }
        assertTrue("$tops", tops[0] - tops[1] > 8.dp && tops[1] - tops[2] > 8.dp)
    }

    @Test
    fun aBlockIsReadAloudWithItsNumber() =
        assertEquals(listOf("Light block", "Tall dark block numbered 4"), listOf(Block(PieceColor.WHITE), Block(PieceColor.BLACK, isTall = true, number = 4)).map { it.spoken() })

    @Test
    fun aTallBlockRaisesWhatIsOnItByTwo() {
        showSlanted(mapOf((2 to 3) to 2), tall = true)
        val (tall, onIt) = (0..1).map { onBlock(2, 3, it).getUnclippedBoundsInRoot() }

        assertEquals((tall.width * 0.84f).value, (tall.top - onIt.top).value, 1f)
    }

    @Test
    fun aTouchOnTheTopOfATowerIsNotForWhatIsBehindIt() {
        val moves = listOf(1, 3).flatMap { column -> listOf(3, 2).map { Move.Play(cell(2, 3), listOf(0), cell(column, it)) } }
        showSlanted(mapOf((1 to 3) to 2, (2 to 3) to 1, (3 to 3) to 2), moves)

        for (column in listOf(1, 3)) {
            if (column == 1) onCell(2, 3).performClick()
            onBlock(column, 3, 1).performTouchInput { click(topCenter + Offset(0f, 5f)) }
        }
        assertEquals(listOf(moves[0], moves[2]), played)
    }

    @Test
    fun aTowerToBeMovedIsNotInTheWayOfWhereItGoes() {
        val moves = listOf(1, 2).map { Move.Play(cell(1, 3), listOf(2), cell(it, 2)) }
        showSlanted(mapOf((1 to 3) to 3), moves)
        val behind = onCell(1, 2).bounds().center

        onCell(1, 3).performClick()
        compose.onRoot().performTouchInput { click(behind) }
        assertEquals(emptyList<Move>(), played)

        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().performTouchInput { click(behind) }
        assertEquals(listOf(moves.first()), played)
    }

    @Test
    fun aSlipOverATowerIsNoDragToWhatIsBehindIt() {
        showSlanted(mapOf((1 to 3) to 3), listOf(1, 2).map { Move.Play(cell(1, 3), listOf(2), cell(it, 2)) })
        val top = onBlock(1, 3, 2).fetchSemanticsNode().boundsInRoot.center

        compose.drag(top, top + Offset(0f, onCell(1, 3).bounds().width * 0.4f))
        assertEquals(emptyList<Move>(), played)
        compose.onNodeWithTag(pieceTag(cell(1, 3), 2)).assertIsOn()
    }

    @Test
    fun thePiecesOnABoardOfSquaresAreAllOfASize() {
        // Where a square is not a whole number of anything
        phone = DpSize(392.727.dp, 800.dp)
        val men = (0..7).flatMap { row -> (0..7).map { PileView(cell(it, row), "", PileLayout.STACK, listOf(Checker(PieceColor.RED)), PilePlace.Cell(it, row, Shade.DARK), kind = PieceKind.CHECKER) } }

        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
                GameTable(TableUi(TableView(men), seats(2).map { SeatUi(it, "", toAct = false, here = it.index == 0) }, emptyMap()), onMove = { _, _ -> }, Modifier.padding(8.dp))
            }
        }

        val widths = (0..7).flatMap { row -> (0..7).map { onBlock(it, row, 0).getUnclippedBoundsInRoot().width } }
        assertTrue("$widths", widths.max() - widths.min() < 1.dp)
    }

    @Test
    fun aBlockIsDraggedToWhereItsTowerStandsInFrontOf() {
        val moves = listOf(1, 2).map { Move.Play(cell(1, 3), listOf(2), cell(it, 2)) }
        showSlanted(mapOf((1 to 3) to 3), moves)

        compose.drag(onCell(1, 3).bounds().bottomCenter - Offset(0f, 5f), onCell(1, 2).bounds().center)
        assertEquals(listOf(moves.first()), played)
    }

    @Test
    fun aTowerIsReadOutByItsCountAndItsTopBlock() {
        showSlanted(mapOf((2 to 3) to 3))

        onCell(2, 3).assertContentDescriptionEquals("Square 2 3, 3 pieces", "Light block")
    }

    @Test
    fun aCellMayTakeUpSeveralColumnsAndRows() {
        val large = PileView(cell(0, 0), "", PileLayout.STACK, emptyList(), PilePlace.Cell(0, 0, Shade.LIGHT, columns = 3, rows = 3, part = 1), kind = PieceKind.MARK)
        val small = (3..5).map { PileView(cell(it, 2), "", PileLayout.STACK, emptyList(), PilePlace.Cell(it, 2, Shade.LIGHT), kind = PieceKind.MARK) }

        compose.show { GameTable(TableUi(TableView(small + large), seats(2).map { SeatUi(it, "", toAct = false, here = it.index == 0) }, emptyMap()), onMove = { _, _ -> }) }

        val (one, three) = listOf(onCell(3, 2), onCell(0, 0)).map { it.getUnclippedBoundsInRoot() }
        assertEquals((one.width * 3).value, three.width.value, 1f)
        assertEquals(one.bottom.value, three.bottom.value, 1f)
        assertEquals(one.left.value, three.right.value, 1f)
    }

    @Test
    fun aBoardOfSquaresFitsWithWhatWasTakenBesideItAndStaysWhereItIs() {
        var taken by mutableStateOf(0)
        fun square(column: Int, row: Int) = PileView(cell(column, row), "", PileLayout.STACK, emptyList(), PilePlace.Cell(column, row, Shade.DARK), kind = PieceKind.CHECKER)

        compose.show {
            val seats = seats(2).map { SeatUi(it, "Player ${it.index}", toAct = it.index == 0, here = allHere || it.index == 0) }
            val piles = (0..7).flatMap { row -> (0..7).map { square(it, row) } } + seats.map { PileView(PileId("taken", it.seat), "", PileLayout.ROW, List(taken) { Checker(PieceColor.RED) }, kind = PieceKind.CHECKER) }
            val says = listOf(EarlyEnd.DRAW, EarlyEnd.RESIGNING).map { it.ask }

            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone) then DeviceConfigurationOverride.FontScale(fontScale)) {
                GameTable(TableUi(TableView(piles, facts = seats.map { Fact("Red", seats = setOf(it.seat)) }), seats, mapOf(seats.first().seat to if (taken == 0) says else emptyList())), onMove = { _, _ -> }, Modifier.padding(8.dp))
            }
        }

        for (held in listOf(phone, DpSize(640.dp, 360.dp), DpSize(412.dp, 915.dp))) {
            for (scale in listOf(1f, 1.3f, 2f)) {
                for (all in listOf(false, true)) {
                    phone = held
                    fontScale = scale
                    allHere = all
                    val told = "$held, text at $scale, all here: $all"

                    val corners = listOf(0, 12).map { count ->
                        taken = count
                        compose.waitForIdle()
                        onCell(0, 0).getUnclippedBoundsInRoot() to onCell(7, 7).getUnclippedBoundsInRoot()
                    }
                    val (first, last) = corners.first()

                    assertEquals(told, corners.first(), corners.last())
                    assertTrue("$told: $first to $last", first.top >= 0.dp && last.right <= held.width && last.bottom <= held.height)
                    assertTrue("$told: squares ${last.width} wide", last.width >= 32.dp)

                    // Not as it lies unturned, since a seat on the far side sees its own the right way up
                    val (far, near) = listOf(1, 0).map { compose.onNodeWithTag(pileTag(PileId("taken", Seat(it)))).fetchSemanticsNode().boundsInRoot }
                    val (top, bottom) = listOf(0, 7).map { onCell(it, it).fetchSemanticsNode().boundsInRoot }
                    assertTrue("$told: $far and $near, beside $top to $bottom", held.width > held.height || far.bottom <= top.top && near.top >= bottom.bottom)
                }
            }
        }
    }

    @Test
    fun thePackOfConcentrationFitsAFullTableAndIsLargeEnoughToTouchOnAPhoneOfTheUsualSize() {
        val match = Match.start(Concentration, 6, Rules.DEFAULT, seed = 1)
        showMatch({ match })

        // A small phone has room for the pack, but only as narrow cards
        for ((held, least) in listOf(DpSize(360.dp, 570.dp) to 12.dp, DpSize(411.dp, 820.dp) to 36.dp)) {
            for (scale in listOf(1f, 1.3f)) {
                phone = held
                fontScale = scale
                compose.waitForIdle()

                val cards = (0 until 52).map { compose.onNodeWithTag(pieceTag(Concentration.spot(it), 0), useUnmergedTree = true).getUnclippedBoundsInRoot() }
                assertTrue("$held, text at $scale: ${cards.minOf { it.width }} wide, ${cards.first()} to ${cards.last()}", cards.all { it.width >= least && it.right <= held.width && it.bottom <= held.height })
            }
        }
    }

    @Test
    fun aPrintedBoardFitsWithACardToTouchAtEachSeatAcrossFromItAndAllThatIsKnownOfThem() {
        val yeses = (Question.entries - Question.ANY).map { it.told }.sortedByDescending { it.length }.take(10)
        fun start(players: Int) = Match.start(Whosit, players, Rules.DEFAULT, seed = 1)
        var match by mutableStateOf(start(4))

        showMatch({ match }) { view -> view.copy(facts = match.seats.flatMap { seat -> yeses.map { Fact(it, seats = setOf(seat)) } }) }

        // With the widest hand, and the most seats
        for (count in listOf(4, 6)) {
            match = start(count)
            val me = match.able.single()
            val asks = (match.seats - me).map { Move.Play(Whosit.hand(me), listOf(0), Whosit.character(it)) }
            compose.onNodeWithTag(pieceTag(asks.first().from, 0)).performClick()

            for (held in listOf(DpSize(360.dp, 570.dp), DpSize(640.dp, 360.dp), DpSize(640.dp, 336.dp), DpSize(760.dp, 328.dp), DpSize(800.dp, 328.dp))) {
                for (scale in listOf(1f, 1.3f)) {
                    phone = held
                    fontScale = scale
                    played.clear()
                    compose.waitForIdle()
                    val told = "$count players on $held, text at $scale"

                    fun at(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                    val cells = listOf(Role.GANGSTER, Role.DIRECTOR).map { at(pileTag(Whosit.face(it))) }
                    val least = if (held.width < held.height) 22.dp else 24.dp
                    assertTrue("$told: $cells", cells.all { it.width >= least && it.right <= held.width && it.bottom <= held.height })
                    val cards = asks.map { at(pileTag(it.to)) }
                    assertTrue("$told: $cards", cards.all { it.width >= 24.dp && it.height >= 33.dp })
                    val said = compose.onAllNodesWithText(yeses.first(), substring = true).fetchSemanticsNodes().map { it.layout }
                    assertEquals(told, List(count) { false }, said.map { it.hasVisualOverflow || it.isLineEllipsized(it.lineCount - 1) })

                    for (ask in asks) {
                        val card = compose.onNodeWithTag(pileTag(ask.to))
                        if (count > 4) card.performScrollTo()
                        card.performClick()
                    }
                    assertEquals(told, asks, played)
                }
            }
        }
    }

    // Which takes its room, as at any table of several phones
    private val chat = ChatState(Chat(MutableStateFlow(emptyList()), say = {}))

    /** A match as the seat sees it whose turn it is, with what is [told] of it. */
    private fun showMatch(match: () -> Match<*>, told: (TableView) -> TableView = { it }) = compose.show {
        val me = match().toAct.first()
        val (_, view, moves) = match().snapshot(me)
        val all = match().seats.map { SeatUi(it, "Player ${it.index}", toAct = it == me, here = it == me) }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone) then DeviceConfigurationOverride.FontScale(fontScale)) {
            CompositionLocalProvider(LocalChat provides chat) {
                key(all.size) { GameTable(TableUi(told(view), all, mapOf(me to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp), onNotebook = {}.takeIf { view.notebook != null }) }
            }
        }
    }

    /** On each of several phones, where a space is so wide at [least], with text at its usual size and larger. */
    private fun onPhones(vararg least: Int, check: (space: Dp, told: String) -> Unit) {
        val phones = listOf(DpSize(360.dp, 570.dp), DpSize(360.dp, 640.dp), DpSize(411.dp, 800.dp), DpSize(780.dp, 360.dp))

        for ((held, space) in phones.zip(least.toList())) {
            for (scale in listOf(1f, 1.3f)) {
                phone = held
                fontScale = scale
                check(if (scale == 1f) space.dp else space.dp - 1.dp, "$held, text at $scale")
            }
        }
    }

    private fun Match<*>.assertButtonsInLine(me: Seat, told: String) {
        val tops = snapshot(me).moves.filter { it is Move.Say || it is Move.Roll }.map { compose.onNodeWithTag(buttonTag(it)).bounds().center.y }

        assertTrue("$told: buttons at $tops", tops.all { abs(it - tops.first()) < 1 })
    }

    private fun Match<ClueState>.making(move: Move) = checkNotNull(play(able.single(), move, version))

    private fun clue(players: Int) = Match.start(Clue, players, Rules.DEFAULT, seed = 1)

    @Test
    fun aBoardOfManySpacesFitsWithAHandToTouchAndTheHandStaysAsCardsTakeItsPlace() {
        var match by mutableStateOf(clue(6))
        showMatch({ match })

        for (players in listOf(3, 6)) {
            onPhones(9, 12, 14, 12) { space, on ->
                match = clue(players)
                compose.waitForIdle()
                val told = "$players players on $on"
                val hand = pieceTag(Clue.hand(match.able.single()), 0)

                fun at(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()
                val (rooms, card) = listOf(Room.STUDY, Room.KITCHEN).map { at(pileTag(it.pile)) } to at(hand)
                val across = rooms.first().width / 7
                assertTrue("$told: $across a space", across >= space)
                assertTrue("$told: $rooms", rooms.all { it.left >= 0.dp && it.right <= phone.width && it.bottom <= phone.height })
                assertTrue("$told: a card is $card", card.width >= 47.5.dp && card.bottom <= phone.height)

                match = match.making(Move.Say("Accuse"))
                compose.waitForIdle()
                assertEquals(told, card, at(hand))
                val choices = Deck.map { at(pileTag(Clue.choice(it))) }
                assertTrue("$told: $choices", choices.all { it.width >= 36.dp && it.right <= phone.width && it.bottom <= phone.height })
            }
        }
    }

    /** A match that has come to [state]. */
    private fun <S> Game<S>.matchAt(state: S, players: Int) = Match.start(object : Game<S> by this { override fun start(players: Int, rules: Rules, seed: Long) = state }, players, Rules.DEFAULT, seed = 1)

    private fun MonopolyState.match() = Monopoly.matchAt(this, players.size)

    @Test
    fun aBoardWithDeedsAtEverySeatFitsAndStaysAsDeedsAndButtonsComeAndGo() {
        val start = Monopoly.start(8, Rules.DEFAULT, seed = 1)
        val me = start.turn
        val one = start.copy(holdings = mapOf(Property.READING to Holding(me)))
        val all = start.copy(holdings = Property.entries.withIndex().associate { (index, property) -> property to Holding(Seat((me.index + index % 3 * (index % 7)) % 8)) })
        val jailed = all.copy(players = start.players.map { it.copy(spot = Streets.jail, jailed = 0) }, pardons = mapOf(DrawPile.CHANCE to me))
        val buying = all.copy(holdings = all.holdings - Property.BOARDWALK, phase = Phase.Buying(Property.BOARDWALK))
        val other = Seat((me.index + 1) % 8)
        val owing = all.copy(debts = listOf(Debt(me, other, 4000)))
        val managing = all.copy(desk = Desk.Managing())
        val trading = all.copy(desk = Desk.Trading(other, properties = all.ownedBy(other).toSet()))
        val pointing = all.copy(desk = Desk.Pointing)
        val told = all.copy(notice = Notice("Christopher Alexander lands on North Carolina Ave., which is mortgaged"))
        var match by mutableStateOf(start.match())
        showMatch({ match })

        onPhones(8, 11, 14, 12) { space, on ->
            fun boundsOf(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).getUnclippedBoundsInRoot()

            val lies = listOf(start, one, all, jailed, buying, owing, managing, trading, pointing, told).map { state ->
                match = state.match()
                compose.waitForIdle()
                val case = "${state.phase} on $on"
                match.assertButtonsInLine(me, case)

                if (state.holdings.isNotEmpty()) {
                    val deed = compose.onNodeWithTag(pieceTag(PileId("deeds", me), 0), useUnmergedTree = true).getUnclippedBoundsInRoot()
                    assertTrue("$case: a deed is $deed", deed.width >= 47.5.dp && deed.bottom <= phone.height)
                }

                boundsOf(PileId("deeds", other)).takeIf { state.holdings.size > 1 } to if (state.desk == null) boundsOf(PileId("dice")) else null
            }
            val deeds = lies.mapNotNull { (deeds) -> deeds }.distinct()
            val dice = lies.mapNotNull { (_, dice) -> dice }.distinct()
            assertTrue("$on: deeds at $deeds, dice at $dice", deeds.size == 1 && dice.size == 1)
            assertTrue("$on: ${dice.single().width / 8} a space", dice.single().width / 8 >= space)
        }

        match = all.match()
        compose.onNodeWithTag(pileTag(PileId("deeds", me))).performClick()
        assertEquals(listOf(Move.Say("Deeds", at = listOf(PileId("deeds", me)))), played)
    }

    private fun RiskState.match() = Risk.matchAt(this, reserves.size)

    private fun dealtRisk(players: Int) = Risk.settled(Risk.start(players, Rules.DEFAULT, seed = 1))

    @Test
    fun aMapFitsWithAHandAndStaysThroughEveryPartOfATurn() {
        val me = Seat(0)
        val start = dealtRisk(6).copy(turn = me)
        val route = start.ownedBy(me).firstNotNullOf { from -> from.neighbors.firstOrNull { start.owner(it) != me }?.let { Route(from, it) } }
        val cards = Territory.entries.drop(5).take(5).map(::RiskCard)
        val none = start.copy(armies = start.armies.mapValues { (_, army) -> army.copy(count = 12) }, reserves = List(6) { Reserve() }, phase = RiskPhase.Attacking(), attack = listOf(6, 5, 1), defense = listOf(6, 2), notice = Notice("takes Northwest Territory, and Christopher Alexander is out"))
        val five = none.copy(hands = List(6) { cards })
        val trading = five.copy(phase = RiskPhase.Placing(isStart = true), traded = cards.take(3))
        val placing = trading.copy(hands = List(6) { cards.take(4) }, reserves = List(6) { Reserve(5, listOf(route.from)) })
        val attacking = five.copy(phase = RiskPhase.Attacking(route))
        val fewer = attacking.copy(dice = 1, attack = emptyList(), defense = emptyList())
        val rolled = five.copy(phase = RiskPhase.Rolled(route))
        val moving = five.copy(phase = RiskPhase.Moving(route, least = 3))
        val fortifying = five.copy(phase = RiskPhase.Fortifying())
        var match by mutableStateOf(start.match())
        showMatch({ match })

        onPhones(20, 20, 23, 26) { space, on ->
            val lies = listOf(start, none, trading, placing, attacking, fewer, rolled, moving, fortifying).map { state ->
                match = state.match()
                compose.waitForIdle()
                val case = "${state.phase} on $on"
                match.assertButtonsInLine(me, case)

                match.assertCardsToTouch(PileId("hand", me), case)

                listOf(Territory.ALASKA, Territory.EASTERN_AUSTRALIA).map { compose.onNodeWithTag(pileTag(it.pile)).getUnclippedBoundsInRoot() }
            }
            assertEquals(on, lies.take(1), lies.distinct())
            val (first, last) = lies.first()
            assertTrue("$on: $first to $last", first.width >= space && first.left >= 0.dp && last.right <= phone.width)
        }
    }

    private fun Match<*>.assertCardsToTouch(hand: PileId, told: String) = snapshot(checkNotNull(hand.seat)).view.piles.first { it.id == hand }.pieces.indices.forEach { position ->
        val card = compose.onNodeWithTag(pieceTag(hand, position), useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("$told: a card is $card", card.width >= 47.5.dp && card.right <= phone.width && card.bottom <= phone.height)
    }

    @Test
    fun anIslandFitsWithAHandAndStaysAsCardsComeAndGo() {
        val me = Seat(0)
        val start = Catan.start(4, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), seed = 1).copy(turn = me, phase = CatanPhase.Playing, hasRolled = true)
        fun holding(cards: Int) = Catan.matchAt(start.holding(me, List(cards) { Resource.entries[it % 5] }), 4)
        var match by mutableStateOf(holding(0))
        showMatch({ match })

        onPhones(26, 36, 54, 39) { space, on ->
            val lies = listOf(0, 1, 3, 4, 9).map { cards ->
                match = holding(cards)
                compose.waitForIdle()
                match.assertCardsToTouch(PileId("hand", me), "$cards on $on")

                compose.onNodeWithTag(pileTag(PileId("dice"))).getUnclippedBoundsInRoot()
            }
            assertEquals(on, lies.take(1), lies.distinct())
            assertTrue("$on: a hex is ${lies.first().width * 28 / 24}", lies.first().width * 28 / 24 >= space)
        }
    }

    private fun LifeState.match() = Life.matchAt(this, players.size)

    @Test
    fun aRoadFitsWithEveryonesCardsAndStaysThroughEveryPartOfATurn() {
        val me = Seat(0)
        val family = listOf(Rider.PINK, Rider.BLUE) + List(5) { Rider.BLUE }
        val drivers = List(6) { index ->
            Driver(1_234_000, loans = 12, spot = 30 + index, riders = family, hasDegree = true, career = Career.entries[index], salary = Salary.entries[index], home = Home.entries[index], policies = Policy.entries.toSet(), stocks = setOf(Stock.entries[index]), tiles = Tile.entries.drop(index * 4).take(4))
        }
        val spinning = Life.start(6, Rules.DEFAULT, seed = 1).copy(turn = me, players = drivers, tiles = emptyList(), todo = listOf(Task.Spin(first = true)), notice = Notice("pays Christopher Alexander $1,250,000, with 12 loans"))
        val uninsured = spinning.copy(players = listOf(drivers.first().copy(policies = emptySet(), stocks = emptySet())) + drivers.drop(1))
        val asked = listOf(Task.PickPeg, Task.Turn(3), Task.Enroll, Task.TradeSalary, Task.PickJob(Career.entries.take(3), mayKeep = true), Task.InsureHome, Task.TakeTile, Task.PickEstate).map { spinning.copy(todo = listOf(it)) }
        var match by mutableStateOf(spinning.match())
        showMatch({ match })

        onPhones(11, 16, 20, 18) { space, on ->
            val lies = (listOf(spinning, uninsured, uninsured.copy(todo = listOf(Task.Shop) + uninsured.todo)) + asked).mapNotNull { state ->
                match = state.match()
                compose.waitForIdle()
                val case = "${state.task} on $on"
                match.assertButtonsInLine(me, case)

                match.assertCardsToTouch(PileId("papers", me), case)

                if (match.snapshot(me).view.piles.any { it.id == PileId("spinner") }) compose.onNodeWithTag(pileTag(PileId("spinner"))).getUnclippedBoundsInRoot() else null
            }
            assertEquals(on, lies.take(1), lies.distinct())
            assertTrue("$on: the wheel is ${lies.first()}", lies.first().width * 8 / 26 >= space && lies.first().left >= 0.dp)
        }
    }

    @Test
    fun whatIsReadLiesOverTheWheelOfItsBoard() {
        val start = Life.start(2, Rules.DEFAULT, seed = 1)
        val landed = start.copy(players = start.players.map { it.copy(spot = 20) }, todo = listOf(Task.Land))
        val board = checkNotNull(TablePlan(Life.view(landed, landed.turn), seats(2).map { SeatUi(it, "", toAct = false, here = true) }).board)

        assertEquals(listOf(PileId("spinner"), PileId("middle")), board.cells.values.map { it.id }.filter { it.name in setOf("spinner", "middle") })
    }

    @Test
    fun whatIsOfWoodLiesOverWhatIsFlatHoweverFarUpTheBoard() {
        val piles = listOf("harbor" to 7, "near" to 1, "far" to 0, "chit" to 8).zip(listOf(26, 24, 20, 22)) { (name, picture), at -> lying(name, at, 14, Token(TokenSheet.SEAFARERTOKENS.picture(picture), name)) }
        val board = TablePlan(TableView(piles, board = PrintedBoard.SEA_7), listOf(SeatUi(Seat(0), "", toAct = false, here = true))).board

        assertEquals(listOf("chit", "harbor", "far", "near"), checkNotNull(board).cells.values.map { it.id.name })
    }

    private fun showAttackFrom(vararg mine: Territory) {
        val start = dealtRisk(3).copy(turn = Seat(0), phase = RiskPhase.Attacking())
        val match = start.copy(armies = Territory.entries.associateWith { if (it in mine) Army(Seat(0), 5) else Army(Seat(1)) }).match()

        showMatch({ match })
    }

    @Test
    fun diceOnAMapAreTouchedToRollFewer() {
        val dice = PileId("attack")
        showMatch({ dealtRisk(3).copy(turn = Seat(0), phase = RiskPhase.Attacking()).run { copy(armies = armies.mapValues { (_, army) -> army.copy(count = 2) }) }.match() })

        compose.onNodeWithTag(pileTag(dice)).performClick()
        assertEquals(listOf(Move.Flip(dice, dice, word = "Change dice")), played)
    }

    @Test
    fun aTouchOrDropOnAPieceOnAMapIsNeverForOneBesideIt() {
        val (from, to) = Territory.EASTERN_US.pile to Territory.ONTARIO.pile
        showAttackFrom(Territory.EASTERN_US)

        val edge = compose.onNodeWithTag(pieceTag(Territory.ALBERTA.pile, 0), useUnmergedTree = true).bounds().centerRight - Offset(2f, 0f)
        compose.onNodeWithTag(pileTag(from)).performClick()
        compose.onRoot().performTouchInput { click(edge) }
        compose.drag(center(from), edge)
        assertEquals(emptyList<Move>(), played)

        compose.onNodeWithTag(pileTag(to)).performClick()
        assertEquals(listOf(Move.Play(from, listOf(0), to)), played)
    }

    @Test
    fun aPieceOnAMapIsPickedByATouchBesideItAndGoesToOneBesideAnother() {
        showAttackFrom(Territory.ARGENTINA, Territory.ALASKA)

        fun beside(territory: Territory) = center(territory.pile) + Offset(compose.onNodeWithTag(pileTag(territory.pile)).bounds().width * 0.7f, 0f)
        compose.onRoot().performTouchInput { click(beside(Territory.ARGENTINA)) }
        compose.onNodeWithTag(pieceTag(Territory.ARGENTINA.pile, 0)).assertIsOn()

        compose.onRoot().performTouchInput { click(beside(Territory.BRAZIL)) }
        compose.drag(center(Territory.ALASKA.pile), center(Territory.KAMCHATKA.pile))
        assertEquals(listOf(Territory.ARGENTINA to Territory.BRAZIL, Territory.ALASKA to Territory.KAMCHATKA).map { (one, other) -> Move.Play(one.pile, listOf(0), other.pile) }, played)
    }

    @Test
    fun aTouchOnASpaceInReachOrJustBesideItMovesThere() {
        val rolled = clue(3).making(Move.Roll(Clue.dice))
        val moves = rolled.snapshot(rolled.able.single()).moves.filterIsInstance<Move.Play>()
        showMatch({ rolled })

        moves.forEach { compose.onNodeWithTag(pileTag(it.to)).performClick() }
        assertEquals(moves, played)

        played.clear()
        val squares = moves.filter { it.to in Mansion.squares }
        val alone = squares.maxBy { move -> moves.minOf { other -> if (other == move) Float.MAX_VALUE else (center(other.to) - center(move.to)).getDistance() } }
        val across = compose.onNodeWithTag(pileTag(alone.to)).bounds().width
        // Past its edge, by less than it is to the next
        for (beside in listOf(Offset(0f, across * 0.8f), Offset(0f, -across * 0.8f))) compose.onRoot().performTouchInput { click(center(alone.to) + beside) }
        assertEquals(listOf(alone, alone), played)
    }

    private fun center(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).bounds().center

    @Test
    fun ofSeveralPiecesInOneSpaceTheOneThatMovesIsDragged() {
        val room = PileView(cell(0, 0), "Hall", PileLayout.SPREAD, listOf(Token(0, "Red"), Token(1, "Blue")), PilePlace.Cell(0, 0, Shade.BARE, columns = 4, rows = 4), kind = PieceKind.TOKEN)
        val space = PileView(cell(6, 6), "", PileLayout.STACK, emptyList(), PilePlace.Cell(6, 6, Shade.BARE), kind = PieceKind.TOKEN)
        val move = Move.Play(room.id, listOf(0), space.id)
        compose.show { GameTable(TableUi(TableView(listOf(room, space), board = PrintedBoard.MANSION), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to listOf(move))), onMove = { _, made -> played += made }) }

        val pieces = listOf(0, 1).map { compose.onNodeWithTag(pieceTag(room.id, it), useUnmergedTree = true).getUnclippedBoundsInRoot() }
        assertTrue("$pieces", pieces[0].right <= pieces[1].left)

        drag(0 to 0, 6 to 6)
        assertEquals(listOf(move), played)
    }

    @Test
    fun aPieceThatWasThrownDownLiesFlatWhileItIsPickedAndIsStillTurned() {
        val hole = PileView(cell(6, 6), "", PileLayout.STACK, emptyList(), PilePlace.Cell(6, 6, Shade.BARE, columns = 4, rows = 4), kind = PieceKind.TOKEN)
        val spot = hole.copy(id = cell(0, 0), place = PilePlace.Cell(0, 0, Shade.BARE, columns = 4, rows = 4))
        var token by mutableStateOf(Token(41, "Star"))
        // A ripple keeps to the real clock, so how far along it is differs each time
        compose.show {
            CompositionLocalProvider(LocalRippleConfiguration provides null) {
                GameTable(TableUi(TableView(listOf(spot.copy(pieces = listOf(token)), hole), board = PrintedBoard.MANSION), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to listOf(Move.Play(spot.id, listOf(0), hole.id)))), onMove = { _, _ -> })
            }
        }

        fun pickedLooks(lying: Token): List<Color> {
            token = lying
            val piece = compose.onNodeWithTag(pieceTag(spot.id, 0), useUnmergedTree = true)
            piece.performClick()
            piece.assertIsOn()
            val box = piece.bounds()
            val pixels = compose.pixels()

            return (4..16).flatMap { x -> (4..16).map { y -> pixels[(box.left + box.width * x / 20).toInt(), (box.top + box.height * y / 20).toInt()] } }
        }

        val flat = pickedLooks(Token(41, "Star", turn = 40))
        assertEquals(flat, pickedLooks(Token(66, "Star", turn = 40, held = 41)))
        assertNotEquals(flat, pickedLooks(Token(66, "Star", turn = 40)))
        assertNotEquals(flat, pickedLooks(Token(66, "Star", held = 41)))
    }

    @Test
    fun aPawnIsPickedAmongOthersAndGoesToANarrowEmptySpaceOnASmallPhone() {
        val match = generateSequence(Match.start(Sorry, 4, Rules.DEFAULT, seed = 1)) { it.onward ?: it.play(it.toAct.single(), it.snapshot(it.toAct.single()).moves.first(), it.version) }
            .first { it.onward == null && it.snapshot(it.toAct.single()).moves.first() is Move.Play }
        val start = match.snapshot(match.toAct.single()).moves.single() as Move.Play
        phone = DpSize(360.dp, 640.dp)
        showMatch({ match })

        compose.touchPiece(start.from, 2)
        compose.touchPile(start.to)
        assertEquals(listOf<Move>(start.copy(positions = listOf(2))), played)
    }

    @Test
    fun aPegGoesToTheNextHoleThoughItStandsOverTheMiddleOfThat() {
        val match = (1L..50L).asSequence()
            .flatMap { seed -> generateSequence(Match.start(PopParade, 2, Rules.DEFAULT, seed)) { match -> match.onward ?: match.toAct.firstOrNull()?.let { match.play(it, match.snapshot(it).moves.first(), match.version) } } }
            .first { match -> match.onward == null && match.toAct.any { seat -> match.snapshot(seat).let { now -> now.view.ask == "Go 1" && now.moves.singleOrNull().let { it is Move.Play && it.to.name.endsWith("Finish 1") } } } }
        val into = match.snapshot(match.toAct.single()).moves.single() as Move.Play
        phone = DpSize(360.dp, 640.dp)
        showMatch({ match })

        compose.touchPile(into.to)
        assertEquals(listOf<Move>(into), played)
    }

    private fun lying(name: String, at: Int, across: Int, vararg pieces: Token) =
        PileView(PileId(name), name, PileLayout.STACK, pieces.toList(), PilePlace.Cell(at, at, Shade.SPACE, columns = across, rows = across), kind = PieceKind.TOKEN)

    @Test
    fun whatIsDroppedGoesToAPlaceThoughAPieceWithAMoveOfItsOwnStandsOverTheMiddleOfIt() {
        val ship = Token(TokenSheet.SEAFARERTOKENS.picture(0), "ship")
        val piles = listOf(lying("mine", 20, 20, ship), lying("place", 100, 12), lying("beside", 97, 14, ship))
        val moves = listOf(Move.Play(piles[0].id, listOf(0), piles[1].id), Move.Flip(piles[2].id, piles[2].id))
        compose.show { GameTable(TableUi(TableView(piles, board = PrintedBoard.SEA_7), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves)), onMove = { _, made -> played += made }) }

        val (from, to) = piles.map { compose.onNodeWithTag(pileTag(it.id)).bounds().center }
        compose.onRoot().performTouchInput { swipe(from, to) }
        assertEquals(moves.take(1), played)
    }

    @Test
    fun whatIsPickedGoesToAPlaceThatAPieceBesideItStandsPartlyOver() {
        val token = Token(TokenSheet.SEAFARERTOKENS.picture(0), "ship")
        val piles = listOf(lying("mine", 20, 20, token), lying("place", 100, 12), lying("beside", 104, 14, token), lying("away", 150, 14))
        val moves = listOf(0 to 1, 2 to 3).map { (from, to) -> Move.Play(piles[from].id, listOf(0), piles[to].id) }
        compose.show { GameTable(TableUi(TableView(piles, board = PrintedBoard.SEA_7), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves)), onMove = { _, made -> played += made }) }

        compose.onNodeWithTag(pileTag(piles[0].id)).performClick()
        compose.onNodeWithTag(pileTag(piles[1].id)).bounds().let { place -> compose.onRoot().performTouchInput { click(place.topLeft + Offset(place.width, place.height) * 0.8f) } }
        assertEquals(moves.take(1), played)
    }

    @Test
    fun whatWasThrownDownIsTouchedWhereItLiesAndWhatLandedLastIsOnTop() {
        fun thrown(name: String, column: Int, row: Int, turn: Int) = PileView(PileId(name), "", PileLayout.STACK, listOf(null), PilePlace.Cell(column, row, Shade.BARE, columns = 10, rows = 10, turn = turn))
        val mine = PileView(PileId("mine", Seat(0)), "Mine", PileLayout.STACK, emptyList())
        val (under, over) = listOf(thrown("under", 10, 10, turn = 0), thrown("over", 10, 5, turn = 90))
        val (takesUnder, takesOver) = listOf(under, over).map { Move.Take(it.id, mine.id) }
        compose.show { GameTable(TableUi(TableView(listOf(under, over, thrown("apart", 30, 20, turn = 45), mine)), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to listOf(takesUnder, takesOver))), onMove = { _, made -> played += made }) }

        val lies = compose.onNodeWithTag(pileTag(under.id)).bounds()
        fun touch(column: Float, row: Float) = compose.onRoot().performTouchInput { click(lies.topLeft + Offset(lies.width * (column - 10) / 10, lies.height * (row - 10) / 10)) }

        touch(column = 15f, row = 12f)
        // Out of the cell that it would lie in if it were not turned
        touch(column = 21f, row = 10f)
        // And in that, but beside it
        touch(column = 15f, row = 14.5f)
        assertEquals(listOf(takesOver, takesOver, takesUnder), played)
    }

    @Test
    fun theBoardFitsTheScreenHoweverItIsHeldAndManyPiecesFitTheirCell() {
        show()

        for ((held, all) in listOf(phone, DpSize(640.dp, 320.dp)).flatMap { listOf(it to false, it to true) }) {
            phone = held
            allHere = all
            compose.waitForIdle()

            val last = onCell(13, 1).getUnclippedBoundsInRoot()
            assertTrue("$last on $phone, all here: $all", last.right <= phone.width && last.bottom <= phone.height)
            assertTrue("$last on $phone, all here: $all, is too narrow to touch", last.width >= 20.dp)

            val many = onCell(13, 0).getUnclippedBoundsInRoot()
            val top = compose.onNodeWithTag(pieceTag(cell(13, 0), 12), useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$top of $many", top.bottom <= many.bottom + 2.dp)
        }
    }
}
