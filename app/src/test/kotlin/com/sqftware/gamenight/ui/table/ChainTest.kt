package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dominoes that match one after another, from the second half of this one on. No set has two doubles that match. */
internal fun Domino.line(random: Random): Sequence<Domino> = generateSequence(this) { Domino(it.second, (0..6).filter { end -> !it.isDouble || end != it.second }.random(random)) }.drop(1)

class ChainTest {
    private val middles = mapOf(Domino(6, 6) to centered(Offset.Zero, Size(1f, 2f)), Domino(6, 5) to centered(Offset.Zero, Size(2f, 1f)))

    /** A chain to each side of [start], of so many dominoes that match, and all the others. */
    private fun chains(seed: Long, start: Domino = Domino(6, 6)): List<Chain> {
        val random = Random(seed)
        val sizes = random.nextInt(28).let { listOf(it, 27 - it) }

        return listOf(Direction.LEFT to Domino(start.second, start.first), Direction.RIGHT to start).zip(sizes) { (direction, from), size -> chain(direction, from.line(random).take(size).toList(), start) }
    }

    private fun chain(direction: Direction, tiles: List<Domino>, start: Domino? = null) = Chain(PileView(PileId("$direction"), "", PileLayout.CHAIN, tiles, kind = PieceKind.DOMINO), direction, start)

    /** The middle of the [first][Domino.first] half of a domino, or of the other. */
    private fun Laid.half(first: Boolean): Offset {
        val radians = turn * PI.toFloat() / 180
        val up = Offset(sin(radians), -cos(radians)) / 2f

        return middle + if (first) up else -up
    }

    private val Laid.stands get() = turn % 180 == 0f

    private fun Rect.gapTo(other: Rect) = maxOf(left - other.right, other.left - right, top - other.bottom, other.top - bottom)

    @Test
    fun noDominoLiesOnAnotherNorBeyondTheReachOfTheChain() {
        for ((start, middle) in middles) {
            for (seed in 1L..500) {
                val chains = chains(seed, start)
                val laid = chains.flatMap { it.laid }.map { it.bounds } + middle

                laid.forEachIndexed { index, one -> laid.drop(index + 1).forEach { other -> assertTrue("$start, $seed: $one $other", one.gapTo(other) > 0.05f) } }
                assertTrue("$start, $seed", laid.all { it.left >= chains[0].bounds.left && it.right <= chains[0].bounds.right })
            }
        }
    }

    @Test
    fun theHalvesThatMatchAreThoseThatTouch() {
        for (seed in 1L..500) {
            for (chain in chains(seed)) {
                chain.laid.zipWithNext { one, next ->
                    val between = (one.half(first = false) - next.half(first = true)).getDistance()

                    // From the other half of either, unless one lies across and shows the same on both
                    assertTrue("$seed: $one $next", between < 1.7f)
                    assertTrue("$seed: $one $next", between <= (one.half(first = true) - next.half(first = false)).getDistance() + 0.01f)
                }
            }
        }
    }

    @Test
    fun aDoubleStandsAcrossTheMiddleOfItsRowAndTheNextLiesAcrossIt() {
        for (chain in (1L..500).flatMap(::chains)) {
            chain.laid.forEachIndexed { index, double ->
                if (!(chain.pile.pieces[index] as Domino).isDouble) return@forEachIndexed
                val (before, after) = listOf(index - 1, index + 1).map(chain.laid::getOrNull)

                assertTrue("$before $double $after", double.stands && after?.stands != true)
                // Under a corner, it starts a row
                assertTrue("$before $double $after", listOfNotNull(before, after).any { it.middle.y == double.middle.y } || before == null || before.stands && after == null)
            }
        }
    }

    @Test
    fun noDominoMovesOnceItIsLaid() {
        val tiles = chains(seed = 3)[1].pile.pieces.filterIsInstance<Domino>()
        val whole = chain(Direction.RIGHT, tiles).laid

        tiles.indices.forEach { count -> assertEquals(whole.take(count), chain(Direction.RIGHT, tiles.take(count)).laid) }
    }

    @Test
    fun theFirstDominoLiesBesideTheMiddleOnItsOwnSide() {
        assertTrue(chain(Direction.LEFT, emptyList()).first.middle.x < -1)
        assertTrue(chain(Direction.RIGHT, emptyList()).first.middle.x > 1)
        assertEquals(chain(Direction.RIGHT, listOf(Domino(6, 4))).laid.single(), chain(Direction.RIGHT, emptyList()).first)
    }

    @Test
    fun everyChainIsAsWideHoweverLong() = assertEquals(setOf(chain(Direction.LEFT, emptyList()).bounds.width), (1L..50).flatMap(::chains).map { it.bounds.width }.toSet())
}
