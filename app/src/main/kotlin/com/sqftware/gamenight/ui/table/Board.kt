package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.theme.LocalTableColors
import com.sqftware.gamenight.ui.theme.felt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** How long a cell that holds a column may be, in its widths, and how long it is if it can be, for a few pieces to lie clear of each other. */
private val ColumnLength = 3f..7.5f
private const val CLEAR = 5.4f

/** The width worth giving that up for. */
private val Touchable = 28.dp

/** How much of a cell's length a point painted on it takes. */
private const val POINT = 0.92f

private val Frame = 4.dp

/** How much of its row's height a piece thrown onto the board is. */
private const val THROWN = 0.6f

private val Walnut = listOf(Color(0xFF5E3E27), Color(0xFF4A301E))
private val Ridge = Color(0xFF38230F)
private val LightMark = Color(0xFFC9A673)
private val DarkMark = Color(0xFF74382A)

/** A square of maple or of walnut, through which the grain of the board shows. */
private val LightSquare = Color(0xFFE6CB98)
private val DarkSquare = Color(0xFF8A5A36)
private const val INLAID = 0.86f

/** How wide a piece is in a square, for the width of that. */
private const val IN_SQUARE = 0.84f

/** How long the pieces that won hop for, how often and how high, for their height, and how much later each column of them starts. */
private const val HOP_MILLIS = 900
private const val HOPS = 2
private const val HOP = 0.3f
private const val HOP_LATER_MILLIS = 60

/** The piles that lie in the cells of a board. */
class Board(val cells: Map<PilePlace.Cell, PileView>) {
    private val columns = cells.keys.maxOf { it.column } + 1
    private val rows = cells.keys.maxOf { it.row } + 1
    private val hasColumns = cells.values.any { it.layout == PileLayout.COLUMN }
    private val isLined = cells.values.any { it.layout == PileLayout.ROW }
    private val aspect = cells.values.maxOf { it.kind.look.aspect }

    fun isFar(cell: PilePlace.Cell): Boolean = cell.row < rows / 2

    /** The size of a cell in so much room: as wide as it can well be, and then as long. */
    fun cell(width: Dp, height: Dp): DpSize {
        val room = (height - Frame * 2) / rows
        val widest = if (hasColumns) max(room / CLEAR, min(room / ColumnLength.start, Touchable)) else room / aspect
        val across = min((width - Frame * 2) / columns, widest).coerceAtLeast(1.dp)

        return DpSize(across, if (hasColumns) room.coerceIn(across * ColumnLength.start, across * ColumnLength.endInclusive) else across * aspect)
    }

    /** The cell so many columns and rows from the far left corner. */
    fun at(column: Int, row: Int): PileView? = cells.entries.firstOrNull { it.key.column == column && it.key.row == row }?.value

    /** Its size without its frame: cloth to throw dice on is up to twice as deep as a cell, if [height] allows. */
    fun size(cell: DpSize, height: Dp): DpSize {
        val least = cell.height * rows

        return DpSize(cell.width * columns, if (isLined) (height - Frame * 2).coerceIn(least, least + cell.height) else least)
    }

    /** How much of [room] it takes with its frame. */
    fun height(width: Dp, room: Dp): Dp = size(cell(width, room), room).height + Frame * 2
}

@Composable
fun BoardCells(board: Board, seats: List<SeatUi>, touches: Map<PileId, Touch>, modifier: Modifier = Modifier) {
    // In any language, for a piece to be dragged the way the finger goes
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier, Alignment.Center) {
            val size = board.cell(maxWidth, maxHeight)
            val whole = board.size(size, maxHeight)
            val drag = remember(board.cells) { Drag() }

            fun at(cell: PilePlace.Cell, pile: PileView) =
                Modifier.absoluteOffset(size.width * cell.column, size.height * cell.row).size(if (pile.layout == PileLayout.ROW) DpSize(whole.width, whole.height - size.height * cell.row) else size)

            Box(Modifier.background(Ridge, RoundedCornerShape(Gap)).padding(Frame).size(whole).walnut().dragging(drag, board, size, touches), AbsoluteAlignment.TopLeft) {
                // All of them first, since a ring around one pile goes over the cells beside it
                for ((cell, pile) in board.cells) {
                    Box(at(cell, pile).then(if (pile.layout == PileLayout.ROW) Modifier.lined() else Modifier.painted(cell.shade, pile.layout, board.isFar(cell)).glowing(pile.glow[0])))
                }
                for ((cell, pile) in board.cells) {
                    val owner = seats.firstOrNull { it.seat == pile.id.seat }

                    if (pile.layout == PileLayout.ROW) {
                        BoardRow(pile, owner, touches[pile.id], min(size.height * THROWN, TableCard), at(cell, pile))
                    } else {
                        val lifted = if (drag.pile == pile.id) Modifier.zIndex(1f) else Modifier

                        BoardCell(pile, owner, touches[pile.id], size, board.isFar(cell), drag, at(cell, pile).then(lifted).hopping(pile.glow[0], cell.column))
                    }
                }
            }
        }
    }
}

