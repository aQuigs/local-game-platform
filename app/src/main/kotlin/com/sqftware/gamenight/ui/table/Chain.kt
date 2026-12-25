package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.TableView

/** How far to each side a line goes, in widths of a domino. It is the same however long the line is, for its dominoes to stay as large. */
private const val REACH = 5.75f

/** Between one domino and the next. */
internal const val BETWEEN = 0.08f

/** The least between two that do not follow one another, which any nearer would look as if they matched. */
private const val CLEAR = 0.4f

internal const val ALONG = 2f
private const val ACROSS = 1f

/** Among four that go out from a domino, how far up and down each has a quarter of the table to itself, unless that lets one close another in. */
private const val QUARTER = 4.8f

/** How far down from the middle a chain keeps while it can, and how much farther it then goes at a time. */
private const val LOW = 3.7f
private const val LOWER = 1.04f

/** How many times it may do that before it turns on a double, and then again. */
private const val LOWEST = 9

/** How many turns it takes back before it goes farther down. */
private const val TAKEN_BACK = 3

/** As good as none, for lengths that were added up another way. */
private const val HAIR = 0.01f

/** Where a domino has its middle, and how far it is turned clockwise, in degrees, from standing with its first half up. */
data class Laid(val middle: Offset, val turn: Float) {
    val bounds: Rect get() = centered(middle, if (turn % 180 == 0f) Size(ACROSS, ALONG) else Size(ALONG, ACROSS))

    /** On the other side of the middle of the table. */
    fun opposite() = Laid(-middle, turn + 180)
}

/** A pile of dominoes end to end as they are [laid], measured in widths of one from the middle of the one they go out from. The [first] goes there, whether or not it has. */
data class Chain(val pile: PileView, val laid: List<Laid>, val first: Laid) {
    /** The room it takes, with some under it, for what lies there not to look like the next in line. */
    val bounds: Rect = (laid + first).map { it.bounds }.fold(centered(Offset.Zero, Size(2 * REACH, ALONG)), Rect::around).run { copy(bottom = bottom + CLEAR) }
}

/** Whether it lies across a chain, as the place for the first one does too. */
internal val Domino?.isAcross: Boolean get() = this == null || isDouble

/**
 * How [piles] of dominoes lie that go out from the [middle] one, as players lay them on a table that is only so wide: a double across its
 * row and the next straight off it, and a turn only where there is no room to go on. The nearest of all come first, so that a chain
 * makes way for what was there before it.
 */
private fun chainsFrom(middle: Domino?, piles: List<PileView>): List<Chain> {
    val chains = chaining(middle, piles, QUARTER).takeIf { chains -> chains.none { it.isStuck } } ?: chaining(middle, piles, quarter = Float.POSITIVE_INFINITY)

    return chains.map { Chain(it.pile, it.laid, it.first) }
}

private fun chaining(middle: Domino?, piles: List<PileView>, quarter: Float): List<Chaining> {
    val isAmongFour = piles.any { it.direction.isUpright }
    val chains = piles.map { Chaining(it, middle, quarter.takeIf { isAmongFour }) }

    for (position in 0 until (piles.maxOfOrNull { it.pieces.size } ?: 0)) {
        for (chain in chains.filter { position < it.pile.pieces.size }) chain.layNext((chains - chain).flatMap { it.seenFrom(chain) })
    }

    return chains
}

internal val PileView.isChained get() = layout == PileLayout.CHAIN && place is PilePlace.Around

/** The chains on the table, by the pile that they go out from. */
val TableView.chains: Map<PileId, List<Chain>> get() = piles.filter { it.isChained }.groupBy { (it.place as PilePlace.Around).pile }.mapValues { (middle, piles) -> chainsFrom(pile(middle)?.pieces?.lastOrNull() as? Domino, piles) }

/** Which way a pile lies from the one that it is around. */
internal val PileView.direction get() = (place as PilePlace.Around).direction

private operator fun Direction.times(by: Float) = Offset(x * by, y * by)

private val Direction.back get() = if (this == Direction.LEFT) Direction.RIGHT else Direction.LEFT

/** How a domino is turned to go that way from its first half to the other. */
private val Direction.turn get() = -90f * x

/** How far they lie apart, to a side or up and down. */
internal fun Rect.gapTo(other: Rect) = maxOf(left - other.right, other.left - right, top - other.bottom, other.top - bottom)

/** The last domino so far, as it is [laid], and [at] the middle of the edge where the next goes on: the [way] the chain goes there, and the way of the [row] that it is in or came from. */
private class End(val laid: Laid, val isDouble: Boolean, val at: Offset, val way: Direction, val row: Direction) {
    val bounds = laid.bounds

    /** With the next one straight on. */
    fun on(isDouble: Boolean): End {
        val length = if (isDouble) ACROSS else ALONG
        val turn = if (!isDouble) way.turn else if (way.isUpright) 90f else 0f

        return End(Laid(at + way * (BETWEEN + length / 2), turn), isDouble, at + way * (BETWEEN + length), way, row)
    }

