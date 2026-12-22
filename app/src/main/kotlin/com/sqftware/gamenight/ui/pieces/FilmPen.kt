package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextMotion

/** How many pixels high letters are measured, to be drawn at any size from that: each size of a word that grows would be measured anew, and small ones unevenly. */
internal const val MEASURED = 100f

/** Draws what a film shows on a [scope] whose units are the film's pixels, each so many of its own, a [pixel]. */
internal open class FilmPen(val scope: DrawScope, private val pixel: Float, private val images: Map<PictureSheet, ImageBitmap>, private val measurer: TextMeasurer) {
    fun put(sheet: PictureSheet, at: Rect, column: Int = 0, row: Int = 0, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode) =
        scope.putIn(pixel, sheet, images.getValue(sheet), at, column, row, alpha, blendMode)

    /** [words] as high as [MEASURED], and where in them the point is that they are drawn at, so far [along] and halfway down. */
    fun measured(words: String, style: TextStyle, along: Float): Pair<TextLayoutResult, Offset> = with(scope) {
        // Laid out as for text that moves, or its letters would keep to whole pixels at the size measured, unevenly at any other
        val layout = measurer.measure(words, style.copy(fontSize = MEASURED.toSp(), textMotion = TextMotion.Animated), softWrap = false, maxLines = 1)
        // Centered as a canvas on the page centers it: by how far the font rises over its baseline and falls under it, shared out over an em
        val baseline = layout.firstBaseline
        val high = layout.getLineBottom(0)

        layout to Offset(layout.size.width * along, baseline - MEASURED * (2 * baseline - high) / (2 * high))
    }
}
