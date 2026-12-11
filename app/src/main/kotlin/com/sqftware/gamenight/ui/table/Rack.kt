package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.ui.pieces.PieceLook

/** How wide a piece on a rack may be before it is worth another row. */
private val Enough = 36.dp

private const val MOST_ROWS = 2

/** How [count] pieces lie on a rack: so many to a row, in as few [rows] as leave each [piece] wide enough, or widest. */
data class RackPlan(private val count: Int, val rows: Int, val piece: Dp, private val aspect: Float) {
    private val inRow = perRow(count, rows)

    val height: Dp get() = (piece * aspect + Gap) * rows - Gap

    /** How far the piece at [index] is across and down from the corner of a rack [width] wide. A last row that is short lies in the middle. */
    fun place(index: Int, width: Dp): Pair<Dp, Dp> {
        val row = index / inRow
        val here = minOf(inRow, count - row * inRow)
        val left = (width - (piece + Gap) * here + Gap) / 2

        return left + (piece + Gap) * (index % inRow) to (piece * aspect + Gap) * row
    }

    companion object {
        fun of(count: Int, look: PieceLook, width: Dp, height: Dp): RackPlan = (1..MOST_ROWS).map { rows ->
            RackPlan(count, rows, minOf(look.inRack, (width + Gap) / perRow(count, rows) - Gap, ((height + Gap) / rows - Gap) / look.aspect), look.aspect)
        }.maxBy { min(it.piece, Enough) }

        private fun perRow(count: Int, rows: Int) = ((count + rows - 1) / rows).coerceAtLeast(1)
    }
}

/** A hand of pieces that cannot lie on each other, no higher than [tallest], with room for those it has yet to draw. */
@Composable
fun Rack(spot: Spot, owner: SeatUi?, touch: Touch?, width: Dp, tallest: Dp) {
    val plan = RackPlan.of(spot.shown.size + spot.pile.gaps.size, spot.look, width - HandMargin * 2, tallest)

    PilePieces(spot.pile, spot.shown, owner, touch, plan.piece, Modifier.size(width, plan.height), countedIn = null, at = { index ->
        plan.place(index, width).let { (x, y) -> Offset(x.toPx(), y.toPx()) }
    })
}
