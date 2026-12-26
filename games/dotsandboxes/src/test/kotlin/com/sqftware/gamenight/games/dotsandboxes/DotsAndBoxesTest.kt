package com.sqftware.gamenight.games.dotsandboxes

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Initial
import com.sqftware.gamenight.table.Line
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Pen
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DotsAndBoxesTest : GameContract<DotsState>(DotsAndBoxes) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cy = Seat(2)

    /** One that draws what it has aimed, or a large sheet would take tens of thousands of taps. */
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    override fun sizes(rules: Rules) = if (rules[DotsAndBoxes.boxesOption] > ONE_TAP) listOf(4) else super.sizes(rules)

    /** Where a dot is on the lattice, as a player names it, from a1 at the bottom left. */
    private fun dot(name: String) = Square((name[0] - 'a') * 2, (name.drop(1).toInt() - 1) * 2)

    /** The lines between dots, each written as its two ends, as "a1-b1 b1-b2". */
    private fun lines(written: String) = written.split(' ').filter { it.isNotEmpty() }.mapTo(mutableSetOf()) { line ->
        val (from, to) = line.split('-').map(::dot)

        Square((from.column + to.column) / 2, (from.row + to.row) / 2)
    }

    private fun line(ends: String) = lines(ends).single()

    /** The box whose bottom left corner is [corner]. */
    private fun box(corner: String) = dot(corner).toward(1, 1)

    /** Ann's turn on a sheet of two boxes each way. */
    private fun sheet(drawn: String = "", players: Int = 2, taken: Map<String, Seat> = emptyMap()) =
        DotsState(2, players, ann, lines(drawn), taken.mapKeys { box(it.key) }, said = null)

    private fun DotsState.draw(ends: String): DotsState =
        DotsAndBoxes.play(this, turn, DotsAndBoxes.legalMoves(this, turn).single { (it as Move.Play).to == line(ends).pile })

    /** The sides of the bottom left box but its top. */
    private val threeSides = "a1-b1 a1-a2 b1-b2"

    private val everyLine = "a1-b1 b1-c1 a2-b2 b2-c2 a3-b3 b3-c3 a1-a2 a2-a3 b1-b2 b2-b3 c1-c2 c2-c3"

    @Test
    fun aSheetHasALineBetweenEveryTwoDotsBesideEachOther() {
        val start = DotsAndBoxes.start(2, Rules.DEFAULT, 0)

        assertEquals(5, start.boxes)
        assertEquals(60, DotsAndBoxes.legalMoves(start, start.turn).size)
        assertEquals(emptyList<Move>(), DotsAndBoxes.legalMoves(start, Seat(1 - start.turn.index)))
    }

    @Test
    fun onALargeSheetALineIsDrawnByTheSecondTap() {
        fun DotsState.glowing() = DotsAndBoxes.view(this, bob).piles.filter { it.glow.isNotEmpty() }.map { it.id }
        val start = DotsState(8, 2, ann, lines("a1-a2"), last = line("a1-a2"))

        val aimed = start.draw("a1-b1")
        assertEquals(start.lines to ann, aimed.lines to aimed.turn)
        assertEquals(listOf(line("a1-b1").pile), aimed.glowing())

        val moved = aimed.draw("b1-c1")
        assertEquals(start.lines to listOf(line("b1-c1").pile), moved.lines to moved.glowing())

        val drawn = moved.draw("b1-c1")
        assertEquals(lines("a1-a2 b1-c1") to bob, drawn.lines to drawn.turn)
        assertNull(drawn.aimed)
    }

    @Test
    fun aStateReadsAsItAlwaysHasSoSavedGamesResume() = assertEquals(
        "DotsState(boxes=2, players=2, turn=Seat(index=0), lines=[Square(column=1, row=0)], taken={}, last=null, run=0, said=null)",
        sheet("a1-b1").toString(),
    )

    @Test
    fun aLineThatClosesNoBoxPassesTheTurnOn() {
        val three = sheet(players = 3)

        assertEquals(bob, three.draw("a1-b1").turn)
        assertEquals(ann, three.copy(turn = cy).draw("a1-b1").turn)
    }

    @Test
    fun theFourthSideOfABoxTakesItAndDrawsAgain() {
        val closed = sheet(threeSides).draw("a2-b2")
        assertEquals(ann, closed.turn)
        assertEquals(Notice("takes a box and goes again", ann), closed.said)

        val written = checkNotNull(DotsAndBoxes.onward(closed))
        assertEquals(mapOf(box("a1") to ann), written.taken)
        assertEquals(listOf(Initial(ann)), DotsAndBoxes.view(written, bob).piles.single { it.id == box("a1").pile }.pieces)
        assertNull(DotsAndBoxes.onward(written))
        assertEquals(bob, written.draw("b2-c2").turn)
    }

    @Test
    fun oneLineCanCloseTwoBoxes() {
        val both = sheet("a1-b1 a1-a2 a2-b2 b1-c1 c1-c2 b2-c2").draw("b1-b2")

        assertEquals(Notice("takes 2 boxes and goes again", ann), both.said)
        assertEquals(setOf(box("a1"), box("b1")), checkNotNull(DotsAndBoxes.onward(both)).taken.keys)
    }

    @Test
    fun aRunOfBoxesIsCountedAndStartsAgainOnTheNextTurn() {
        val first = checkNotNull(DotsAndBoxes.onward(sheet("a1-b1 a1-a2 a2-b2 b1-c1 c1-c2").draw("b1-b2")))
        val second = first.draw("b2-c2")

        assertEquals(Notice("takes 2 boxes in a row and goes again", ann), second.said)
        assertEquals(0, checkNotNull(DotsAndBoxes.onward(second)).draw("a2-a3").run)
    }

    @Test
    fun theLastLineEndsTheGameOnceItsBoxIsWrittenIn() {
        val last = sheet(everyLine.replace("b3-c3", ""), taken = mapOf("a1" to ann, "b1" to bob, "a2" to bob)).draw("b3-c3")

        assertEquals(Notice("takes the last box", ann), last.said)
        assertNull(DotsAndBoxes.outcome(last))

        val over = checkNotNull(DotsAndBoxes.onward(last))
        assertEquals(outcomeOf(listOf(setOf(ann, bob))), DotsAndBoxes.outcome(over))
        assertEquals(Notice("It's a tie, with 2 boxes each"), over.said)
    }

    @Test
    fun mostBoxesWins() {
        val over = sheet(everyLine, taken = mapOf("a1" to ann, "b1" to ann, "a2" to bob, "b2" to ann))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), DotsAndBoxes.outcome(over))
    }

    @Test
    fun theLastLineGlowsAndEachLineAndBoxHasTwoCellsEachWayAroundItsMiddle() {
        val drawn = sheet().draw("a1-b1")
        val view = DotsAndBoxes.view(drawn, ann)
        fun pile(at: Square) = view.piles.single { it.id == at.pile }
        val across = pile(line("a1-b1"))

        assertEquals(listOf(Line(isAcross = true)), across.pieces)
        assertEquals(mapOf(0 to Glow.MOVED), across.glow)
        // Two boxes each way are six cells, with dots at the corners of the second, fourth and sixth
        assertEquals(PilePlace.Cell(1, 4, Shade.BETWEEN_DOTS, columns = 2, rows = 2), across.place)
        assertEquals(PilePlace.Cell(0, 3, Shade.BETWEEN_DOTS, columns = 2, rows = 2), pile(line("a1-a2")).place)
        assertEquals(PilePlace.Cell(1, 3, Shade.DOTTED, columns = 2, rows = 2), pile(box("a1")).place)
        assertEquals(mapOf(0 to Line(isAcross = false)), pile(line("a1-a2")).turned)
    }

    @Test
    fun onlyTheSeatWhoseTurnItIsHasThePen() {
        val view = DotsAndBoxes.view(sheet().draw("a1-b1"), ann)

        assertEquals(listOf(emptyList(), listOf(Pen)), listOf(ann, bob).map { seat -> view.piles.single { it.id == DotsAndBoxes.pen(seat) }.pieces })
    }
}
