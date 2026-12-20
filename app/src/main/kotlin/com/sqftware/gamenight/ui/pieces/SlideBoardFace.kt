package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.TokenSheet

// All of this is in `slideboard.js` too, on a board so wide
private const val WIDE = 1274f

/** The middle of the first square, how far it is to the next either way, and how large a slide is, and the bulbs around one that is lit. */
private val First = Offset(158f, 110f)
private val Apart = Offset(191f, 187.2f)
private const val SLIDE = 148f
private const val BULBS = 200f

/** Where the button that stops the light is, and how large. */
private val Button = Offset(637f, 584f)
private const val DOME = 118f

private val empty = PictureSheet(R.drawable.bigboard)
private val slides = PictureSheet(R.drawable.showslides, TokenSheet.SHOWSLIDES.columns, TokenSheet.SHOWSLIDES.rows)

private val Base = listOf(Color(0xFFFFE27A), Color(0xFFE0A21C), Color(0xFF8A5A08))
private val Dome = listOf(Color(0xFFFF8A78), Color(0xFFE81C1C), Color(0xFF8E0808))

/** The square there, in widths of the board from its corner, if any. */
internal fun squareAt(at: Offset): Int? = (0 until SlideBoard.SQUARES).firstOrNull { (at * WIDE - middleOf(it)).getDistance() <= Apart.y / 2 }

private fun middleOf(square: Int) = SlideBoard.at(square).let { (column, row) -> First + Offset(Apart.x * column, Apart.y * row) }

/** A [board] as it is [after] so many milliseconds of its light, with the button that stops that if it [hasButton]. */
@Composable
internal fun SlideBoardFace(board: SlideBoard, after: () -> Int, hasButton: Boolean, modifier: Modifier) {
    val under = empty.read(LocalResources.current)
    val sheet = slides.read(LocalResources.current)
    val measurer = rememberTextMeasurer()

    Canvas(modifier) {
        val pixel = size.width / WIDE
        val millis = after()
        val isRunning = board.isRunning
        val lit = if (isRunning) listOf(board.litAt(millis)) else board.lit

        put(empty, under, Rect(Offset.Zero, size))
        for (square in board.slides.indices) {
            val middle = middleOf(square)
            fun draw(change: Int, alpha: Float = 1f) = put(sheet, board.slides[square][board.shown(square, change)], middle * pixel, SLIDE * pixel, alpha)

            if (isRunning) {
                draw(millis / SlideBoard.CHANGE)
                fading(millis).let { if (it > 0) draw(millis / SlideBoard.CHANGE + 1, it) }
            } else {
                put(sheet, board.slides[square][board.slideAt(square, millis)], middle * pixel, SLIDE * pixel)
            }
        }
        for (square in lit) put(sheet, TokenSheet.SHOWSLIDES.run { columns * rows - 1 }, middleOf(square) * pixel, BULBS * pixel)
        if (hasButton) button(measurer, pixel)
    }
}

/** How much is seen of the slides that are next after so many [millis]. */
private fun fading(millis: Int) = 1 - (SlideBoard.CHANGE - millis % SlideBoard.CHANGE) / SlideBoard.FADE.toFloat()

private fun DrawScope.put(sheet: ImageBitmap, picture: Int, middle: Offset, wide: Float, alpha: Float = 1f) =
    TokenSheet.SHOWSLIDES.columns.let { put(slides, sheet, Rect(middle, wide / 2), picture % TokenSheet.ROOM % it, picture % TokenSheet.ROOM / it, alpha) }

/** A dome of red plastic on a base of yellow. */
private fun DrawScope.button(measurer: TextMeasurer, pixel: Float) {
    val at = Button * pixel
    val dome = DOME * pixel
    val words = measurer.measure("STOP", TextStyle(Color.White, (dome * 0.62f).toSp(), FontWeight.Black, fontFamily = Lettering))

    drawCircle(Color.Black, dome * 1.32f, at + Offset(0f, dome * 0.1f), alpha = 0.6f)
    drawCircle(Brush.verticalGradient(Base, at.y - dome * 1.26f, at.y + dome * 1.26f), dome * 1.26f, at)
    drawCircle(Color.Black, dome * 1.05f, at, alpha = 0.45f)
    drawCircle(Brush.radialGradient(Dome, at - Offset(dome * 0.3f, dome * 0.45f), dome * 1.5f), dome, at)
    drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.Transparent), at.y - dome * 0.9f, at.y - dome * 0.3f), at - Offset(dome * 0.6f, dome * 0.9f), Size(dome * 1.2f, dome * 0.6f))
    drawText(words, topLeft = at - Offset(words.size.width / 2f, words.size.height / 2f))
}
