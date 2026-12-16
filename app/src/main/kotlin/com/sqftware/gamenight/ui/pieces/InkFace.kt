package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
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

/** How far apart letters are in their widths, and how tall they are. */
internal const val PITCH = 1.5f
private const val TALL = 1.4f
internal const val LETTER_BOX = 10f
internal const val PEN = 0.8f

/** Draws so much of it. */
internal fun Path.upTo(progress: Float): PathEffect {
    val longest = getBounds().run { width + height } * 2

    return PathEffect.dashPathEffect(floatArrayOf(longest * progress + 0.01f, longest))
}

/** A line on a sheet, by what it is of, and how thick it is. */
internal class Inked(val key: String, val line: Path, val thick: Float)

/** Null for what nobody could write, which another device may send. */
internal fun inked(symbol: String, key: String, at: Offset, width: Float, box: Float = LETTER_BOX): Inked? = penned[symbol]?.let { line ->
    val placed = Path().apply {
        addPath(line)
        transform(Matrix().apply {
            translate(at.x, at.y)
            scale(width / box, width / box)
        })
    }

    Inked("$key $symbol", placed, minOf(PEN, width * 0.14f))
}

/** Each with its [mark], if any, which is a blank under it or a line through it. */
internal fun letters(text: String, key: String, at: Offset, width: Float, mark: String? = null): List<Inked> = text.flatMapIndexed { index, letter ->
    val left = at + Offset(index * width * PITCH, 0f)

    if (letter == ' ') emptyList() else listOfNotNull(mark, "$letter").mapNotNull { inked("PEN_$it", "$key $index", left, width) }
}

/** In letters so [tall], around [middle], as paper.js has it. */
private fun centered(text: String, middle: Offset, tall: Float): List<Inked> {
    val width = tall / TALL

    return letters(text, "", middle - Offset(((text.length - 1) * PITCH + 1) * width / 2, tall / 2), width)
}

/** In cells: how wide a line is, and how tall the letters of an initial. */
private const val LINE = 0.1f
private const val LETTER = 0.8f

/** Across or down the middle of two cells each way, from dot to dot. Lazy, since plain JVM tests load this file for its colors and cannot make a path. */
private val Across by lazy {
    Path().apply {
        moveTo(0f, 1f)
        lineTo(2f, 1f)
    }
}
private val Down by lazy {
    Path().apply {
        moveTo(1f, 0f)
        lineTo(1f, 2f)
    }
}

/** A pen that lies aslant, or what it has drawn on the two cells each way of its place, with so much of that [left] to draw. */
@Composable
internal fun InkFace(piece: Piece?, left: () -> Float, modifier: Modifier) {
    val wording = LocalWording.current
    val drawn = remember(piece, wording) {
        when (piece) {
            is Line -> listOf(Inked("line", if (piece.isAcross) Across else Down, LINE))
            is Initial -> centered(wording.initial(piece.seat), Offset(1f, 1f), LETTER)
            else -> emptyList()
        }
    }

    Canvas(modifier) {
        if (piece is Pen) {
            pen()
        } else {
            scale(size.width / 2, Offset.Zero) {
                val unDrawn = left()

                drawn.forEach { drawPath(it.line, PenInk, style = Stroke(it.thick, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = if (unDrawn > 0) it.line.upTo(1 - unDrawn) else null)) }
            }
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
