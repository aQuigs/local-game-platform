package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.ui.pieces.PieceLook

private const val MOST_ROWS = 3

/** How many more have their places in each row of a rack with several at a time, so that few of those that come or go move the others. */
private const val MORE_ABREAST = 2

private const val LOW = 0.85f

/** Between pieces on a rack of their own, which holds them upright. */
private val Upright = 1.dp

/** How [count] pieces lie on a rack: so many to a row, in as few [rows] as leave each [piece] wide enough, or widest. */
data class RackPlan(private val count: Int, val rows: Int, val piece: Dp, private val look: PieceLook) {
    private val aspect = look.aspect
    private val gap = look.gap
    private val inRow = look.perRow(count, rows)

    val height: Dp get() = (piece * aspect + Gap) * rows - Gap

    /** How far the piece at [index] is across and down from the corner of a rack [width] wide. A last row that is short lies in the middle, but on a rack of several rows. */
    fun place(index: Int, width: Dp): Pair<Dp, Dp> {
        val row = index / inRow
        val here = if (look.tiers == 1) minOf(inRow, count - row * inRow) else inRow
        val left = (width - (piece + gap) * here + gap) / 2

        return left + (piece + gap) * (index % inRow) to (piece * aspect + Gap) * row
    }

    companion object {
        fun of(count: Int, look: PieceLook, width: Dp, height: Dp, sizes: ClosedRange<Dp> = look.inRack(emptyList())): RackPlan {
            val gap = look.gap

            // One that is too low for all its rows has only those it needs
            val tiers = if (height < sizes.endInclusive * look.aspect * look.tiers * LOW) 1 else look.tiers

            return (tiers..MOST_ROWS).map { rows ->
                RackPlan(count, rows, minOf(sizes.endInclusive, (width + gap) / look.perRow(count, rows) - gap, ((height + Gap) / rows - Gap) / look.aspect), look)
            }.maxBy { min(it.piece, sizes.start) }
        }

        private val PieceLook.gap get() = if (rack == null) Gap else Upright

        private fun PieceLook.perRow(count: Int, rows: Int): Int {
            val least = ((count + rows - 1) / rows).coerceAtLeast(1)

            return if (tiers == 1) least else generateSequence(abreast) { it + MORE_ABREAST }.first { it >= least }
        }
    }
}

/** A hand of pieces that cannot lie on each other, no higher than [tallest], with room for those it has yet to draw. One that is laid on the table has no rack of any [color]. */
@Composable
fun Rack(spot: Spot, owner: SeatUi?, touch: Touch?, width: Dp, tallest: Dp, color: Color? = spot.look.rack) {
    val plan = RackPlan.of(spot.shown.size + spot.pile.gaps.size, spot.look, width - HandMargin * 2, tallest, spot.look.inRack(spot.pile.pieces))

    val rack = color?.let { Modifier.rack(it, plan) } ?: Modifier

    PilePieces(spot.pile, spot.shown, owner, touch, plan.piece, rack.size(width, plan.height), countedIn = null, at = { index ->
        plan.place(index, width).let { (x, y) -> Offset(x.toPx(), y.toPx()) }
    })
}

/** A rack of this [color] behind the pieces, with a ledge under each row, or only its shadow if that is transparent. */
private fun Modifier.rack(color: Color, plan: RackPlan) = drawBehind {
    val row = (size.height + Gap.toPx()) / plan.rows
    val ledge = Gap.toPx()
    val corner = CornerRadius(ledge)

    drawRoundRect(lerp(color, Color.Black, 0.35f), Offset(0f, -ledge), Size(size.width, size.height + ledge * 2), corner)
    if (color == Color.Transparent) return@drawBehind

    for (at in 1..plan.rows) {
        val top = row * at - ledge

        drawRoundRect(color, Offset(0f, top), Size(size.width, ledge), corner)
        drawRoundRect(Color.White, Offset(0f, top), Size(size.width, ledge / 4), corner, alpha = 0.35f)
    }
}
