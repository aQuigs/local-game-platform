package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.games.stratego.Stratego
import com.sqftware.gamenight.games.tictactoe3d.TicTacToe3D
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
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
import com.sqftware.gamenight.table.closeTo
import com.sqftware.gamenight.table.outline
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.seenAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A board whose spaces are lit and touched as they are printed, with a pawn that stands before one of those it can go to. */
@RunWith(AndroidJUnit4::class)
class OutlinedTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val board = PrintedBoard.DARKTOWER
    private val pawn = PileId("a12")
    private val goals = listOf("a11", "a13", "a14").map { PileId(it) }
    private val plays = goals.map { Move.Play(pawn, listOf(0), it) }

    private var turned by mutableStateOf(0)
    private var pawns by mutableStateOf(1)
    private var closely by mutableStateOf<PilePlace.Cell?>(null)
    private var moves by mutableStateOf<List<Move>>(plays)
    private val played = mutableListOf<Move>()

    private fun outline(space: PileId) = board.outline(space.name, turned)

    /** Somewhere in the middle of it, in thousandths. */
    private fun middle(space: PileId) = outline(space).corners.run { Offset(map { it.x }.average().toFloat(), map { it.y }.average().toFloat()) }

    private fun cell(space: PileId, size: Int, up: Int, wide: Int = size): PilePlace.Cell {
        val (x, y) = middle(space) / 5f

        return PilePlace.Cell(x.toInt() - wide / 2, board.rows - board.columns + y.toInt() - up, Shade.OUTLINED, wide, size)
    }

    private val part get() = board.closeTo(goals.map { cell(it, size = 26, up = 22) })

    private fun show() = compose.show {
        val token = Token(TokenSheet.DARKTOWERPAWNS.picture(0), "Pawn")
        val wide = (26 * TokenSheet.DARKTOWERPAWNS.wide(pawns)).toInt()
        val piles = listOf(PileView(pawn, "", PileLayout.SPREAD, List(pawns) { token }, cell(pawn, size = 26, up = 22, wide = wide), kind = PieceKind.TOKEN)) + goals.map { PileView(it, "", PileLayout.SPREAD, emptyList(), cell(it, size = 10, up = 5), kind = PieceKind.TOKEN) }

        GameTable(TableUi(TableView(piles, board = board, turned = turned, closely = closely), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to moves)), { _, move -> played += move })
    }

    private fun bounds(pile: PileId): Rect = compose.onNodeWithTag(pileTag(pile)).fetchSemanticsNode().run { Rect(positionInRoot, Offset(positionInRoot.x + size.width, positionInRoot.y + size.height)) }

    /** How large a thousandth is. */
    private fun scale() = bounds(goals[0]).width / 50

    /** Where a point of the board is on the screen. */
    private fun at(point: Offset): Offset {
        val lies = cell(goals[0], size = 10, up = 5)

        return bounds(goals[0]).topLeft + (point - Offset(lies.column * 5f, (lies.row - board.rows + board.columns) * 5f)) * scale()
    }

    private fun tap(at: Offset) = compose.onRoot().performTouchInput { click(at) }

    /** Points all over a space, clear of its edge. */
    private fun within(space: PileId): List<Offset> {
        val corners = outline(space).corners

        return (corners.minOf { it.x }..corners.maxOf { it.x } step 8).flatMap { x -> (corners.minOf { it.y }..corners.maxOf { it.y } step 8).map { y -> Offset(x.toFloat(), y.toFloat()) } }.filter { (x, y) ->
            listOf(-3f to 0f, 3f to 0f, 0f to -3f, 0f to 3f).all { (right, down) -> outline(space).far(x + right, y + down) == 0f }
        }
    }

    /** Where the pawn hides a space that it can go to. */
    private fun behindThePawn() = goals.flatMap { goal -> within(goal).map { goal to it } }.filter { (_, point) -> bounds(pawn).deflate(2f).contains(at(point)) }

    @Test
    fun aTapAnywhereInASpaceGoesThereEvenBehindAPawn() {
        show()

        for (quarters in listOf(0, 1)) {
            compose.change { turned = quarters }
            assertTrue("$quarters", behindThePawn().isNotEmpty())

            for ((goal, play) in goals zip plays) {
                val missed = within(goal).filter { point ->
                    played.clear()
                    tap(at(point))
                    played != listOf<Move>(play)
                }
                assertEquals("$goal, turned $quarters", emptyList<Offset>(), missed)
            }
        }
    }

    /** Or nothing would show where to go, as an escalator is as wide as the spaces it lies on. */
    @Test
    fun whatLiesAcrossSpacesHidesThemButAPieceInOneOfItsOwnDoesNot() {
        val space = PilePlace.Cell(40, 40, Shade.OUTLINED, 10, 10)
        fun hides(long: PilePlace.Cell, turn: Int): Boolean {
            val escalator = PileView(PileId("escalator"), "", PileLayout.STACK, listOf(Token(TokenSheet.EELSANDESCALATORS.picture(0), "Escalator", turn)), long, kind = PieceKind.TOKEN)

            return Board(mapOf(space to PileView(goals[0], "", PileLayout.STACK, emptyList(), space, kind = PieceKind.TOKEN), long to escalator)).isCovered(space)
        }
        val above = PilePlace.Cell(15, 15, columns = 40, rows = 40)

        assertTrue("along it", hides(above, turn = 45))
        assertFalse("beside it", hides(above, turn = -45))
        assertFalse("in a space of its own", hides(above.copy(shade = Shade.OUTLINED), turn = 45))
    }

    @Test
    fun aTapInNoneGoesToTheNearestThatIsNearEnough() {
        show()
        val lowest = outline(goals[0]).corners.maxBy { it.y }.run { at(Offset(x.toFloat(), y.toFloat())) }
        val dp = compose.density.density

        tap(lowest + Offset(0f, 100 * dp))
        assertEquals(emptyList<Move>(), played)
        tap(lowest + Offset(0f, 12 * dp))
        assertEquals(1, played.size)
    }

    /** Shows the shelves of a game by these [rules], and tells what taps all over a space go to, by where that was as they were first shown. */
    private fun showShelves(rules: Rules): (String) -> List<PileId> {
        val match = Match.start(TicTacToe3D, players = 2, rules, seed = 1)
        val (view, moves) = match.snapshot(match.toAct.single()).run { view to moves }
        val shelves = checkNotNull(view.board)
        val seats = listOf("Ann", "Bob").mapIndexed { index, name -> SeatUi(Seat(index), name, toAct = Seat(index) in match.toAct, here = Seat(index) in match.toAct) }
        compose.show { GameTable(TableUi(view, seats, mapOf(match.toAct.single() to moves)), { _, move -> played += move }) }
        val (box, lies) = view.piles.first { it.place is PilePlace.Cell }.let { bounds(it.id) to it.place as PilePlace.Cell }

        return { space ->
            val (left, right, _, foot) = shelves.outlines.getValue(space).corners
            played.clear()
            for (across in listOf(0.2f, 0.5f, 0.8f)) for (down in listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
                val cell = Offset(left.x + (right.x - left.x) * across, left.y + (foot.y - left.y) * down) * (shelves.columns / 1_000f)

                tap(box.topLeft + (cell - Offset(lies.column.toFloat(), (lies.row - shelves.rows + shelves.columns).toFloat())) * (box.width / lies.columns))
            }

            played.map { (it as Move.Play).to }
        }
    }

    /** Where the cell of a space reaches over the one behind it: in one that is [closed], and in the one before that. */
    private fun assertNoneIsGoneToFrom(closed: String, before: String, rules: Rules) {
        val goneTo = showShelves(rules)

        assertEquals("the center, which nobody may start in", emptyList<PileId>(), goneTo(closed))
        assertEquals(List(15) { PileId(before) }, goneTo(before))
    }

    @Test
    fun aTapInASpaceThatCannotBeGoneToIsForNoneBesideIt() = assertNoneIsGoneToFrom("222", before = "232", Rules.DEFAULT)

    @Test
    fun norIsOneAmongTheSmallerSpacesOfThreeSets() = assertNoneIsGoneToFrom("522", before = "532", Rules.DEFAULT.with(TicTacToe3D.fourthOption, true))

    @Test
    fun aTapOnABoardThatItsPlayerHasTurnedGoesToTheSpaceThatIsSeenThere() {
        val goneTo = showShelves(Rules.DEFAULT.with(TicTacToe3D.fourthOption, true))
        val spaces = listOf("111", "313", "522", "532", "721", "933")

        val turns = listOf("Left", "Up", "Front", "Down", "Right", "Back")

        for (made in 1..turns.size) {
            compose.onNodeWithText(turns[made - 1]).performClick()

            for (space in spaces) {
                val seen = PrintedBoard.SHELF_SETS.seenAt(space, turns.take(made))

                assertEquals("$space after ${turns.take(made)}", if (space == "522") emptyList() else List(15) { PileId(space) }, goneTo(seen))
            }
        }
    }

    @Test
    fun aFingerThatIsHeldOnASpaceGoesNowhere() {
        show()
        val at = at(middle(goals[0]))

        compose.onRoot().performTouchInput { down(at) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(emptyList<Move>(), played)

        tap(at)
        assertEquals(1, played.size)
    }

    @Test
    fun aPawnIsDraggedByAllOfItIntoASpace() {
        show()
        val (behind, held) = behindThePawn().first()
        val to = goals.indexOfFirst { it != behind }

        compose.drag(at(held), at(middle(goals[to])))
        assertEquals(listOf(plays[to]), played)
    }

    @Test
    fun aPawnThatIsPutDownInItsOwnSpaceStaysThere() {
        closely = part
        show()
        val from = at(within(pawn).first())
        val ends = within(pawn).map(::at).filter { (it - from).getDistance() > 25 * compose.density.density }

        for (to in ends) compose.drag(from, to)
        assertTrue("${ends.size} drops", ends.isNotEmpty())
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aPieceIsDraggedToASpaceNearerThanASlipGoes() {
        var match = Match.start(Stratego, players = 3, Rules.DEFAULT, seed = 1)
        while (match.toAct.size > 1) match = checkNotNull(match.play(match.toAct.first(), Move.Say("Ready"), match.version))
        match = checkNotNull(match.play(match.toAct.single(), Move.Say("Ready"), match.version))
        val seat = match.toAct.single()
        val snapshot = match.snapshot(seat)
        compose.show { GameTable(TableUi(snapshot.view, List(3) { SeatUi(Seat(it), "Ann", toAct = Seat(it) == seat, here = Seat(it) == seat) }, mapOf(seat to snapshot.moves)), { _, move -> played += move }) }
        val near = snapshot.moves.filterIsInstance<Move.Play>().filter { (bounds(it.from).center - bounds(it.to).center).getDistance() < 24 * compose.density.density }

        for (move in near) compose.drag(bounds(move.from).center, bounds(move.to).center)
        assertTrue("${near.size} steps", near.isNotEmpty())
        assertEquals(near, played)
    }

    @Test
    fun aTapThatSlidesInASpaceBehindThePawnGoesThere() {
        closely = part
        show()
        val slide = (10 * compose.density.density)..(20 * compose.density.density)

        for ((goal, points) in behindThePawn().groupBy({ it.first }, { at(it.second) })) {
            val (from, to) = points.firstNotNullOf { from -> within(goal).map(::at).firstOrNull { (it - from).getDistance() in slide }?.let { from to it } }

            compose.drag(from, to)
            assertEquals("$goal", plays[goals.indexOf(goal)], played.lastOrNull())
            played.clear()

            compose.onRoot().performTouchInput { down(from) }
            for (way in listOf(bounds(pawn).topLeft, from, from)) compose.onRoot().performTouchInput { moveTo(way) }
            compose.onRoot().performTouchInput { up() }
            compose.waitForIdle()
            assertEquals("$goal, dragged off and back", emptyList<Move>(), played)
        }
    }

    @Test
    fun aPartIsSeenCloselyUntilAllOfTheBoardIsAskedForOrItIsAnother() {
        show()
        val whole = scale()

        compose.change { closely = part }
        assertEquals(board.columns / part.columns.toFloat(), scale() / whole, 0.05f)
        tap(at(middle(goals[1])))
        assertEquals(listOf(plays[1]), played)

        compose.onNodeWithContentDescription("See all of the board").performClick()
        assertEquals(1f, scale() / whole, 0.05f)
        compose.change { moves = plays.take(1) }
        assertEquals("a step later", 1f, scale() / whole, 0.05f)

        compose.onNodeWithContentDescription("Look closely").performClick()
        assertTrue(scale() > 2 * whole)
        compose.onNodeWithContentDescription("See all of the board").performClick()
        compose.change { closely = part.copy(column = part.column + 1) }
        assertTrue("another", scale() > 2 * whole)
    }

    @Test
    fun pawnsThatShareASpaceStandTogetherAsLargeAsOneAlone() {
        show()
        fun bounds(position: Int) = compose.onNodeWithTag(pieceTag(pawn, position), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val alone = bounds(0).width

        compose.change { pawns = 2 }
        val (left, right) = bounds(0) to bounds(1)
        assertEquals(alone, right.width, 1f)
        assertTrue("${right.left - left.left} apart", right.left - left.left in alone * 0.6f..alone * 0.8f)
    }

    @Test
    fun allButWhatCanBeTouchedIsDimmed() {
        moves = emptyList()
        show()
        val points = (goals + pawn).map { middle(it) + Offset(0f, 6f) }
        fun lights() = compose.pixels().let { pixels -> points.map { at(it) }.map { (x, y) -> pixels[x.toInt(), y.toInt()].luminance() } }
        val before = lights()

        compose.change { moves = plays.take(1) }
        val (lit, others) = lights().zip(before) { now, then -> now - then }.let { it.first() to it.slice(1..2) }
        assertTrue("$lit, $others", lit > 0 && others.all { it < 0 })
    }

    @Test
    fun theSpaceThatAPawnIsHeldOverIsWashedMore() {
        show()
        // By its head, which leaves the space in sight above it
        val from = bounds(pawn).topCenter + Offset(0f, 2f)
        val goal = goals.maxBy { (at(middle(it)) - from).getDistance() }
        val to = within(goal).map(::at).maxBy { it.y }
        val beside = within(goal).map(::at).filterNot { bounds(pawn).translate(to - from).inflate(4f).contains(it) }
        fun light() = compose.pixels().let { pixels -> beside.map { (x, y) -> pixels[x.toInt(), y.toInt()].luminance() }.average() }
        val before = light()

        for (way in listOf(0f, 0.5f, 1f)) compose.onRoot().performTouchInput { (from + (to - from) * way).let { if (way == 0f) down(it) else moveTo(it) } }
        compose.waitForIdle()
        assertTrue("${beside.size} points", light() > before + 0.02)
    }
}
