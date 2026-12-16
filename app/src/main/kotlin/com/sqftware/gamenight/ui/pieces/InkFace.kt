package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.sqftware.gamenight.table.BoardPictures
import com.sqftware.gamenight.table.Initial
import com.sqftware.gamenight.table.Line
import com.sqftware.gamenight.table.Pen
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.picturesIn

/** Writing paper, and what a pen leaves on it. The page's paper.js and pieces.js have the same. */
internal val WritingPaper = Color(0xFFF6F4EE)
internal val PenInk = Color(0xFF1E1E26)

/** What a pen draws, by the symbols of board/pen.svg, each in a box ten wide and fourteen tall. */
internal val penned: Map<String, Path> by lazy { picturesIn(BoardPictures.pen).mapValues { it.value.path } }

private const val LETTER_BOX = 10f
private const val LETTER_TALL = 14f

/** Draws so much of it. */
internal fun Path.upTo(progress: Float): PathEffect {
    val longest = getBounds().run { width + height } * 2

    return PathEffect.dashPathEffect(floatArrayOf(longest * progress + 0.01f, longest))
}

/** On a sheet of two cells each way: how wide a line is, how tall the letters of an initial, how far apart they are in their widths, and how wide their strokes. */
private const val LINE = 0.05f
private const val LETTER = 0.4f
private const val PITCH = 1.5f
private const val LETTER_STROKE = 0.04f

/** A pen that lies aslant, or what it has drawn on the board, with so much of that [left] to draw. */
@Composable
internal fun InkFace(piece: Piece?, left: () -> Float, modifier: Modifier) {
    val letters = (piece as? Initial)?.let { LocalWording.current.initial(it.seat) }

    Canvas(modifier) {
        val stroke = { width: Float, path: Path -> Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = path.upTo(1 - left())) }

        when (piece) {
            is Pen -> pen()
            is Line -> {
                val line = Path().apply {
                    if (piece.isAcross) moveTo(0f, size.height / 2) else moveTo(size.width / 2, 0f)
                    if (piece.isAcross) lineTo(size.width, size.height / 2) else lineTo(size.width / 2, size.height)
                }

                drawPath(line, PenInk, style = stroke(size.width * LINE, line))
            }
            is Initial -> {
                val tall = size.height * LETTER
                val wide = tall * LETTER_BOX / LETTER_TALL
                val across = wide * (1 + PITCH * (letters.orEmpty().length - 1))
                val scale = wide / LETTER_BOX

                letters.orEmpty().forEachIndexed { index, letter ->
                    val path = penned["PEN_$letter"] ?: return@forEachIndexed

                    translate((size.width - across) / 2 + index * wide * PITCH, (size.height - tall) / 2) {
                        scale(scale, Offset.Zero) { drawPath(path, PenInk, style = stroke(size.width * LETTER_STROKE / scale, path)) }
                    }
                }
            }
            else -> Unit
        }
    }
}

private val Brass = Color(0xFFC9A14A)
private val BrassEdge = Color(0xFF6B5523)
private val Barrel = Color(0xFFEEF1F5)
private val BarrelEdge = Color(0xFF9AA3B2)

/** A ballpoint pen from its tip at the lower left, in a box a hundred wide. */
private fun DrawScope.pen() = scale(size.width / 100, Offset.Zero) {
    rotate(-45f, Offset(50f, 50f)) {
        val tip = Path().apply {
            moveTo(8f, 50f)
            lineTo(22f, 44.5f)
            lineTo(22f, 55.5f)
            close()
        }

        drawPath(tip, Brass)
        drawPath(tip, BrassEdge, style = Stroke(1.5f, join = StrokeJoin.Round))
        drawCircle(PenInk, 1.8f, Offset(8f, 50f))
        drawRoundRect(Barrel, Offset(22f, 44f), Size(58f, 12f), CornerRadius(2f))
        drawRoundRect(BarrelEdge, Offset(22f, 44f), Size(58f, 12f), CornerRadius(2f), style = Stroke(1.5f))
        drawLine(PenInk, Offset(24f, 50f), Offset(78f, 50f), 2.5f, StrokeCap.Round)
        drawRoundRect(PenInk, Offset(78f, 43f), Size(14f, 14f), CornerRadius(3f))
    }
}
