package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Gallows
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.ui.pieces.Inked
import com.sqftware.gamenight.ui.pieces.LETTER_BOX
import com.sqftware.gamenight.ui.pieces.PEN
import com.sqftware.gamenight.ui.pieces.PITCH
import com.sqftware.gamenight.ui.pieces.PenInk
import com.sqftware.gamenight.ui.pieces.WritingPaper
import com.sqftware.gamenight.ui.pieces.inked
import com.sqftware.gamenight.ui.pieces.letters
import com.sqftware.gamenight.ui.pieces.penned
import com.sqftware.gamenight.ui.pieces.upTo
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

/** How far apart lines of letters are, in their widths. */
private const val LINE = 2.3f

/** A list, which starts below the top and right of the margin. */
private const val LIST_TOP = 4f
private const val LIST_LEFT = 12f

/** How far a word's place goes beside and above its letters, in their widths. */
private const val BESIDE = 0.5f
private const val ABOVE = 0.45f

private const val FIRST_RULE = 13f
private const val RULE = 7.5f
private const val MARGIN = 9f

private const val PEN_MILLIS = 500

private val Rule = Color(0xFFB9CBE0)
private val Margin = Color(0xFFE58AA8)
private val Marker = Color(0xFFFFE9A8)
private val MarkerEdge = Color(0xFFA86F00)

/** A [sign] off the sheet, in a box ten wide and fourteen tall. */
@Composable
internal fun Penned(sign: Char, ink: Color, modifier: Modifier) = Canvas(modifier) {
    scale(size.width / LETTER_BOX, Offset.Zero) { drawPath(penned.getValue("PEN_$sign"), ink, style = Stroke(PEN, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

/** All that is on a sheet, whose rules are from [firstRule] on down, and the [places] of the words of a list. */
private class Page(val inked: List<Inked>, val firstRule: Float = FIRST_RULE, val rule: Float = RULE, val places: List<Rect> = emptyList())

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

/** In columns, on rules as far apart as leaves room for them all on a sheet so [high]. */
private fun listed(words: List<Written>, high: Float): Page {
    fun rows(rule: Float) = ((high - LIST_TOP) / rule).toInt().coerceAtLeast(1)
    fun widths(rule: Float) = words.chunked(rows(rule)) { column -> (column.maxOf { it.text.length } + 1) * rule / LINE * PITCH }

    val rule = generateSequence(RULE) { it * 0.9f }.first { LIST_LEFT + widths(it).sum() <= WIDE }
    val lefts = widths(rule).runningFold(LIST_LEFT, Float::plus)
    val letter = rule / LINE
    val corners = words.indices.map { Offset(lefts[it / rows(rule)], LIST_TOP + it % rows(rule) * rule) }
    // By its word and not its place, for those that close up as one is taken off not to be written anew
    val inked = words.zip(corners).flatMap { (word, at) -> letters(word.text, "line ${word.text}", at, letter, if (word.isCrossed) "STRUCK" else null) }
    val places = words.zip(corners).map { (word, at) -> Rect(at - Offset(BESIDE, ABOVE) * letter, Size((word.text.length * PITCH + BESIDE) * letter, rule)) }

    return Page(inked, LIST_TOP + letter * 1.7f, rule, places)
}

private fun drawn(pieces: List<Piece?>): Page {
    val (missed, words) = pieces.filterIsInstance<Written>().filter { it.text.isNotEmpty() }.partition { it.isCrossed }
    val gallows = pieces.filterIsInstance<Gallows>().flatMap { (strokes) -> (1..strokes).mapNotNull { inked("GALLOWS_$it", "", GallowsAt, GALLOWS_SIZE, GALLOWS_BOX) } }

    return Page(gallows + misses(missed.map { it.text }) + words.flatMap { word(it.text) })
}

/** A sheet with a gallows on it, and the word it is drawn for. */
internal val GallowsSheet = Whole(HIGH / WIDE) { pile, _, touches, modifier -> Sheet(pile, remember(pile.pieces) { drawn(pile.pieces) }, touches.piles[pile.id], modifier) }

/** One with a list of words, each of which may be picked. */
internal val WordSheet = Whole(aspect = 0.42f, share = 0.3f) { pile, _, touches, modifier ->
    BoxWithConstraints(modifier) {
        val high = WIDE * (maxHeight / maxWidth)
        val unit = maxWidth / WIDE
        val words = pile.pieces.filterIsInstance<Written>()
        val page = remember(pile.pieces, high) { listed(words, high) }
        val touch = touches.piles[pile.id]

        Sheet(pile, page, touch as? Touch.Whole, Modifier.fillMaxSize())
        if (touch is Touch.Pieces) {
            page.places.forEachIndexed { position, place ->
                if (!touch.offer.canTouch(pile.id, position)) return@forEachIndexed

                val marked = if (touch.offer.isPicked(pile.id, position)) Modifier.marked() else Modifier

                Box(Modifier.offset(unit * place.left, unit * place.top).size(unit * place.width, unit * place.height).testTag(pieceTag(pile.id, position)).semantics { contentDescription = words[position].text.shown(longest = Move.Write.LONGEST) }.then(marked).toPick(touch, pile, position))
            }
        }
    }
}

/** As with a marker, which leaves the ink as dark, and within its own line, for the words close above and below to be read. */
private fun Modifier.marked() = drawBehind {
    val corner = CornerRadius(3.dp.toPx())

    drawRoundRect(Marker, cornerRadius = corner, blendMode = BlendMode.Multiply)
    drawRoundRect(MarkerEdge, cornerRadius = corner, style = Stroke(2.dp.toPx()))
}

private fun keysOf(inked: List<Inked>) = inked.map { it.key }.toSet()

/** What was last put on a sheet. */
private class LastPage(inked: List<Inked>) {
    var keys = keysOf(inked)
}

/** A sheet of paper, where what is new on it is seen to be drawn. */
@Composable
private fun Sheet(pile: PileView, page: Page, touch: Touch?, modifier: Modifier) {
    val inked = page.inked
    val last = remember { LastPage(inked) }
    // Even what the pen was not yet done with, for a quick hand not to have it drawn over again
    val drawn = remember(inked) { last.keys.also { last.keys = keysOf(inked) } }
    val progress = remember(inked) { Animatable(0f) }

    LaunchedEffect(inked) { progress.animateTo(1f, tween(PEN_MILLIS)) }

    val read = (listOf(pile.label) + pile.pieces.filterIsInstance<Written>().map { if (it.isCrossed) "no ${it.text}" else it.text }).joinToString().let(Move.Write::readable).shown(longest = 200)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = read }
            .then(if (touch is Touch.Whole) Modifier.touched(touch, pile, card = 0.dp) else Modifier)
            .shadow(4.dp)
            .background(WritingPaper, RoundedCornerShape(3.dp))
            .drawBehind {
                if (size.isEmpty()) return@drawBehind

                val high = WIDE * size.height / size.width

                scale(size.width / WIDE, Offset.Zero) {
                    for (rule in generateSequence(page.firstRule) { it + page.rule }.takeWhile { it < high - 2 }) {
                        drawLine(Rule, Offset(0f, rule), Offset(WIDE, rule), strokeWidth = 0.25f)
                    }
                    drawLine(Margin, Offset(MARGIN, 0f), Offset(MARGIN, high), strokeWidth = 0.3f)

                    for (each in inked) {
                        val effect = if (each.key in drawn) null else each.line.upTo(progress.value)

                        drawPath(each.line, PenInk, style = Stroke(each.thick, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
                    }
                }
            },
    )
}
