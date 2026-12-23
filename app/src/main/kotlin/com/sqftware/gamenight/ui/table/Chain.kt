package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.PileView

/**
 * How far to each side a chain goes before it turns back, in widths of a domino. It is the same however long the chain is and
 * whatever room there is for it, so that no domino ever moves once it has been laid.
 */
private const val REACH = 5.75f

/** Between one domino and the next. */
internal const val BETWEEN = 0.08f

internal const val ALONG = 2f
private const val ACROSS = 1f

/** How far a corner's middle is below its row, so that doubles in the next row are clear of those in this one. */
private const val LOWERED = ACROSS / 2 + BETWEEN

/** Where a domino has its middle, and how far it is turned clockwise, in degrees, from standing with its first half up. */
data class Laid(val middle: Offset, val turn: Float) {
    val bounds: Rect get() = centered(middle, if (turn % 180 == 0f) Size(ACROSS, ALONG) else Size(ALONG, ACROSS))

    /** On the other side of the middle of the table. */
    fun opposite() = Laid(-middle, turn + 180)
}

/**
 * A pile of dominoes end to end, measured in widths of one from the middle of the one it lies to the left or right of. The chains
 * on both sides of that one never meet, since the one on the right turns back below it, and the one on the left above. That one, the
 * [middle], lies across them as a double does, or else along them.
 */
data class Chain(val pile: PileView, private val direction: Direction, private val middle: Domino?) {
    val laid: List<Laid> = chained(pile.pieces.map { (it as? Domino)?.isDouble == true })

    /** Where its first domino goes. */
    val first: Laid get() = chained(listOf(false)).single()

    val bounds: Rect get() = laid.map { it.bounds }.fold(centered(Offset.Zero, Size(2 * REACH, ALONG)), Rect::around)

    private fun chained(doubles: List<Boolean>) = chainedToTheRight(doubles, start = (if (middle.isAcross) ACROSS else ALONG) / 2 + BETWEEN).map { if (direction == Direction.LEFT) it.opposite() else it }
}

/** Whether it lies across a chain, as the place for the first one does too. */
internal val Domino?.isAcross: Boolean get() = this == null || isDouble

/**
 * Dominoes of which some are doubles, from [start] on to the right. Every double stands across the middle of its row, with the
 * next one straight off it. So another goes along the row only where a double would still have room after it. If not, it stands on end as
 * the corner, half of it below the row, and the next one under it starts a row that goes back the other way. Right after a double it
 * starts that row itself, under the end of the double.
 */
private fun chainedToTheRight(doubles: List<Boolean>, start: Float): List<Laid> {
    val laid = mutableListOf<Laid>()
    var end = start
    var row = 0f
    var way = 1
    var isCorner = false

    fun hasRoomForADoubleAfterNext(): Boolean {
        val double = Laid(Offset(end + way * (ALONG + BETWEEN + ACROSS / 2), row), turn = 0f).bounds
        // The chain on the other side may have doubles too, which reach down to a row this close under theirs
        val back = if (row > 0 && row < ALONG) (ACROSS + BETWEEN) / 2 else -REACH

        return double.left >= back && double.right <= REACH && laid.none { it.bounds.overlaps(double.inflate(BETWEEN / 2)) }
    }

    doubles.forEachIndexed { index, isDouble ->
        val goesOn = isDouble || hasRoomForADoubleAfterNext()

        if (isCorner || !goesOn && doubles.getOrElse(index - 1) { false }) {
            val above = laid.last().bounds
            end = if (way > 0) above.right else above.left
            row = above.bottom + BETWEEN + (if (isDouble) ALONG else ACROSS) / 2
            way = -way
            isCorner = false
        } else {
            isCorner = !goesOn
        }

        val length = if (isDouble || isCorner) ACROSS else ALONG
        laid += Laid(Offset(end + way * length / 2, if (isCorner) row + LOWERED else row), if (length == ACROSS) 0f else -90f * way)
        end += way * (length + BETWEEN)
    }

    return laid
}
