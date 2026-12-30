package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.ui.LocalWording

/** What is written on one may be whatever another phone sends. */
private const val LONGEST = 300

/**
 * How a panel is drawn, the [ink] of its words, and their share of it: of its width, of its height, and of that above them. What leads up to
 * them is in [leadInk], and is where [lead] has it. It is drawn with how much time is left, from 1 to 0, or whether it ticks, as 1 or 0, or is a [picture] of a [sheet],
 * all of it in one [dye] where it has none of its own, and ringed along its [outline] if it does not fill its cell. As `MAKES` in panels.js.
 */
internal class PanelLook(
    val ink: Color,
    val across: Float,
    val high: Float,
    val above: Float = (1 - high) / 2,
    val lead: Lead = Lead.OVER,
    val leadInk: Color = ink,
    val sheet: PictureSheet? = null,
    val picture: Int = 0,
    val dye: ColorFilter? = null,
    val outline: Shape? = null,
    val weight: FontWeight = FontWeight.Bold,
    val letters: FontFamily = Lettering,
    val draw: DrawScope.(left: Float) -> Unit = {},
)

/** Where what leads up to the words is: over them and smaller, or as large as they are, either beside them, with both in the middle or not, or at the other end. */
internal enum class Lead { OVER, BESIDE, MIDDLE, APART }

internal val PanelMake.look get() = when (this) {
    PanelMake.PLAIN -> Plain
    PanelMake.CLOCK -> Clock
    PanelMake.GOLD_TAPE -> GoldTape
    PanelMake.BLUE_TAPE -> BlueTape
    PanelMake.TORN_PAPER -> TornPaper
    PanelMake.PICKED_PAPER -> PickedPaper
    PanelMake.LIT_PAPER -> LitPaper
}

private val ClockFace = listOf(Color(0xFF3A4C9C), Color(0xFF0B1030))

private val Plain = PanelLook(Color.White, across = 0.96f, high = 0.96f)

// A marker's letters are wider than the ones that words are fitted by
private val GoldTape = tape(Color(0xFFE9BE3F), Ink)
private val BlueTape = tape(Color(0xFF3F5CB8), Color.White)

private fun tape(color: Color, ink: Color) = PanelLook(ink, across = 0.76f, high = 0.9f, weight = FontWeight.Normal, letters = Scrawl) {
    val torn = Path().apply {
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        // Off a roll with teeth
        for (tooth in 1..TEETH) lineTo(size.width - (tooth % 2) * size.height * 0.07f, size.height * tooth / TEETH)
        lineTo(0f, size.height)
        for (tooth in 1..TEETH) lineTo((tooth % 2) * size.height * 0.07f, size.height * (TEETH - tooth) / TEETH)
        close()
    }

    drawPath(torn, color)
    drawPath(torn, Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color.Transparent, Color(0x22000000))))
}
private const val TEETH = 10

private val TornPaper = torn(Color(0xFFF6E3B8), Color(0xFFE0C48C))
private val PickedPaper = torn(Color(0xFFFFD27A), Color(0xFFE79D2F))
private val LitPaper = torn(Color.White, Color(0xFFFFF0BE))

private fun torn(top: Color, foot: Color) = PanelLook(Color(0xFF2A160B), across = 0.9f, high = 0.8f, lead = Lead.MIDDLE, outline = GenericShape { size, _ -> addPath(tear(size)) }) {
    drawPath(tear(size), Brush.verticalGradient(listOf(top, foot)))
}

private fun tear(size: Size) = outline(TornEdge.map { (x, y) -> Offset(size.width * x / 100, size.height * y / 100) })

/** Where the paper ends, in hundredths of its width and height. As in style.css. */
private val TornEdge = listOf(
    0 to 6, 3 to 0, 9 to 5, 18 to 1, 31 to 5, 44 to 0, 58 to 4, 70 to 1, 83 to 5, 94 to 0, 100 to 7,
    99 to 50, 100 to 94, 92 to 100, 80 to 95, 66 to 100, 52 to 96, 38 to 100, 24 to 95, 12 to 100, 4 to 95, 0 to 97,
)

private val Clock = PanelLook(Color.White, across = 0.7f, high = 0.5f) { left ->
    val thick = size.minDimension * 0.09f
    val ring = Rect(center, size.minDimension / 2 - thick)

    drawCircle(Brush.radialGradient(ClockFace, center, size.minDimension / 2), size.minDimension / 2)
    drawArc(Color.White, -90f, 360 * left, useCenter = false, ring.topLeft, ring.size, style = Stroke(thick, cap = StrokeCap.Round))
}

internal fun DrawScope.part(left: Float, top: Float, right: Float, bottom: Float) = Rect(size.width * left, size.height * top, size.width * right, size.height * bottom)

/** What takes up all of its place on a board. One that has been rolled has so much of its way to rest [left], from 1 to 0 */
@Composable
internal fun FillingFace(piece: Piece?, timer: Timer?, left: () -> Float, modifier: Modifier) = when (piece) {
    is Token -> TokenFace(piece, if (piece.sheet?.hangs == true) modifier.hanging(piece.picture) else modifier)
    else -> AnimatedContent(piece as? Panel, modifier, { fadeIn() togetherWith fadeOut() using null }) {
        if (it != null) PanelFace(it, timer, Modifier.fillMaxSize())
    }
}

