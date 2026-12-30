package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
import com.sqftware.gamenight.games.concentration.Concentration
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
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
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.LocalChat
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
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

        val widths = (0..7).flatMap { row -> (0..7).map { compose.onNodeWithTag(pieceTag(cell(it, row), 0), useUnmergedTree = true).getUnclippedBoundsInRoot().width } }
        assertTrue("$widths", widths.max() - widths.min() < 1.dp)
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

    /** A match that has come to [state]. */
    private fun <S> Game<S>.matchAt(state: S, players: Int) = Match.start(object : Game<S> by this { override fun start(players: Int, rules: Rules, seed: Long) = state }, players, Rules.DEFAULT, seed = 1)

    private fun Match<*>.assertCardsToTouch(hand: PileId, told: String) = snapshot(checkNotNull(hand.seat)).view.piles.first { it.id == hand }.pieces.indices.forEach { position ->
        val card = compose.onNodeWithTag(pieceTag(hand, position), useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("$told: a card is $card", card.width >= 47.5.dp && card.right <= phone.width && card.bottom <= phone.height)
    }

    private fun center(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).bounds().center

    private fun lying(name: String, at: Int, across: Int, vararg pieces: Token) =
        PileView(PileId(name), name, PileLayout.STACK, pieces.toList(), PilePlace.Cell(at, at, Shade.BARE, columns = across, rows = across), kind = PieceKind.TOKEN)

    @Test
    fun whatIsDroppedGoesToAPlaceThoughAPieceWithAMoveOfItsOwnStandsOverTheMiddleOfIt() {
        val ship = Token(TokenSheet.STAGEPROPS.picture(0), "ship")
        val piles = listOf(lying("mine", 20, 20, ship), lying("place", 100, 12), lying("beside", 97, 14, ship))
        val moves = listOf(Move.Play(piles[0].id, listOf(0), piles[1].id), Move.Flip(piles[2].id, piles[2].id))
        compose.show { GameTable(TableUi(TableView(piles, board = PrintedBoard.CHESS_FOR_FOUR), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves)), onMove = { _, made -> played += made }) }

        val (from, to) = piles.map { compose.onNodeWithTag(pileTag(it.id)).bounds().center }
        compose.onRoot().performTouchInput { swipe(from, to) }
        assertEquals(moves.take(1), played)
    }

    @Test
    fun whatIsPickedGoesToAPlaceThatAPieceBesideItStandsPartlyOver() {
        val token = Token(TokenSheet.STAGEPROPS.picture(0), "ship")
        val piles = listOf(lying("mine", 20, 20, token), lying("place", 100, 12), lying("beside", 104, 14, token), lying("away", 150, 14))
        val moves = listOf(0 to 1, 2 to 3).map { (from, to) -> Move.Play(piles[from].id, listOf(0), piles[to].id) }
        compose.show { GameTable(TableUi(TableView(piles, board = PrintedBoard.CHESS_FOR_FOUR), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves)), onMove = { _, made -> played += made }) }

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
