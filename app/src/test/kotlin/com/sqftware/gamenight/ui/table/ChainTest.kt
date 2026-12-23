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

    /** A chain to each side of [start], and up and down if [amongFour], of so many dominoes that match, and all the others. */
    private fun chains(seed: Long, start: Domino = Domino(6, 6), amongFour: Boolean = false): List<Chain> {
        val random = Random(seed)
        val directions = if (amongFour) listOf(Direction.LEFT, Direction.RIGHT, Direction.UP, Direction.DOWN) else listOf(Direction.LEFT, Direction.RIGHT)
        val ends = (List(directions.size - 1) { random.nextInt(28) } + listOf(0, 27)).sorted()

        return directions.zip(ends.zipWithNext { from, to -> to - from }) { direction, size ->
            chain(direction, (if (direction == Direction.LEFT) start.turned else start).line(random).take(size).toList(), start, amongFour)
        }
    }

    private fun chain(direction: Direction, tiles: List<Domino>, start: Domino? = null, amongFour: Boolean = false) =
        Chain(PileView(PileId("$direction"), "", PileLayout.CHAIN, tiles, kind = PieceKind.DOMINO), direction, start, amongFour)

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
            for (seed in 1L..1000) {
                val chains = chains(seed, start, amongFour = start.isDouble && seed % 2 == 0L)
                val laid = chains.flatMap { it.laid }.map { it.bounds } + middle

                laid.forEachIndexed { index, one -> laid.drop(index + 1).forEach { other -> assertTrue("$start, $seed: $one $other", one.gapTo(other) > 0.05f) } }
                assertTrue("$start, $seed", laid.all { it.left >= chains[0].bounds.left && it.right <= chains[0].bounds.right })
            }
        }
    }

    @Test
    fun theHalvesThatMatchAreThoseThatTouch() {
        for (seed in 1L..500) {
            for (chain in chains(seed) + chains(seed, amongFour = true)) {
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
        for (chain in (1L..500).flatMap { chains(it) }) {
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

        for ((direction, amongFour) in listOf(Direction.RIGHT to false, Direction.RIGHT to true, Direction.DOWN to true)) {
            fun laid(count: Int) = chain(direction, tiles.take(count), amongFour = amongFour).laid

            tiles.indices.forEach { count -> assertEquals("$direction", laid(tiles.size).take(count), laid(count)) }
        }
    }

    @Test
    fun theFirstDominoLiesBesideTheMiddleOnItsOwnSide() {
        assertTrue(chain(Direction.LEFT, emptyList()).first.middle.x < -1)
        assertTrue(chain(Direction.RIGHT, emptyList()).first.middle.x > 1)
        assertTrue(chain(Direction.UP, emptyList()).first.middle.y < -1)
        assertTrue(chain(Direction.DOWN, emptyList()).first.middle.y > 1)
        assertEquals(chain(Direction.RIGHT, listOf(Domino(6, 4))).laid.single(), chain(Direction.RIGHT, emptyList()).first)
    }

    @Test
    fun everyChainIsAsWideHoweverLong() = assertEquals(setOf(chain(Direction.LEFT, emptyList()).bounds.width), (1L..50).flatMap(::chains).map { it.bounds.width }.toSet())
}
