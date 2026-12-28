package com.sqftware.gamenight.games.pickup

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Shade
import kotlin.math.PI
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** How many cells of the table a card takes up, both across and down, since each of those is as long for its width as a card is. */
private const val CARD = 10
private const val COLUMNS = 66
private const val ROWS = 44
private const val ASPECT = 1.4

/** How much of a card, from its middle out, can lie on another: one that all but misses a corner does not hold it down. */
private const val SOLID = 0.9

/** How many places each card could land, of which it takes the emptiest: left to chance alone, there may be too few to grab for everyone. */
private const val TRIES = 5

/** The middle of the table, where the pack is thrown from. */
internal val middle = cell((COLUMNS - CARD) / 2, (ROWS - CARD) / 2, turn = 0)

private fun cell(column: Int, row: Int, turn: Int) = PilePlace.Cell(column, row, Shade.BARE, CARD, CARD, turn = turn)

@Serializable
private data class Point(val x: Double, val y: Double) {
    /** How far it is along a line at this [angle]. */
    fun along(angle: Double) = x * cos(angle) + y * sin(angle)
}

/** Where a card lies, turned so many degrees clockwise about its middle. */
@Serializable
data class Spot(val column: Int, val row: Int, val turn: Int) {
    val cell get() = cell(column, row, turn)

    @Transient
    private val angle = turn * PI / 180

    /** In card widths from the corner of the table. */
    @Transient
    private val corners = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).map { (right, down) ->
        val x = right * SOLID / 2
        val y = down * SOLID / 2 * ASPECT

        Point(column.toDouble() / CARD + 0.5 + x * cos(angle) - y * sin(angle), (row.toDouble() / CARD + 0.5) * ASPECT + x * sin(angle) + y * cos(angle))
    }

    /** Two cards are clear of each other if a line along a side of either parts them. */
    fun overlaps(other: Spot) = listOf(angle, angle + PI / 2, other.angle, other.angle + PI / 2).none { side ->
        val mine = corners.map { it.along(side) }
        val theirs = other.corners.map { it.along(side) }

        mine.max() <= theirs.min() || theirs.max() <= mine.min()
    }
}

/** The [spots] that the cards of a thrown pack land on, each over those before it. */
@Serializable
data class Heap(val spots: List<Spot>) {
    /** Those that lie over each. */
    @Transient
    private val over = spots.mapIndexed { at, spot -> (at + 1..spots.lastIndex).filter { spot.overlaps(spots[it]) } }

    /** The spots, of those where a card is still [lying], whose card has no other on it. */
    fun clear(lying: Set<Int>) = lying.filter { at -> over[at].none(lying::contains) }

    companion object {
        fun thrown(cards: Int, random: Random): Heap {
            // Never unturned, as only the pack lies
            val anywhere = sequence { while (true) yield(Spot(random.nextInt(COLUMNS - CARD + 1), random.nextInt(ROWS - CARD + 1), random.nextInt(1, 360))) }

            return Heap((1..cards).fold(emptyList()) { landed, _ -> landed + anywhere.filter { it !in landed }.take(TRIES).minBy { landed.count(it::overlaps) } })
        }
    }
}
