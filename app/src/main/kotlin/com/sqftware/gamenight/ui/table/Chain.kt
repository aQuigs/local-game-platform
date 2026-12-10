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

/** From one row to the next, where dominoes that lie across both are still clear of each other. */
private const val ROW = 2 + 2 * BETWEEN

internal const val ALONG = 2f
private const val ACROSS = 1f

/** Where a domino has its middle, and how far it is turned clockwise, in degrees, from standing with its first half up. */
data class Laid(val middle: Offset, val turn: Float) {
    val bounds: Rect get() = centered(middle, if (turn % 180 == 0f) Size(ACROSS, ALONG) else Size(ALONG, ACROSS))

    /** On the other side of the middle of the table. */
    fun opposite() = Laid(-middle, turn + 180)
}

/**
 * A pile of dominoes end to end, measured in widths of one from the middle of the one it lies to the left or right of. The chains
 * on both sides of that one never meet, since the one on the right turns back below it, and the one on the left above.
 */
data class Chain(val pile: PileView, private val direction: Direction) {
    val laid: List<Laid> = chained(pile.pieces.map { (it as? Domino)?.isDouble == true })

    /** Where its first domino goes. */
    val first: Laid get() = chained(listOf(false)).single()

    val bounds: Rect get() = laid.map { it.bounds }.fold(centered(Offset.Zero, Size(2 * REACH, ALONG)), Rect::around)

    private fun chained(doubles: List<Boolean>) = chainedToTheRight(doubles).map { if (direction == Direction.LEFT) it.opposite() else it }
}

/**
 * Dominoes of which some are doubles, to the right of one that lies across. A double lies across too. One with too little room left
 * after it for the next stands on end, half of it below the row, and the next lies under it as the start of a row that goes back the other way.
 */
private fun chainedToTheRight(doubles: List<Boolean>): List<Laid> {
    var end = ACROSS / 2 + BETWEEN
    var row = 0f
    var way = 1
    var turning = false

    return doubles.map { isDouble ->
        val length = if (isDouble && !turning) ACROSS else ALONG

        if (turning || end * way + length + BETWEEN + ACROSS <= REACH) {
            turning = false
            Laid(Offset(end + way * length / 2, row), if (length == ACROSS) 0f else -90f * way).also { end += way * (length + BETWEEN) }
        } else {
            turning = true
            Laid(Offset(end + way * ACROSS / 2, row + (ROW - 1) / 2), turn = 0f).also {
                end += way * ACROSS
                row += ROW
                way = -way
            }
        }
    }
}
