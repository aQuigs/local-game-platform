package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.width
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.ui.pieces.look

/** How much smaller all is for each row it is farther away, and how long a row looks, for how wide it is. The page's slant.js has the same. */
private const val AWAY = 0.03f
private const val LONG = 0.906f

/** How far the sheet goes on past its cells, at its sides and at its ends. */
private const val BESIDE = 0.35f
private const val BEYOND = 0.15f

/** How wide a piece is, for the width of its cell, and for its own width, how far down it reaches from the middle of that. */
private const val ON_SHEET = 0.7f
private const val FOOT = 0.39f

private val Frosted = listOf(Color(0xB3A9C0BE), Color(0x99809B98))
private val Ink = Color(0xFF1C2A38)
private val Pale = Color(0xFFF7F9F8)

/** How far the outline of a square is from its edge, for its width, and how far a dot in its middle reaches. */
private const val APART = 0.045f
private const val DOT = 0.06f

/** A sheet that lies in front of whoever looks at it, from above its near end. All of it is measured in widths of a cell at that end. */
class Slant(private val columns: Int, private val rows: Int) {
    private val length = rows + BEYOND * 2
    private val width = columns + BESIDE * 2

    /** As it is seen. */
    val size = Size(width, up(length))

    private fun scale(away: Float) = 1 / (1 + AWAY * away)

    private fun up(away: Float) = LONG * away * scale(away)

    /** Where [pile] lies in [cell], for cells so wide. One piece on another leaves its front to be seen. */
    fun spread(cell: PilePlace.Cell, pile: PileView, across: Dp): Spread {
        val seen = seen(cell)
        val look = pile.kind.look
        val box = DpRect(across * seen.left, across * seen.top, across * seen.right, across * seen.bottom)
        val piece = box.width / cell.columns * ON_SHEET
        val foot = across * seen.center.y + piece * FOOT

        fun top(level: Int) = foot - piece * (look.aspect + look.rise * level)
        fun levels(pieces: List<Piece?>) = pieces.size + pieces.count { it is Block && it.isTall }

        val all = box.copy(top = min(box.top, top(levels(pile.pieces) - 1)))

        return Spread(all, box, piece, at = { DpOffset((box.width - piece) / 2, top(levels(pile.pieces.take(it))) - all.top) })
    }

    /** Where [cell] is seen, as if it were no narrower at its far side. */
    private fun seen(cell: PilePlace.Cell): Rect {
        val near = BEYOND + rows - cell.row - cell.rows
        val far = near + cell.rows
        val scale = scale((near + far) / 2)
        val left = width / 2 + (cell.column - columns / 2f) * scale

        return Rect(left, size.height - up(far), left + cell.columns * scale, size.height - up(near))
    }

    /** Draws what lies flat as it is seen, for cells so wide. */
    fun lay(cell: Dp): Modifier = Modifier
        .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
        .requiredSize(cell * width, cell * length)
        // Drawn once, since so many dashes take a while
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            val matrix = matrix(cell.toPx())

            withTransform({ transform(matrix) }) { this@drawWithContent.drawContent() }
        }
        .background(Brush.verticalGradient(Frosted), RoundedCornerShape(cell * 0.28f))
        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(cell * 0.28f))
        .padding(cell * BESIDE, cell * BEYOND)

    private fun matrix(cell: Float) = Matrix().apply {
        val nearest = 1 + AWAY * length

        this[1, 0] = -AWAY * width / 2
        this[3, 0] = cell * width / 2 * (nearest - 1)
        this[1, 1] = LONG - AWAY * size.height
        this[1, 3] = -AWAY / cell
        this[3, 3] = nearest
    }
}

/** A square, with a dot in it if it is shaded and otherwise a ring, or a goal as wide as the sheet, which points away from the squares. */
internal fun Modifier.printed(cell: PilePlace.Cell, far: Boolean): Modifier = drawBehind {
    val color = if (cell.shade == Shade.LIGHT) Pale else Ink

    if (cell.columns > 1) {
        val (base, tip) = if (far) size.height * 0.94f to size.height * 0.1f else size.height * 0.06f to size.height * 0.9f

        drawPath(size.point(base, tip), color)
    } else {
        drawSquare()
        drawCircle(color, size.width * DOT, style = if (cell.shade == Shade.SHEET) Stroke(1.dp.toPx()) else Fill)
    }
}

private fun DrawScope.drawSquare() = inset(size.width * APART) {
    val ways = with(size.toRect()) { listOf(centerLeft to centerRight, topCenter to bottomCenter, topLeft to bottomRight, bottomLeft to topRight) }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))

    drawRect(Ink, alpha = 0.75f, style = Stroke(1.2.dp.toPx()))
    for ((from, to) in ways) {
        drawLine(Ink, from, to, 1.dp.toPx(), alpha = 0.4f, pathEffect = dashes)
    }
}