    /** With the next one going another way, from so far [past] this end and so far to that side of it. */
    private fun turned(way: Direction, past: Float, aside: Float): End {
        val from = at + this.way * past + way * aside

        return End(Laid(from + way * (ALONG / 2), way.turn), isDouble = false, from + way * ALONG, way, row = if (way.isUpright) row else way)
    }

    /** With the next one past this end, its first half beside it. */
    private fun around(way: Direction) = turned(way, BETWEEN + ACROSS / 2, -ACROSS / 2)

    /** With the next one at the side of the last half. */
    private fun aside(way: Direction) = turned(way, -ACROSS / 2, ACROSS / 2 + BETWEEN)

    /** With the next one straight off the end of a double. */
    private fun offEnd() = turned(Direction.DOWN, -ACROSS / 2, ALONG / 2 + BETWEEN)

    /** How the next can lie, the best way first: on along the row, and else back in another under it. Only a double lies across, and only one that [turns] has the next off its end. */
    fun next(isDouble: Boolean, turns: Boolean): List<End> = when {
        isDouble || this.isDouble -> listOfNotNull(on(isDouble), if (turns && !isDouble && !way.isUpright) offEnd() else null)
        way.isUpright -> listOf(row.back, row).flatMap { listOf(aside(it), around(it)) } + on(isDouble = false)
        else -> listOf(on(isDouble = false), around(Direction.DOWN), aside(Direction.DOWN))
    }
}

/** The chain of a [pile], laid one domino after another, among four with a [quarter] so high to itself. One that goes left or up is laid as if it went right or down, with the table turned about. */
private class Chaining(val pile: PileView, middle: Domino?, quarter: Float?) {
    private val isTurnedAbout = pile.direction == Direction.LEFT || pile.direction == Direction.UP
    private val isDown = pile.direction.isUpright
    private val doubles = pile.pieces.map { (it as? Domino)?.isDouble == true }

    private val start = Laid(Offset.Zero, if (middle.isAcross) 0f else -90f).let {
        End(it, middle.isAcross, if (isDown) it.bounds.bottomCenter else it.bounds.centerRight, if (isDown) Direction.DOWN else Direction.RIGHT, row = Direction.RIGHT)
    }

    /** What others have to themselves. */
    private val taken = when {
        quarter == null -> emptyList()
        isDown -> listOf(Rect(ACROSS + CLEAR, 0f, REACH, quarter))
        else -> listOf(Rect(-REACH, ALONG / 2 + BETWEEN, ACROSS / 2, quarter))
    }
    private var ends = listOf(start)
    private var low = LOW

    /** Whether others have closed it in, so that it goes on over them or off the table. */
    var isStuck = false
        private set

    val laid: List<Laid> get() = ends.drop(1).map { seen(it.laid) }
    val first: Laid = seen(start.on(isDouble = false).laid)

    private fun seen(laid: Laid) = if (isTurnedAbout) laid.opposite() else laid

    fun seenFrom(other: Chaining): List<Rect> = laid.map { other.seen(it).bounds }

    /**
     * Lays the next one, clear of [strangers], and the others where they were. Where it has no room, as few as will do are taken back, to be laid
     * another way. The chain goes farther down only where that does not help, and turns on a double only where nothing else does.
     */
    fun layNext(strangers: List<Rect>) {
        val count = ends.size
        val kept = listOf(count) + (count - 1 downTo 1).filter { it == 1 || !doubles[it - 1] && !doubles[it - 2] }.take(TAKEN_BACK)

        /** These [ends] and those after them up to the one numbered [count], in the first way that all have room down to [low]. */
        fun goneOn(ends: List<End>, low: Float, turns: Boolean): List<End>? {
            val others = ends.dropLast(1).map { it.bounds } + strangers + taken
            fun next(isDouble: Boolean) = ends.last().next(isDouble, turns).filter { next -> next.bounds.isOnTable(low) && others.none { it.gapTo(next.bounds) < CLEAR - HAIR } }

            return when {
                ends.size <= count -> next(doubles[ends.size - 1]).firstNotNullOfOrNull { goneOn(ends + it, low, turns) }
                // What goes on from a double has no other place
                ends.last().isDouble && next(isDouble = false).isEmpty() -> null
                else -> ends
            }
        }

        for (turns in listOf(false, true)) for (lower in List(LOWEST) { low + it * LOWER }) {
            ends = kept.firstNotNullOfOrNull { goneOn(ends.take(it), lower, turns) } ?: continue
            low = lower
            return
        }

        isStuck = true
        ends += ends.last().on(doubles[count - 1])
    }

    private fun Rect.isOnTable(low: Float) = left > -REACH - HAIR && right < REACH + HAIR && bottom < low + HAIR
}
