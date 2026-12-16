package com.sqftware.gamenight.games.perfection

import com.sqftware.gamenight.games.perfection.Perfection.fit
import com.sqftware.gamenight.games.perfection.Perfection.hole
import com.sqftware.gamenight.games.perfection.Perfection.spot
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.inHand
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfectionContractTest : GameContract<PerfectionState>(Perfection)

class PerfectionTest {
    private val ann = Seat(0)
    private val bea = Seat(1)

    private fun racing(players: Int = 2) = Perfection.start(players, Rules.DEFAULT, seed = 1).copy(phase = Phase.RACING)

    /** With the first [count] of the shapes that [seat] has left in their holes. */
    private fun PerfectionState.fitting(seat: Seat, count: Int = 1) = left(seat).take(count).fold(this) { state, shape -> Perfection.making(state, seat, fit(shape)) }

    private fun PerfectionState.seen(seat: Seat) = Perfection.view(this, seat).piles.associate { it.id to it.pieces.singleOrNull() }

    private fun PerfectionState.inHoles(seat: Seat) = seen(seat).let { seen -> Shape.entries.filter { seen[hole(it)] != null } }

    private val PerfectionState.dial get() = (seen(ann).values.first() as Panel).words

    @Test
    fun theTimerStartsOnceEveryoneIsReady() {
        val annReady = Perfection.making(Perfection.start(2, Rules.DEFAULT, seed = 1), ann, Perfection.go)

        assertNull(Perfection.timer(annReady))
        assertEquals(emptyList<Move>(), Perfection.legalMoves(annReady, ann))
        assertEquals(60.seconds, Perfection.timer(Perfection.making(annReady, bea, Perfection.go)))
    }

    @Test
    fun everyoneHasTheSameTray() = assertEquals(racing().seen(ann), racing().seen(bea))

    @Test
    fun theShapesLieTippedOverAndTurnedUntilTheyArePicked() {
        val start = racing()
        val lying = start.lying.map { (shape, turn) -> shape to start.seen(ann)[spot(shape)] as Token }

        assertTrue(lying.map { (_, token) -> token.turn }.distinct().size > Shape.entries.size / 2)
        for ((shape, token) in lying) {
            assertNotEquals(shape.token.picture, token.picture)
            assertEquals(shape.token.copy(turn = token.turn), token.inHand)
        }
    }

    @Test
    fun aShapeGoesFromWhereItLiesToItsHoleOnTheTrayOfItsPlayerAlone() {
        val before = racing()
        val shape = before.left(ann).first()
        val fitted = before.fitting(ann)

        assertEquals(before.seen(ann) + mapOf(spot(shape) to null, hole(shape) to shape.token), fitted.seen(ann))
        assertEquals(before.seen(bea), fitted.seen(bea))
    }

    @Test
    fun anyShapeMayBeTriedInAnyEmptyHole() {
        val fitted = racing().fitting(ann)
        val left = fitted.left(ann)
        val tries = Perfection.tries(fitted, ann)

        assertEquals(left.flatMap { shape -> left.map { fit(shape, into = it) } }, tries.map { it.move })
        assertEquals("That doesn't fit", tries.first().run { refusal(move) })
    }

    @Test
    fun theFirstToFitThemAllWinsAtOnceAndTheDialStopsAtTheirTime() {
        val last = racing().fitting(bea, count = 3).fitting(ann, count = Shape.entries.size - 1)
        val won = Perfection.clocked(last.fitting(ann), ann, took = 41.7.seconds)

        assertNull(Perfection.outcome(last))
        assertTrue(Perfection.isContested(last))
        assertFalse(Perfection.isContested(racing()))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea))), Perfection.outcome(won))
        assertEquals("fits them all in 41 seconds!", Perfection.view(won, bea).notice?.text)
        assertEquals("41", won.dial)
    }

    @Test
    fun onlyThoseWithARivalAreToldHowManyTheyFittedFirst() {
        fun firsts(players: Int) = Perfection.results(racing(players), players, *Shape.entries.map { ann to fit(it) }.toTypedArray()).line("Fitted first")

        assertNull(firsts(players = 1))
        assertEquals(listOf(Shape.entries.size, 0), firsts(players = 2))
    }

    @Test
    fun whenTimeRunsOutEveryShapePopsOutAndTheMostFittedWins() {
        val popped = Perfection.timeUp(racing(players = 3).fitting(bea, count = 4).fitting(ann, count = 2))

        assertEquals(outcomeOf(listOf(setOf(bea), setOf(ann), setOf(Seat(2)))), Perfection.outcome(popped))
        assertEquals(emptyList<Shape>(), popped.inHoles(bea))
        assertEquals("4", Perfection.view(popped, ann).facts.single { it.seats == setOf(bea) }.value)
        assertEquals("Pop! ${bea.named} wins with 4 fitted", Perfection.view(popped, ann).notice?.text)
        assertEquals("60", popped.dial)
    }

    @Test
    fun onlyWhatWasFittedIsThrownAnywhereOnTheBoardAndTheRestStaysWhereItLay() {
        val before = racing().fitting(ann, count = 9)
        val after = Perfection.view(Perfection.timeUp(before), ann).piles.filter { it.pieces.singleOrNull() is Token }
        val (landed, lying) = after.partition { (it.place as PilePlace.Cell).turn != 0 }
        val places = landed.map { it.place as PilePlace.Cell }

        assertEquals(before.fitted[ann.index].map { it.token }.toSet(), landed.map { it.pieces.single() }.toSet())
        assertEquals(before.left(ann).map { spot(it) }.toSet(), lying.map { it.id }.toSet())
        assertTrue(Perfection.view(before, ann).piles.containsAll(lying))
        assertEquals(9, places.distinct().size)
        assertTrue(places.all { it.column + it.columns <= PrintedBoard.PERFECTION.columns && it.row + it.rows <= PrintedBoard.PERFECTION.rows })
    }
}