/** A pile in its cell, all of which can be touched for its top piece, since that is the only one that moves. */
@Composable
private fun BoardCell(pile: PileView, owner: SeatUi?, touch: Touch?, size: DpSize, far: Boolean, drag: Drag, modifier: Modifier) {
    val top = pile.pieces.lastIndex
    val touched = (touch as? Touch.Pieces)?.takeIf { it.offer.canTouch(pile.id, top) }
    val isSquare = size.width == size.height
    val width = if (isSquare) size.width * IN_SQUARE else size.width
    val inset = (size.width - width) / 2
    val step = if (top < 1) size.width else min(size.width, (size.height - size.width) / top)

    // Without any of its own, a touch here would go to a cell beside it that has some, so narrow are they
    val touching = modifier.pointerInput(Unit) {}.then(if (touched == null) Modifier else Modifier.clickable(interactionSource = null, indication = null) { touched.onTouch(top) })

    PilePieces(pile, pile.pieces.indices.toList(), owner, touch, width, touching, countedIn = null, at = { index ->
        val along = if (isSquare) inset else if (far) step * index else size.height - size.width - step * index

        Offset(inset.toPx(), along.toPx()) + if (drag.pile == pile.id && index == top) drag.by else Offset.Zero
    })
}

/** A pile that has the rest of the board to itself, in the middle of it. */
@Composable
private fun BoardRow(pile: PileView, owner: SeatUi?, touch: Touch?, piece: Dp, modifier: Modifier) {
    val step = piece + Gap * 2

    Box(modifier, Alignment.Center) {
        PilePieces(pile, pile.pieces.indices.toList(), owner, touch, piece, Modifier.size(step * pile.pieces.size - Gap * 2, piece), countedIn = null, at = { Offset((step * it).toPx(), 0f) })
    }
}

@Composable
private fun Modifier.glowing(glow: Glow?): Modifier {
    val gold = LocalTableColors.current.playable

    return when (glow) {
        null -> this
        Glow.MOVED -> background(gold.copy(alpha = 0.35f))
        Glow.WON -> background(Brush.radialGradient(listOf(gold, gold.copy(alpha = 0.3f))))
    }
}

/** Has the pieces that won hop, in a wave from the left. */
@Composable
private fun Modifier.hopping(glow: Glow?, column: Int): Modifier {
    if (glow != Glow.WON) return this

    val part = remember { Animatable(0f) }
    LaunchedEffect(part) { part.animateTo(1f, tween(HOP_MILLIS, delayMillis = column * HOP_LATER_MILLIS, easing = LinearEasing)) }

    return graphicsLayer { translationY = -size.height * HOP * abs(sin(PI.toFloat() * HOPS * part.value)) }
}

/** Wood with its grain, in the shade of the frame around it. */
private fun Modifier.walnut(): Modifier = drawWithCache {
    val random = Random(seed = 1)
    val grain = generateSequence(0f) { it + random.nextInt(2, 9).dp.toPx() }.takeWhile { it < size.width }.map { it to (random.nextFloat() - 0.6f) * 0.3f }.toList()

    onDrawBehind {
        drawRect(Brush.verticalGradient(Walnut))
        for ((x, tone) in grain) {
            drawLine(if (tone > 0) Color.White else Color.Black, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx(), alpha = abs(tone))
        }
    }
}.innerShadow(RectangleShape, Shadow(radius = 10.dp, color = Color.Black, alpha = 0.5f))

/** Set into the wood and lined with the table's own cloth. */
@Composable
private fun Modifier.lined(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Gap)

    return padding(Frame).felt(scheme.surface, scheme.surfaceVariant, shape).innerShadow(shape, Shadow(radius = 8.dp, color = Color.Black, alpha = 0.6f))
}

private fun Modifier.painted(shade: Shade, layout: PileLayout, far: Boolean): Modifier {
    val color = when (shade) {
        Shade.PLAIN -> return background(rounded(lerp(Ridge, Walnut.first(), 0.4f), Ridge))
        Shade.LIGHT -> LightMark
        Shade.DARK -> DarkMark
    }
    if (layout != PileLayout.COLUMN) {
        val square = if (shade == Shade.LIGHT) LightSquare else DarkSquare

        return background(Brush.linearGradient(listOf(lerp(square, Color.White, 0.06f), lerp(square, Color.Black, 0.08f))), alpha = INLAID)
    }

    return drawWithCache {
        val (base, tip) = if (far) 0f to size.height * POINT else size.height to size.height * (1 - POINT)
        val point = Path().apply {
            moveTo(0f, base)
            lineTo(size.width, base)
            lineTo(size.width / 2, tip)
            close()
        }

        onDrawBehind { drawPath(point, rounded(color, lerp(color, Color.Black, 0.25f))) }
    }
}

/** Lighter along its [middle] than at its [sides]. */
private fun rounded(middle: Color, sides: Color) = Brush.horizontalGradient(0f to sides, 0.35f to middle, 0.65f to middle, 1f to sides)
