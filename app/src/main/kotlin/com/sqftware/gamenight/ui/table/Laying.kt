package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.LayingBoard
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import kotlin.math.roundToInt

// How shapes are held over a board and laid on it, whichever board that is, as in the page's laying.js

/** How far over a finger a shape from beside a board is held, so that it shows where it would lie. */
private val AboveFinger = 40.dp

/** How far a raised shape is over what it is held over. */
private val Raised = 5.dp

private val Shade = Color(0x47000000)
private val Soft = Color(0x1C000000)

/** Whether shapes are laid on it, which are turned and flipped over it by buttons. */
internal val PileView.isLaidOn: Boolean get() = pieces.singleOrNull() is LayingBoard

/** The squares of a [board], so many of them, [size], each way within its [rim], that shapes are laid on. */
internal class LayingGrid(val board: Rect, rim: Float, private val size: Int, density: Density) {
    private val aboveFinger = with(density) { AboveFinger.toPx() }

    val floor = board.deflate(rim)
    val unit = floor.width / size

    fun corner(x: Int, y: Int) = floor.topLeft + Offset(x * unit, y * unit)

    fun corner(laid: Laid) = corner(laid.x, laid.y)

    /** Where a finger holds what it brings from beside the board: over it, so that it shows. */
    fun over(finger: Offset, laid: Laid): Laid = around(finger - Offset(0f, aboveFinger + laid.rows / 2f * unit), laid)

    fun around(finger: Offset, laid: Laid): Laid = ((finger - floor.topLeft) / unit).let { laid.copy(x = (it.x - laid.columns / 2f).roundToInt(), y = (it.y - laid.rows / 2f).roundToInt()).on(size) }

    fun moved(laid: Laid, by: Offset): Laid = laid.copy(x = laid.x + (by.x / unit).roundToInt(), y = laid.y + (by.y / unit).roundToInt()).on(size)

    /** Whether a finger is on it, or close by. */
    fun touches(finger: Offset, laid: Laid) = laid.shape.boxed(laid.lie, corner(laid), unit).distanceTo(finger) < unit / 2
}

/** Where all of a board goes in the room there is, with what is beside it to be laid. */
internal interface LayingPlan {
    val grid: LayingGrid

    /** What a finger there picks up. */
    fun at(finger: Offset): Laid?
}

/** What was [held] last, which is not shown on its way once it is laid: it was there already. */
@Composable
internal fun rememberLast(held: Laid?): Laid? = remember { arrayOfNulls<Laid>(1) }.also { if (held != null) it[0] = held }[0]

private fun Laid.isOne(other: Laid?) = set == other?.set && shape == other.shape

internal fun Polyomino.boxed(lie: Int, corner: Offset, unit: Float) = squares(lie).let { squares -> Rect(corner, Size((squares.maxOf { it.column } + 1) * unit, (squares.maxOf { it.row } + 1) * unit)) }

internal fun Rect.distanceTo(point: Offset) = (point - Offset(point.x.coerceIn(left, right), point.y.coerceIn(top, bottom))).getDistance()

/**
 * Lets a finger pick up any shape that is [there] beside the [board] of [pile], where [planned] has it, for the seat it is [of]. What is now [held] over that, a finger
 * moves, turns by a touch, and puts back by a touch where it came from. A touch that [looks] at something else, as it then says, does nothing more. Whoever cannot see it is
 * told where it is held, and may pick them up by name.
 */
