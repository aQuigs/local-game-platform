package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Triomino
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.sqrt

private val Ivory = listOf(Color(0xFFFFF6E8), Color(0xFFF6E8D3))
private val Edge = Color(0xFFD9C49C)
private val Brass = listOf(Color(0xFFFFF3B8), Color(0xFFC9A227), Color(0xFF7A5C10))

/** How far a number is from the middle of a tile, how tall it is, how wide the pin there is and how thick the tile looks, for its width. */
private const val NUMBER_OUT = 0.29f
private const val NUMBER = 0.28f
private const val PIN = 0.045f
private const val THICK = 0.04f

/** A triangle of equal sides, which points up or down. */
private fun triangle(isUp: Boolean) = GenericShape { size, _ ->
    val (point, base) = if (isUp) 0f to size.height else size.height to 0f
    val corners = listOf(Offset(size.width / 2, point), Offset(size.width, base), Offset(0f, base))
    val round = size.width * TriominoLook.corner

    corners.forEachIndexed { index, corner ->
        fun toward(other: Offset) = corner + (other - corner) * (round / (other - corner).getDistance())
        val (start, end) = toward(corners[(index + 2) % 3]) to toward(corners[(index + 1) % 3])

        if (index == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
        quadraticTo(corner.x, corner.y, end.x, end.y)
    }
}

private val Up = triangle(isUp = true)
private val Down = triangle(isUp = false)

internal object TriominoLook : PieceLook(R.string.tiles, aspect = sqrt(3f) / 2, corner = 0.06f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val rack get() = Color(0xFF4A3A2C)
    override val inRack get() = 60.dp
    override val tiers get() = 2
    override val abreast get() = 5
    override val pick get() = R.string.table_pick_tile

    override fun cut(isTurned: Boolean): Shape = if (isTurned) Down else Up

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val tile = piece as? Triomino
        val shape = cut(isTurned = tile?.isUp == false)
        val text = rememberTextMeasurer()
        val shade = LocalTableColors.current.dimmed

        Canvas(modifier.size(width, width * aspect).clearAndSetSemantics { if (speaks) contentDescription = tile?.let { "Tile $it" } ?: "Hidden tile" }) {
            val path = (shape.createOutline(size, layoutDirection, this) as Outline.Generic).path

            drawSlab(path)
            if (tile != null) drawNumbers(tile, text)
            if (dimmed) drawPath(path, shade)
        }
    }
}

/** Thick, as seen from a little to this side of it. */
private fun DrawScope.drawSlab(path: Path) {
    val thick = size.width * THICK

    drawPath(Path().apply { addPath(path, Offset(0f, thick)) }, Edge)
    drawPath(path, Brush.verticalGradient(Ivory))
    drawPath(path, Edge, style = Stroke(size.width * 0.02f))
}

/** Each with its foot in a corner, around a brass pin. */
private fun DrawScope.drawNumbers(tile: Triomino, text: TextMeasurer) {
    val middle = Offset(size.width / 2, size.height * if (tile.isUp) 2 / 3f else 1 / 3f)
    val pin = size.width * PIN
    val style = TextStyle(Ink, (size.width * NUMBER).toSp(), FontWeight.Bold)

    tile.numbers.forEachIndexed { index, number ->
        val drawn = text.measure("$number", style)

        rotate((if (tile.isUp) 180f else 120f) + 120f * index, middle) {
            drawText(drawn, topLeft = middle + Offset(-drawn.size.width / 2f, size.width * NUMBER_OUT - drawn.size.height / 2f))
        }
    }
    drawCircle(Brush.radialGradient(Brass, middle - Offset(pin / 3, pin / 3), pin * 1.3f), pin, middle)
}
