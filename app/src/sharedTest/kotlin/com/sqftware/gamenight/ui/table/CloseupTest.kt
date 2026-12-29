package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catan.Catan
import com.sqftware.gamenight.games.chess.Chess
import com.sqftware.gamenight.games.kickback.Kickback
import com.sqftware.gamenight.games.risk.Risk
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Triomino
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.faces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloseupTest {
    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Move>()
    private val table = HandTable(players = 2)
    private val moves = listOf(table.play(0), table.play(1))
    private var ui by mutableStateOf(ui(table.view("7H 8S")))

    private val isLarge get() = compose.shows(hasTestTag(CLOSEUP_TAG))

    private fun ui(view: TableView, moves: List<Move> = this.moves, isRace: Boolean = false) =
        TableUi(view, table.players.map { SeatUi(it.seat, it.name, toAct = it.seat == table.me, here = it.seat == table.me) }, mapOf(table.me to moves), isRace = isRace)

    private fun showTable() = compose.show { GameTable(ui, onMove = { _, move -> played += move }) }

    private fun boundsOf(tag: String): Rect = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun card(pile: PileId, position: Int = 0) = boundsOf(pieceTag(pile, position)).run { Offset(left + width / 4, bottom - height / 4) }

    private fun handCard() = compose.onNodeWithTag(pieceTag(table.hand(), 0), useUnmergedTree = true)

    private fun hold(at: Offset) {
        compose.onRoot().performTouchInput { down(at) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    private fun moveTo(at: Offset) {
        compose.onRoot().performTouchInput { moveTo(at) }
        compose.waitForIdle()
    }

    private fun letGo() {
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
    }

    @Test
    fun aFaceUpCardIsLargeWhileItIsHeldAndThenIsNotPicked() {
        showTable()

        for (at in listOf(card(table.hand()), card(table.up()), card(table.up(Seat(1))))) {
            hold(at)
            assertTrue(isLarge)

            letGo()
            assertFalse(isLarge)
        }
        handCard().assertIsOff()
    }

    @Test
    fun whatItsPlayerMayNotSeeIsNeverLarge() {
        ui = ui(table.view("7H 8S", up = ""))
        showTable()

        for (hidden in listOf(table.down(), table.hand(Seat(1)), table.deck)) {
            hold(boundsOf(pileTag(hidden)).center)
            assertFalse("$hidden", isLarge)
            letGo()
        }
    }

    @Test
    fun ofSixSidedTilesOnlyTheOneUnderTheFingerIsLarge() {
        fun place(name: String, column: Int, row: Int, tile: Token?) = PileView(PileId(name), "", PileLayout.STACK, listOf(tile), bare(column, row, 2, 4), kind = PieceKind.HEX_TILE)
        ui = ui(TableView(listOf(place("upper", 0, 0, Token(TokenSheet.HIVETILES.picture(0), "Bee")), place("lower", 1, 3, null))), moves = emptyList())
        showTable()
        val box = boundsOf(pieceTag(PileId("upper"), 0))

        // A corner of its box is over the tile below it
        for ((y, isSeen) in listOf(0.5f to true, 0.7f to true, 0.95f to false)) {
            hold(Offset(box.left + box.width * 0.9f, box.top + box.height * y))
            assertEquals("$y down", isSeen, isLarge)
            letGo()
        }
    }

    @Test
    fun ofTrianglesOnlyTheOneUnderTheFingerIsLarge() {
        val columns = 0..2
        // One of them face up among others that are not
        fun triangles(seen: Int) = TableView(columns.map { column ->
            val isUp = column % 2 == 0

            PileView(PileId("$column"), "Place", PileLayout.STACK, listOf(Triomino(1, 2, 3, isUp).takeIf { column == seen }), PilePlace.Cell(column, 0, if (isUp) Shade.TRIANGLE_UP else Shade.TRIANGLE_DOWN, columns = 2), kind = PieceKind.TRIOMINO)
        })
        ui = ui(triangles(seen = 0), moves = emptyList())
        showTable()

        for (seen in columns) {
            ui = ui(triangles(seen), moves = emptyList())
            compose.waitForIdle()

            for (column in columns) {
                val box = boundsOf(pieceTag(PileId("$column"), 0))
                val base = if (column % 2 == 0) 0.95f else 0.05f

                // In its corners too, where the box of the next one lies as well
                for ((x, y) in listOf(0.5f to 0.5f, 0.1f to base, 0.9f to base)) {
                    hold(Offset(box.left + box.width * x, box.top + box.height * y))
                    assertEquals("$column at $x, $y, where $seen is seen", column == seen, isLarge)
                    letGo()
                }
            }
        }
    }

    @Test
    fun aHandThatIsHiddenAgainIsNoLongerLarge() {
        showTable()
        hold(card(table.hand()))
        assertTrue(isLarge)

        ui = ui(ui.view.copy(piles = ui.view.piles.map { pile -> if (pile.id == table.hand()) pile.copy(pieces = pile.pieces.map { null }) else pile }))
        compose.waitForIdle()
        assertFalse(isLarge)
    }

    @Test
    fun nothingIsInTheWayOfASlowTouchInARace() {
        ui = ui(ui.view, isRace = true)
        showTable()

        hold(card(table.hand()))
        assertFalse(isLarge)

        letGo()
        handCard().assertIsOn()
    }

    @Test
    fun aPieceThatIsDraggedAfterItWasHeldIsPlayed() {
        val match = Match.start(Chess, players = 2, Rules.DEFAULT, seed = 1)
        val white = match.seats.single { match.snapshot(it).moves.any { move -> move is Move.Play } }
        val move = match.snapshot(white).moves.filterIsInstance<Move.Play>().first()
        ui = TableUi(match.snapshot(white).view, listOf(SeatUi(white, "Ann", toAct = true, here = true)), mapOf(white to listOf(move)))
        showTable()
        val (from, to) = listOf(move.from, move.to).map { boundsOf(pileTag(it)).center }

        hold(from)
        assertTrue(isLarge)

        moveTo((from + to) / 2f)
        assertFalse(isLarge)

        moveTo(to)
        letGo()
        assertEquals(listOf(move), played)
    }

    @Test
    fun aPrintedBoardIsLargeAroundTheFingerWhereverItGoes() {
        val match = Match.start(Risk, players = 2, Rules.DEFAULT, seed = 1)
        ui = ui(match.snapshot(table.me).view, moves = emptyList())
        showTable()
        val space = boundsOf(pileTag(ui.view.piles.first { it.place is PilePlace.Cell }.id)).center
        fun picture() = compose.pixels().run { List(height) { get(width / 2, it) } }
        val whole = picture()

        hold(space)
        val middle = picture()
        assertNotEquals(whole, middle)

        moveTo(space + Offset(0f, 100f))
        assertNotEquals(middle, picture())

        letGo()
        assertEquals(whole, picture())
    }

    @Test
    fun aCardOnAPrintedBoardIsLargeByItself() {
        val match = Match.start(Catan, players = 3, Rules.DEFAULT, seed = 1)
        ui = ui(match.snapshot(table.me).view, moves = emptyList())
        showTable()
        val (up, down) = ui.view.piles.filter { it.place is PilePlace.Cell && it.kind == PieceKind.CARD && it.pieces.isNotEmpty() }.partition { it.pieces.last() != null }

        hold(boundsOf(pileTag(up.first().id)).center)
        assertTrue(isLarge)

        letGo()
        hold(boundsOf(pileTag(down.first().id)).center)
        assertFalse(isLarge)
    }

    /** Two goals of one's own, which can trade places where they are [movable], and nothing can be done with otherwise. */
    private fun showGoals(movable: Boolean) {
        val goals = PileId("goals", table.me)
        val pile = PileView(goals, "Goals", PileLayout.ROW, listOf(Print.FLUSH, Print.SUITED_21).faces, PilePlace.InMiddle, deck = Deck.GOALS)
        val view = table.view("7H 8S").run { copy(piles = piles + pile) }

        ui = ui(view, listOf(Move.Swap(goals, 0, goals, 1)).filter { movable }).copy(notes = Kickback.guide(Rules.DEFAULT).notes)
        showTable()
    }

    private val goal get() = card(PileId("goals", table.me))
    private val isTurned get() = compose.shows(hasContentDescription("Any five cards of the same suit."))

    private fun tap(at: Offset) {
        compose.onRoot().performTouchInput { click(at) }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
    }

    @Test
    fun aTapTurnsACardOverToItsNoteUntilTheNextTap() {
        showGoals(movable = false)

        tap(goal)
        assertTrue(isLarge && isTurned)

        tap(goal)
        assertFalse(isLarge)
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aCardThatATapMovesIsHeldToReadItsNote() {
        showGoals(movable = true)

        tap(goal)
        assertFalse(isLarge)

        hold(goal)
        letGo()
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        assertTrue("it can be read without a finger over it", isLarge && isTurned)
    }

    @Test
    fun aSwipeOverACardThatIsUpPutsItBackAndMovesNothing() {
        showGoals(movable = true)
        hold(goal)
        letGo()
        assertTrue(isLarge)

        val other = card(PileId("goals", table.me), 1)
        compose.onRoot().performTouchInput { swipe(goal, other) }
        compose.waitForIdle()

        assertFalse(isLarge)
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aCardThatIsDraggedAwayIsNotLeftUp() {
        showGoals(movable = true)

        hold(goal)
        moveTo(goal + Offset(200f, 0f))
        letGo()
        assertFalse(isLarge)
    }

    @Test
    fun aCardWithoutANoteDoesNothingAtATap() {
        showGoals(movable = false)

        tap(card(table.up()))
        assertFalse(isLarge)
    }
}
