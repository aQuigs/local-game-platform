package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.NumberTile
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.TileColor

private val Ivory = listOf(Color(0xFFFBF6E6), Color(0xFFEFE6CC))
private val Edge = Color(0xFFC9BC98)

/** How far down the tile the middle of its number is, and that of the hollow under it, for its height, and how wide that is, for its width. */
private const val NUMBER_AT = 0.33f
private const val HOLLOW_AT = 0.74f
private const val HOLLOW = 0.48f

internal val TileColor.ink get() = when (this) {
    TileColor.BLACK -> Color(0xFF1D1D1F)
    TileColor.RED -> Color(0xFFC8141E)
    TileColor.BLUE -> Color(0xFF1767B8)
    TileColor.ORANGE -> Color(0xFFF07A12)
}

/** As [Card.spoken][spoken]. */
fun NumberTile?.spoken(): String = if (this == null) "Hidden tile" else "$this".replaceFirstChar(Char::titlecase)

internal object NumberTileLook : PieceLook(R.string.tiles, aspect = 1.36f, corner = 0.1f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val isSorted get() = true
    override val rack get() = Color(0xFF1D3C8F)
    override val sortedBy get() = TileColor.entries.map { it.ink }
    override val tiers get() = 2
    override val pick get() = R.string.table_pick_tile

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val tile = piece as? NumberTile

        CardFrame(isBack = false, width, modifier, tile.spoken().takeIf { speaks }, dimmed, aspect, corner) {
            Canvas(Modifier.matchParentSize()) {
                drawSlab()
                if (tile != null) drawHollow()
                if (tile?.isJoker == true) drawJoker(tile.color.ink)
            }
            tile?.number?.let { Number(it, tile.color.ink, width) }
        }
    }

    @Composable
    private fun Number(number: Int, ink: Color, width: Dp) = Box(Modifier.size(width, width * aspect * NUMBER_AT * 2), Alignment.Center) {
        // Sized from the tile, as a card's rank is from the card
        val size = with(LocalDensity.current) { (width * 0.66f).toSp() }

        Text("$number", Modifier.graphicsLayer { if (number > 9) scaleX = 0.86f }, style = TextStyle(ink, size, FontWeight.Black, lineHeight = size, letterSpacing = size * -0.04f), softWrap = false)
    }
}

/** Thick, as seen from a little to this side of it. */
private fun DrawScope.drawSlab() {
    val corner = CornerRadius(size.width * NumberTileLook.corner)
    val thick = size.width * 0.06f

    drawRect(Edge)
    drawRoundRect(Brush.verticalGradient(Ivory), size = Size(size.width, size.height - thick), cornerRadius = corner)
    drawRoundRect(Edge, size = Size(size.width, size.height - thick), cornerRadius = corner, style = Stroke(size.width * 0.03f), alpha = 0.7f)
}

/** Pressed into the tile, so that its upper rim is in the shade and the lower one in the light. */
private fun DrawScope.drawHollow() {
    val middle = Offset(center.x, size.height * HOLLOW_AT)
    val radius = size.width * HOLLOW / 2

    drawCircle(Brush.verticalGradient(listOf(Color(0xFFDACEAC), Color(0xFFF2EAD2)), middle.y - radius, middle.y + radius), radius, middle)
    drawCircle(Edge, radius, middle, style = Stroke(size.width * 0.015f))
    drawArc(Color(0xFFA99B74), 190f, 160f, useCenter = false, middle - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(size.width * 0.03f), alpha = 0.6f)
}

/** A grinning face in a ring. */
private fun DrawScope.drawJoker(ink: Color) {
    val middle = Offset(center.x, size.height * NUMBER_AT)
    val radius = size.width * 0.31f

    fun line(width: Float) = Stroke(size.width * width, cap = StrokeCap.Round)
    fun arc(x: Float, y: Float, across: Float, down: Float, start: Float, sweep: Float, stroke: Stroke) =
        drawArc(ink, start, sweep, useCenter = false, middle + Offset(radius * (x - across / 2), radius * (y - down / 2)), Size(radius * across, radius * down), style = stroke)

    drawCircle(ink, radius, middle, style = line(0.045f))
    for (side in listOf(-1, 1)) {
        drawCircle(ink, radius * 0.12f, middle + Offset(radius * 0.34f * side, radius * -0.22f))
        arc(0.36f * side, -0.38f, 0.5f, 0.4f, 200f, 140f, line(0.035f))
    }
    arc(0f, 0.02f, 0.24f, 0.36f, 20f, 140f, line(0.035f))
    arc(0f, 0.1f, 1.16f, 1.1f, 15f, 150f, line(0.055f))
    arc(0f, 0.02f, 1.2f, 0.86f, 25f, 130f, line(0.03f))
}
