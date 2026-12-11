package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.BoardPictures
import com.sqftware.gamenight.table.Gallows
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.ui.picturesIn
import kotlin.math.abs

/** How wide and tall a sheet is, and in the same measure all that is on it. The page's paper.js has the same. */
private const val WIDE = 100f
private const val HIGH = 90f

private val GallowsAt = Offset(11f, 4f)
private const val GALLOWS_SIZE = 52f
private const val GALLOWS_BOX = 100f

/** Beside the gallows. */
private val MissesAt = Offset(64f, 12f)
private const val MISSES_WIDTH = 30f
private const val MISSES_HEIGHT = 44f
private const val MISSED_LETTER = 6f

/** Under it. */
private val WordAt = Offset(14f, 60f)
private const val WORD_WIDTH = 80f
private const val WORD_LINE = 14f
private const val WORD_LETTER = 7f

/** The most letters that are as large on one line as on two. */
private const val LONGEST = 13

/** How far apart letters are, and lines of them, in their widths. */
private const val PITCH = 1.5f
private const val LINE = 2.3f
private const val LETTER_BOX = 10f

private const val PEN = 0.8f
private const val PEN_MILLIS = 500

private val Sheet = Color(0xFFF6F4EE)
private val Ink = Color(0xFF1E1E26)
private val Rule = Color(0xFFB9CBE0)
private val Margin = Color(0xFFE58AA8)

private val symbols: Map<String, Path> by lazy { picturesIn(BoardPictures.pen).mapValues { it.value.path } }

/** A line on a sheet, by what it is of, and how thick it is. */
private class Inked(val key: String, val line: Path, val thick: Float)

/** Null for what nobody could write, which another device may send. */
private fun inked(symbol: String, key: String, at: Offset, width: Float, box: Float = LETTER_BOX): Inked? = symbols[symbol]?.let { line ->
    val placed = Path().apply {
        addPath(line)
        transform(Matrix().apply {
            translate(at.x, at.y)
            scale(width / box, width / box)
        })
    }

    Inked("$key $symbol", placed, minOf(PEN, width * 0.14f))
}

/** Each with its [mark], which is a blank under it or a line through it. */
private fun letters(text: String, key: String, at: Offset, width: Float, mark: String): List<Inked> = text.flatMapIndexed { index, letter ->
    val left = at + Offset(index * width * PITCH, 0f)

    if (letter == ' ') emptyList() else listOf(mark, "$letter").mapNotNull { inked("PEN_$it", "$key $index", left, width) }
}

private fun word(text: String): List<Inked> {
    val lines = broken(text)
    val width = minOf(WORD_LETTER, WORD_WIDTH / lines.maxOf { it.length } / PITCH)

    return lines.flatMapIndexed { index, line ->
        val across = (WORD_WIDTH - line.length * width * PITCH) / 2
        val down = WORD_LINE * if (lines.size > 1) index.toFloat() else 0.5f

        letters(line, "word $index of ${text.length}", WordAt + Offset(across, down), width, "BLANK")
    }
}

/** In two lines if it is long, though never in the middle of a word, whose end would look like another. */
private fun broken(text: String): List<String> {
    val space = text.indices.filter { text[it] == ' ' }.minByOrNull { abs(it - text.length / 2) }

    return if (space == null || text.length <= LONGEST) listOf(text) else listOf(text.take(space), text.drop(space + 1))
}

/** Side by side while they fit, in letters no wider than [most], if that leaves room for them all. */
private fun misses(texts: List<String>, most: Float = MISSED_LETTER): List<Inked> {
    var at = Offset.Zero
    var line = 0f

    val crossed = texts.flatMapIndexed { index, text ->
        val letter = minOf(most, MISSES_WIDTH / text.length / PITCH)
        val width = text.length * letter * PITCH

        // With some to spare for what a letter that just fits is out by
        if (at.x + width > MISSES_WIDTH + 0.1f) {
            at = Offset(0f, at.y + line)
            line = 0f
        }

        letters(text, "missed $index", MissesAt + at, letter, if (text.length > 1) "STRUCK" else "CROSSED").also {
            at += Offset(width, 0f)
            line = maxOf(line, letter * LINE)
        }
    }

    return if (at.y + line > MISSES_HEIGHT) misses(texts, most * 0.9f) else crossed
}

private fun inked(pieces: List<Piece?>): List<Inked> {
    val (missed, words) = pieces.filterIsInstance<Written>().filter { it.text.isNotEmpty() }.partition { it.isCrossed }
    val gallows = pieces.filterIsInstance<Gallows>().flatMap { (strokes) -> (1..strokes).mapNotNull { inked("GALLOWS_$it", "", GallowsAt, GALLOWS_SIZE, GALLOWS_BOX) } }

    return gallows + misses(missed.map { it.text }) + words.flatMap { word(it.text) }
}

/** A sheet of paper with all that is put down on it, where what is new is seen to be drawn. */
@Composable
fun Paper(pile: PileView, modifier: Modifier = Modifier) {
    val inked = remember(pile.pieces) { inked(pile.pieces) }
    var drawn by remember { mutableStateOf(inked.map { it.key }) }
    val progress = remember(inked) { Animatable(0f) }

    LaunchedEffect(inked) {
        progress.animateTo(1f, tween(PEN_MILLIS))
        drawn = inked.map { it.key }
    }

    val read = (listOf(pile.label) + pile.pieces.filterIsInstance<Written>().map { if (it.isCrossed) "no ${it.text}" else it.text }).joinToString().shown(longest = 200)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = read }
            .shadow(4.dp)
            .background(Sheet, RoundedCornerShape(3.dp))
            .drawBehind {
                scale(size.width / WIDE, Offset.Zero) {
                    for (rule in 0 until 10) {
                        drawLine(Rule, Offset(0f, 13 + rule * 7.5f), Offset(WIDE, 13 + rule * 7.5f), strokeWidth = 0.25f)
                    }
                    drawLine(Margin, Offset(9f, 0f), Offset(9f, HIGH), strokeWidth = 0.3f)

                    for (each in inked) {
                        val effect = if (each.key in drawn) null else each.line.upTo(progress.value)

                        drawPath(each.line, Ink, style = Stroke(each.thick, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
                    }
                }
            },
    )
}

/** Draws so much of it. */
private fun Path.upTo(progress: Float): PathEffect {
    val longest = getBounds().run { width + height } * 2

    return PathEffect.dashPathEffect(floatArrayOf(longest * progress + 0.01f, longest))
}
