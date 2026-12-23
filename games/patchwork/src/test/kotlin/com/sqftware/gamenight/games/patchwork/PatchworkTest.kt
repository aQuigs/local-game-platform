package com.sqftware.gamenight.games.patchwork

import com.sqftware.gamenight.games.patchwork.Patchwork.isFilled
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TimeBoard
import com.sqftware.gamenight.table.patch
import com.sqftware.gamenight.table.placed
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchworkTest : GameContract<PatchworkState>(Patchwork) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** It is Ann's turn. */
    private fun game(ann: Quilt, bea: Quilt, vararg ring: Patch) = PatchworkState(Quilting(listOf(ann, bea), ring.toList(), turn = 0))

    private fun Patch.at(x: Int, y: Int, lie: Int = 0) = Laid(ordinal, shape, lie, x, y)

    /** Leather patches on every square of these [rows], from the left for as many [columns]. */
    private fun leather(rows: IntRange, columns: Int = Quilt.SIZE) = rows.flatMap { y -> List(columns) { x -> Patch.LEATHER.at(x, y) } }

    private fun PatchworkState.offered(seat: Seat = ann) = Patchwork.choices(this, seat).map { it.move }
    private fun PatchworkState.forSale(seat: Seat = ann) = offered(seat).filterIsInstance<Move.Lay>().map { Patch.entries[it.set] }

    /** [move], as far as nothing more comes of it by itself. */
    private fun PatchworkState.after(move: Move, seat: Seat = ann): PatchworkState = Patchwork.choices(this, seat).single { it.move.covers(move) }.effect(move).goingOn()

    private fun PatchworkState.goingOn() = generateSequence(this) { Patchwork.onward(it) }.last()

    private fun PatchworkState.sewing(laid: Laid, seat: Seat = ann) = after(Move.Lay(Patchwork.board, laid.set, laid = laid), seat)

    private fun PatchworkState.advancing(seat: Seat = ann) = after(offered(seat).filterIsInstance<Move.Say>().single(), seat)

    @Test
    fun theSmallestPatchIsTheLastInTheRing() {
        val state = Patchwork.start(2, Rules.DEFAULT, seed = 1)

        assertEquals(Patch.entries.size - 1, state.table.ring.size)
        assertEquals(Patch.LEAVES, state.table.ring.last())
        assertEquals(List(2) { Quilt(5) }, state.table.quilts)
    }

    @Test
    fun oneOfTheNextThreePatchesCanBeBoughtByWhoeverHasTheButtons() {
        val state = game(Quilt(3), Quilt(9), Patch.LINEN, Patch.SCALES, Patch.PETALS, Patch.HEARTS)

        assertEquals(listOf(Patch.LINEN, Patch.PETALS), state.forSale())
        assertEquals(emptyList<Move>(), state.offered(bea))
    }

    @Test
    fun aPatchThatFitsNowhereIsNotForSale() {
        val state = game(Quilt(9, leather(0..7), hasTile = true), Quilt(9), Patch.LINEN, Patch.HEARTS)

        assertEquals(listOf(Patch.HEARTS), state.forSale())
    }

    @Test
    fun nothingIsHeldOnceTheGameIsOver() {
        val table = game(Quilt(5), Quilt(5), Patch.LINEN).table

        assertEquals(Patch.LINEN.at(0, 0), table.holding(Patch.LINEN.at(0, 0)))
        assertNull(table.copy(turn = null).holding(Patch.LINEN.at(0, 0)))
    }

    @Test
    fun thePawnGoesToWhereThePatchWasBought() {
        val state = game(Quilt(5), Quilt(5), Patch.LINEN, Patch.HEARTS, Patch.SCALES, Patch.PETALS).sewing(Patch.HEARTS.at(0, 0))

        assertEquals(listOf(Patch.SCALES, Patch.PETALS, Patch.LINEN), state.table.ring)
        assertEquals(Quilt(3, listOf(Patch.HEARTS.at(0, 0)), at = 2), state.quiltOf(ann))
    }

    @Test
    fun whoeverIsBehindPlaysAndOnOneSpaceWhoeverCameLast() {
        fun turnAfterTwoSpaces(other: Int) = game(Quilt(5), Quilt(5, at = other), Patch.HEARTS).sewing(Patch.HEARTS.at(0, 0)).turn

        assertEquals(listOf(bea, ann, ann), listOf(1, 2, 3).map(::turnAfterTwoSpaces))
    }

    @Test
    fun advancingGoesPastTheOtherForAButtonASpace() {
        val state = game(Quilt(0, at = 6), Quilt(5, at = 9), Patch.HEARTS).advancing()

        assertEquals(Quilt(4, at = 10), state.quiltOf(ann))
        assertEquals(bea, state.turn)
    }

    @Test
    fun aQuiltPaysAtEachButtonPassed() {
        val sewn = listOf(Patch.PLAID.at(0, 0), Patch.MOSS.at(0, 5))
        val state = game(Quilt(0, sewn, at = 4), Quilt(0, at = 16)).advancing()

        assertEquals("13 spaces, and twice 4 at 5, 11 and 17", 13 + 3 * 4, state.quiltOf(ann).buttons)
    }

    @Test
    fun whoeverFirstPassesALeatherPatchSewsItOnBeforeGoingOn() {
        val passing = game(Quilt(2, at = 19), Quilt(0, at = 19), Patch.HEARTS).sewing(Patch.HEARTS.at(0, 0))

        assertEquals(20, passing.quiltOf(ann).at)
        assertEquals(listOf(Patch.LEATHER), passing.forSale())
        assertEquals("only the leather patch, and no advancing", 1, passing.offered().size)

        val sewn = passing.sewing(Patch.LEATHER.at(8, 8))
        assertEquals(Quilt(0, listOf(Patch.HEARTS.at(0, 0), Patch.LEATHER.at(8, 8)), at = 21), sewn.quiltOf(ann))
        assertEquals(TimeBoard.leathers.drop(1), sewn.table.leathers)
        assertEquals(bea, sewn.turn)
    }

    @Test
    fun onlyTheFirstToFillSevenBySevenGetsTheTile() {
        val nearly = Quilt(5, leather(1..6, columns = 7) + leather(7..7, columns = 4), at = 3)
        val filled = game(nearly, Quilt(5, at = 9), Patch.HEARTS).sewing(Patch.HEARTS.at(4, 7))
        val second = game(nearly, Quilt(5, at = 9, hasTile = true), Patch.HEARTS).sewing(Patch.HEARTS.at(4, 7))

        assertFalse(nearly.isFilled)
        assertTrue(filled.quiltOf(ann).hasTile)
        assertFalse(second.quiltOf(ann).hasTile)
        assertEquals("time goes on after it", 5, filled.quiltOf(ann).at)
    }

    @Test
    fun theLastSpaceStopsAPatchAndPaysAdvancingOnlyForTheSpacesThereAre() {
        val bought = game(Quilt(9, at = 51), Quilt(9, at = 52), Patch.ROSETTES).sewing(Patch.ROSETTES.at(0, 0))
        val advanced = game(Quilt(9, at = 50), Quilt(9, at = TimeBoard.END)).advancing()

        assertEquals("and its two buttons pay there", Quilt(8, listOf(Patch.ROSETTES.at(0, 0)), at = TimeBoard.END), bought.quiltOf(ann))
        assertEquals(bea, bought.turn)
        assertEquals(12, advanced.quiltOf(ann).buttons)
        assertNull(advanced.turn)
    }

    @Test
    fun scoresAreAsInTheBooklet() {
        fun quilt(buttons: Int, bare: Int, hasTile: Boolean) = Quilt(buttons, List(81 - bare) { Patch.LEATHER.at(it % 9, it / 9) }, TimeBoard.END, hasTile)

        assertEquals(11, Patchwork.score(quilt(14, bare = 5, hasTile = true)))
        assertEquals(14, Patchwork.score(quilt(18, bare = 2, hasTile = false)))
    }

    @Test
    fun aTieGoesToTheFirstAtTheEnd() {
        val state = game(Quilt(0, at = 51), Quilt(2, at = TimeBoard.END)).copy(firstDone = bea).advancing()
        val outcome = checkNotNull(Patchwork.outcome(state))

        assertEquals(state.table.quilts.map(Patchwork::score).distinct().size, 1)
        assertEquals(listOf(setOf(bea), setOf(ann)), outcome.places)
        assertEquals(mapOf(0 to "first to the end"), outcome.tiebreaks)
    }

    @Test
    fun theQuiltsInTheGuideAreSewnAsTheRulesAllow() {
        val quilts = Patchwork.howToPlay(Rules.DEFAULT).flatMap { it.shows?.scenes.orEmpty() }.filter { it.isAllowed != false }
            .flatMap { (it.table.piles.single().pieces.single() as Quilting).quilts }

        for (quilt in quilts) {
            assertEquals("${quilt.laid}", quilt.laid.sumOf { it.shape.size }, quilt.covered.size)
            assertTrue("${quilt.laid}", quilt.laid.all { it.on(Quilt.SIZE) == it })
        }
        assertTrue("one has the tile's square full", quilts.any { it.isFilled })
    }

    /** By a model of the booklet written apart from the rules: from what each seat laid and how it went, over whole games. */
    @Test
    fun wholeGamesAddUp() {
        for (seed in 0L until 60) {
            val random = Random(seed)
            var state = Patchwork.start(2, Rules.DEFAULT, seed)
            val ring = state.table.ring.toMutableList()
            var pawn = 0
            val at = IntArray(2)
            val buttons = intArrayOf(5, 5)
            val leathers = TimeBoard.leathers.toMutableSet()
            var turn = checkNotNull(state.turn).index
            fun Move.Lay.anywhere() = with(shapes.single().placed(set, room).toList().random(random))

            while (state.turn != null) {
                assertEquals("$seed: ${state.said}", turn, state.turn?.index)
                assertEquals(at.toList(), state.table.quilts.map { it.at })
                assertEquals(buttons.toList(), state.table.quilts.map { it.buttons })

                val moves = state.offered(Seat(turn))
                val move = moves.random(random).let { if (it is Move.Lay) it.anywhere() else it }
                val laid = (move as? Move.Lay)?.laid
                val spaces = if (laid == null) minOf(53 - at[turn], at[1 - turn] + 1 - at[turn]) else laid.patch.time

                if (laid != null) {
                    buttons[turn] -= laid.patch.price
                    val bought = (0 until 3).map { (pawn + it) % ring.size }.first { ring[it] == laid.patch }
                    ring.removeAt(bought)
                    pawn = if (ring.isEmpty()) 0 else bought % ring.size
                } else {
                    buttons[turn] += spaces
                }
                state = state.after(move, Seat(turn))

                repeat(spaces) {
                    if (at[turn] == 53) return@repeat
                    at[turn]++
                    if (at[turn] % 6 == 5) buttons[turn] += state.table.quilts[turn].laid.filter { it.patch != Patch.LEATHER }.sumOf { it.patch.buttons }
                    if (leathers.remove(at[turn])) state = state.after((state.offered(Seat(turn)).single() as Move.Lay).anywhere(), Seat(turn))
                }
                if (at[turn] > at[1 - turn] || at[turn] == 53) turn = 1 - turn
            }
            assertEquals(listOf(53, 53), at.toList())
            for (quilt in state.table.quilts) assertEquals(quilt.covered.size, quilt.laid.sumOf { it.shape.size })
        }
    }
}
