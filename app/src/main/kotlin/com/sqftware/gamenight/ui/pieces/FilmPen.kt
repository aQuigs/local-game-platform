package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextMotion

/** How many pixels high letters are measured, to be drawn at any size from that: each size of a word that grows would be measured anew, and small ones unevenly. */
internal const val MEASURED = 100f

private val Gold = listOf(Color(0xFFFFFBD0), Color(0xFFFFD83A), Color(0xFFE07A00))
private val Brown = Color(0xFF4A1500)

/** Draws what a film shows on a [scope] whose units are the film's pixels, each so many of its own, a [pixel]. What goes on by itself is as it is [now], in milliseconds. */
internal open class FilmPen(val scope: DrawScope, private val pixel: Float, private val images: Map<PictureSheet, ImageBitmap>, private val measurer: TextMeasurer, val now: Float = 0f) {
    fun put(sheet: PictureSheet, at: Rect, column: Int = 0, row: Int = 0, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode, colorFilter: ColorFilter? = null) =
        scope.putIn(pixel, sheet, images.getValue(sheet), at, column, row, alpha, blendMode, colorFilter)

    /** The [picture] of a sheet that comes so far along its rows, over and over. */
    fun nth(sheet: PictureSheet, at: Rect, picture: Int, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode, colorFilter: ColorFilter? = null) =
        sheet.cell(picture).let { (column, row) -> put(sheet, at, column, row, alpha, blendMode, colorFilter) }

    /** [words] as high as [MEASURED], and where in them the point is that they are drawn at, so far [along] and halfway down. */
    fun measured(words: String, style: TextStyle, along: Float): Pair<TextLayoutResult, Offset> = with(scope) {
        // Laid out as for text that moves, or its letters would keep to whole pixels at the size measured, unevenly at any other
        val layout = measurer.measure(words, style.copy(fontSize = MEASURED.toSp(), textMotion = TextMotion.Animated), softWrap = false, maxLines = 1)
        // Centered as a canvas on the page centers it: by how far the font rises over its baseline and falls under it, shared out over an em
        val baseline = layout.firstBaseline
        val high = layout.getLineBottom(0)

        layout to Offset(layout.size.width * along, baseline - MEASURED * (2 * baseline - high) / (2 * high))
    }

    /** Letters shaded from their top down, with a dark edge, so far [along] them at [x], and narrower where they would take up more than the [most]. */
    fun gilt(
        words: String,
        x: Float,
        y: Float,
        size: Float,
        colors: List<Color> = Gold,
        edge: Color = Brown,
        weight: Int = 900,
        along: Float = 0.5f,
        most: Float = Float.MAX_VALUE,
        alpha: Float = 1f,
        isSlanted: Boolean = false,
    ) = with(scope) {
        if (size < 2) return@with

        val (layout, middle) = measured(words, TextStyle(fontWeight = FontWeight(weight), fontStyle = if (isSlanted) FontStyle.Italic else FontStyle.Normal, fontFamily = Lettering), along)
        val grown = size / MEASURED
        val narrowed = minOf(1f, most / (layout.size.width * grown))
        // Shaded about where it is said to be, which the letters are a little under
        val shade = Brush.verticalGradient(colors, middle.y - MEASURED * 0.46f, middle.y + MEASURED * 0.34f)

        translate(x, y + size * 0.06f) {
            scale(grown * narrowed, grown, Offset.Zero) {
                drawText(layout, edge, -middle, alpha, drawStyle = Stroke(MEASURED * 0.14f, join = StrokeJoin.Round))
                // Said outright, since a measured layout keeps the stroke it was last drawn with
                drawText(layout, shade, -middle, alpha, drawStyle = Fill)
            }
        }
    }
}