@Composable
internal fun <P : LayingPlan> Modifier.laying(
    pile: PileView,
    board: LayingBoard,
    ui: TableUi,
    touches: Touches,
    held: Laid?,
    there: Map<String, Laid>,
    of: (Laid) -> Seat,
    planned: (Size, Density) -> P,
    looks: P.(Offset) -> Boolean = { false },
): Modifier {
    val holds by rememberUpdatedState(held)
    val hold by rememberUpdatedState { laid: Laid? ->
        (laid ?: held)?.let { touches.onChoose(of(it), laid?.let { Move.Lay(pile.id, it.set, laid = it) }) }
        Unit
    }
    val turnHeld by rememberUpdatedState { held?.let(of)?.let { touches.onChoose(it, touches.offers[it]?.holding(Laid::turned)) } }
    val plannedNow by rememberUpdatedState(planned)
    val looksNow by rememberUpdatedState(looks)
    val thereNow by rememberUpdatedState(there.values)

    val handling = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val plan = plannedNow(Size(size.width.toFloat(), size.height.toFloat()), this)
            val grid = plan.grid
            if (plan.looksNow(down.position)) return@awaitEachGesture

            val before = holds
            val touched = plan.at(down.position)?.takeIf { thereNow.any(it::isOne) }
            val isNew = touched != null && !touched.isOne(before)
            val moved = if (isNew) touched else before
            if (moved == null || touched == null && !grid.board.contains(down.position)) return@awaitEachGesture

            if (isNew) hold(grid.over(down.position, moved))
            down.consume()

            var isDragged = false
            do {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture

                isDragged = isDragged || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                if (isDragged) {
                    // Another finger may have turned it since
                    val now = holds?.takeIf(moved::isOne) ?: moved

                    hold(if (touched == null) grid.moved(moved.lying(now.lie), change.position - down.position) else grid.over(change.position, now))
                }
                change.consume()
            } while (change.pressed)

            if (isDragged || isNew) return@awaitEachGesture
            if (touched == null && grid.touches(down.position, moved)) turnHeld() else hold(if (touched == null) grid.around(down.position, moved) else null)
        }
    }

    val heldAt = held?.run { stringResource(R.string.table_held_at, there.entries.firstOrNull { (_, laid) -> laid.isOne(held) }?.key ?: shape.name, y + 1, x + 1) }
    val ways = listOf(R.string.table_to_left, R.string.table_to_right, R.string.table_up, R.string.table_down, R.string.table_put_back).map { stringResource(it) }

    return semantics {
        if (heldAt != null) stateDescription = heldAt
        customActions = if (held != null) {
            ways.zip(listOf(held.copy(x = held.x - 1), held.copy(x = held.x + 1), held.copy(y = held.y - 1), held.copy(y = held.y + 1), null)) { name, to -> doing(name) { hold(to?.on(board.size)) } }
        } else {
            there.map { (name, laid) -> doing(name) { hold(laid.run { copy(x = (board.size - columns) / 2, y = (board.size - rows) / 2) }) } }
        }
    }
        .systemGestureExclusion()
        .then(if (ui.isExample) Modifier else handling)
}

private fun doing(name: String, action: () -> Unit) = CustomAccessibilityAction(name) {
    action()
    true
}

/** Draws the shade under these [squares], from their [corner], softer and farther down under what [isRaised]. */
internal fun DrawScope.shaded(squares: List<Square>, corner: Offset, unit: Float, isRaised: Boolean, alpha: Float = 1f) {
    val raised = Raised.toPx()

    fun shade(aside: Offset, wider: Float, color: Color) =
        drawPath(Path().apply { for (square in squares) addRect(Rect(corner + Offset(square.column * unit, square.row * unit) + aside, Size(unit, unit)).inflate(wider)) }, color, alpha)

    if (isRaised) for (soft in 0..5) shade(Offset(raised / 2, raised), raised * soft / 5, Soft) else shade(Offset(unit * 0.03f, unit * 0.08f), 0f, Shade)
}

/** Draws [box] with its corners so [round], and its shade so far [down]. */
internal fun DrawScope.slab(box: Rect, color: Color? = null, round: Dp = 4.dp, down: Dp = 3.dp) {
    val corner = CornerRadius(round.toPx())

    drawRoundRect(Shade, box.topLeft + Offset(0f, down.toPx()), box.size, corner)
    if (color != null) drawRoundRect(color, box.topLeft, box.size, corner)
}

/** Draws all around these [squares], from their [corner]. */
internal fun DrawScope.outlined(squares: List<Square>, corner: Offset, unit: Float, color: Color, width: Dp, dashes: PathEffect? = null, alpha: Float = 1f) =
    drawPath(edges(squares, corner, unit), color, alpha, Stroke(width.toPx(), cap = StrokeCap.Square, pathEffect = dashes))

/** The dashes around where something was, before it was picked up. */
internal fun DrawScope.dashes(): PathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))

/** All around [squares], and none of what is between two of them. */
private fun edges(squares: List<Square>, corner: Offset, unit: Float) = Path().apply {
    fun line(square: Square, from: Offset, to: Offset) = (corner + Offset(square.column * unit, square.row * unit)).let {
        moveTo(it.x + from.x * unit, it.y + from.y * unit)
        lineTo(it.x + to.x * unit, it.y + to.y * unit)
    }

    for (square in squares) {
        if (square.copy(row = square.row - 1) !in squares) line(square, Offset(0f, 0f), Offset(1f, 0f))
        if (square.copy(row = square.row + 1) !in squares) line(square, Offset(0f, 1f), Offset(1f, 1f))
        if (square.copy(column = square.column - 1) !in squares) line(square, Offset(0f, 0f), Offset(0f, 1f))
        if (square.copy(column = square.column + 1) !in squares) line(square, Offset(1f, 0f), Offset(1f, 1f))
    }
}