/** How much of the height is for what leads up to the words. */
private const val LEAD = 0.3f

/** A [panel] with the words on it as large as fit, at a table with that [timer]. */
@Composable
internal fun PanelFace(panel: Panel, timer: Timer?, modifier: Modifier) {
    val look = panel.make.look
    // Nothing else is drawn again as it runs
    val running = timer.takeIf { panel.make == PanelMake.CLOCK }
    val left by running.left()
    val read = running?.seconds(left)?.toString() ?: panel.words
    val (lead, words) = listOf(panel.lead, read).map { text -> LocalWording.current.of(text).ifEmpty { null }?.shown(LONGEST).orEmpty() }

    val drawn = look.sheet?.let { modifier.pictured(it, look.picture, look.dye) } ?: modifier.drawBehind { look.draw(this, left) }

    BoxWithConstraints(drawn, Alignment.TopCenter) {
        val (width, height) = maxWidth * look.across to maxHeight * look.high

        @Composable
        fun Print(text: String, share: Float, size: Float = sizeOf(text, width / height, share), ink: Color = look.ink) {
            if (text.isNotEmpty()) PanelText(text, height * size, ink, look, if (look.lead == Lead.BESIDE) TextAlign.Start else TextAlign.Center)
        }

        Box(Modifier.size(maxWidth, maxHeight * look.above + height), Alignment.BottomCenter) {
            if (look.lead != Lead.OVER) {
                // Panels of a kind lie side by side, where one line must not dwarf another panel's two
                val size = minOf(sizeOf(words, width / height, 1f, beside = lead), if (look.lead == Lead.APART) 1f else 0.5f)

                Row(Modifier.size(width, height), if (look.lead == Lead.APART) Arrangement.SpaceBetween else Arrangement.spacedBy(height * size * SPACE, if (look.lead == Lead.MIDDLE) Alignment.CenterHorizontally else Alignment.Start), Alignment.CenterVertically) {
                    Print(lead, 1f, size, look.leadInk)
                    Print(words, 1f, size)
                }
            } else {
                val share = if (lead.isEmpty()) 0f else if (words.isEmpty()) 1f else LEAD

                Column(Modifier.size(width, height), Arrangement.Center, Alignment.CenterHorizontally) {
                    Print(lead, share, ink = look.leadInk)
                    Print(words, 1 - share)
                }
            }
        }
    }
}

@Composable
private fun PanelText(words: String, size: Dp, ink: Color, look: PanelLook, align: TextAlign) {
    val isLine = ' ' !in words
    val style = TextStyle(ink, with(LocalDensity.current) { size.toSp() }, look.weight, fontFamily = look.letters, textAlign = align, lineBreak = LineBreak.Heading)

    // The font asks for more room around its lines than a panel has
    if (isLine) PrintedLine(words, size, style) else Text(words, Modifier.wrapContentHeight(unbounded = true), style = style.copy(lineHeight = LINE.em))
}

private const val LINE = 1.1f
private const val SPACE = 0.3f

/** The letters of that print that are wider or narrower than most, by how wide they are at most, for its height. */
private val Widths = mapOf("W" to 1.05f, "MQGHNOm%…—–" to 0.9f, "ACDKUVXw4&@" to 0.77f, "cksvxyz1" to 0.55f, "IJfijlrt.,:;'’!|()-" to 0.4f)
    .flatMap { (letters, wide) -> letters.map { it.code to wide } }.toMap()
private const val WIDE = 0.66f

/** Of one that is as wide as it is tall, as emoji and those of Chinese are, which come from here on. */
private const val SQUARE = 1.25f
private const val SQUARES = 0x2E80

private fun widthOf(letter: Int) = Widths[letter] ?: if (letter < SQUARES) WIDE else SQUARE

/** Where each half of a letter as rare as an emoji is a [Char] of its own. */
private fun lengthOf(word: String) = word.filterNot { it.isLowSurrogate() }.map { widthOf(it.code) }.sum()

/** The size of the largest print in which [words] fit in a box so [wide] and [high], in lines that end between them and leave room for what is [beside] them, as `sizeOf` in panels.js has it. */
internal fun sizeOf(words: String, wide: Float, high: Float, beside: String = ""): Float {
    val taken = if (beside.isEmpty()) 0f else lengthOf(beside) + SPACE

    return generateSequence(high / LINE) { it * 0.94f }.first { size -> linesOf(words, wide / size - taken) * LINE * size <= high || size < high / 40 }
}

private fun linesOf(words: String, wide: Float): Float {
    val lengths = words.split(' ').map(::lengthOf)
    if (lengths.max() > wide) return Float.POSITIVE_INFINITY

    var lines = 1f
    var used = -SPACE
    for (length in lengths) {
        val isNew = used + SPACE + length > wide

        if (isNew) lines++
        used = if (isNew) length else used + SPACE + length
    }

    return lines
}
