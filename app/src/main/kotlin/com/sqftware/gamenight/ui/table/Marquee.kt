package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.width
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.ui.pieces.PosterText
import com.sqftware.gamenight.ui.pieces.SPACE_ASPECT
import com.sqftware.gamenight.ui.pieces.look
import kotlin.math.roundToInt

/** How much of a place what lies there takes up, and how wide the frame of light bulbs is, for the width of a cell. */
private const val IN_SPACE = 0.94f
private const val IN_MIDDLE = 0.9f
private const val BULBS = 0.24f

/** How far the white edge of the board goes into its frame. */
private val Edge = 4.dp

/** What it is printed in: its rim, lines, the light bulbs and what they are on, and the middle. */
private val Rim = Color(0xFF4A0D3A)
private val Outline = Color(0xFFD8487F)
private val Bulb = Color(0xFFF5EDB8)
private val Blue = Color(0xFF232F96)
private val Stage = Color(0xFFE1D301)

/** A board printed white but for its [middle], which is in a frame of light bulbs. */
internal class Marquee(private val middle: List<PilePlace.Cell>) {
    val ground = Ground(Rim, Frame + Edge, SPACE_ASPECT) { Modifier.printed(middle(it), it.width * BULBS) }

    /** Where [pile] lies in the [box] of its [cell]: in the middle of that, which in the middle of the board is less for the frame. */
    fun spread(cell: PilePlace.Cell, pile: PileView, size: DpSize, box: DpRect): Spread {
        val isSpace = cell.shade != Shade.MARQUEE
        val room = if (isSpace) box else box.within(middle(size).inset(size.width * BULBS))
        val aspect = if (isSpace) SPACE_ASPECT else pile.kind.look.aspect
        val many = if (pile.layout == PileLayout.COLUMN) pile.pieces.size.coerceAtLeast(1) else 1
        val piece = min(room.width, room.height / (aspect * many)) * if (isSpace) IN_SPACE else IN_MIDDLE
        val first = DpOffset(room.left - box.left + (room.width - piece) / 2, room.top - box.top + (room.height - piece * aspect * many) / 2)

        return Spread(box, room, piece, at = { DpOffset(first.x, first.y + piece * aspect * if (many > 1) it else 0) })
    }

    private fun middle(size: DpSize) = DpRect(size.width * middle.minOf { it.column }, size.height * middle.minOf { it.row }, size.width * middle.maxOf { it.column + it.columns }, size.height * middle.maxOf { it.row + it.rows })
}

/** What is printed where [pile] lies in the middle of a board: its name, which it lies on, and around one that is squared up an outline. */
@Composable
internal fun MarqueeLabel(pile: PileView, piece: Dp) {
    val outlined = Modifier.size(piece + 4.dp, piece * pile.kind.look.aspect + 4.dp).border(1.dp, Outline).padding(1.dp).border(1.dp, Color.White)

    Box(if (pile.layout == PileLayout.STACK) outlined else Modifier, Alignment.Center) {
        if (pile.pieces.isEmpty() && pile.label.isNotEmpty()) PosterText(pile.label, piece * (if (pile.layout == PileLayout.STACK) 1.35f else 1.85f) / pile.label.length, Color.White)
    }
}

private fun DpRect.inset(by: Dp) = DpRect(left + by, top + by, right - by, bottom - by)

/** White, but for its [middle], which is in a frame of light bulbs so [wide]. */
private fun Modifier.printed(middle: DpRect, wide: Dp): Modifier = drawWithCache {
    val frame = wide.toPx()
    val line = frame * 0.07f
    val outer = middle.toRect()
    val edge = size.toRect().inflate(Edge.toPx())
    val bulbs = outer.deflate(frame * 0.54f)
    val (inRow, inColumn) = listOf(bulbs.width, bulbs.height).map { (it / (frame * 1.15f)).roundToInt() }

    fun DrawScope.fill(part: Rect, color: Color, round: Float, style: DrawStyle = Fill) = drawRoundRect(color, part.topLeft, part.size, CornerRadius(round), style)

    onDrawBehind {
        fill(edge, Color.White, frame * 0.3f)
        fill(edge.deflate(line * 1.5f), Outline, frame * 0.4f, Stroke(line))

        fill(outer, Outline, frame)
        fill(outer.deflate(line), Color.White, frame)
        fill(outer.deflate(line * 2), Blue, frame * 0.8f)
        fill(outer.deflate(frame - line * 2), Color.White, 0f)
        fill(outer.deflate(frame - line), Outline, 0f)
        fill(outer.deflate(frame), Stage, 0f)

        for (each in 0..inRow) {
            for (y in listOf(bulbs.top, bulbs.bottom)) drawCircle(Bulb, frame * 0.28f, Offset(bulbs.left + bulbs.width * each / inRow, y))
        }
        for (each in 1 until inColumn) {
            for (x in listOf(bulbs.left, bulbs.right)) drawCircle(Bulb, frame * 0.28f, Offset(x, bulbs.top + bulbs.height * each / inColumn))
        }
    }
}
