package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Prop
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
    PanelMake.CASE -> Case
    PanelMake.OPEN_CASE -> OpenCase
    PanelMake.SUM -> Sum
    PanelMake.CLOCK -> Clock
    PanelMake.SPARE_TILE -> SpareTile
    PanelMake.LETTER_TILE -> LetterTile
    PanelMake.LIT_TILE -> LitTile
    PanelMake.CAPTION -> Caption
    PanelMake.SCREEN -> Screen
    PanelMake.PRICE -> Price
    PanelMake.LIGHT -> Light
    PanelMake.QUESTION -> AskedPanel
    PanelMake.ANSWER -> AnswerPanel
    PanelMake.FINAL_ANSWER -> FinalPanel
    PanelMake.RIGHT_ANSWER -> RightPanel
    PanelMake.WINNINGS -> Winnings
    PanelMake.RUNG -> Rung
    PanelMake.SAFE_RUNG -> SafeRung
    PanelMake.LIT_RUNG -> LitRung
    PanelMake.BAR -> ChartBar
    PanelMake.HELP -> HelpOval
    PanelMake.AUDIENCE -> Audience
    PanelMake.PHONE -> Telephone
    PanelMake.CROSS -> Cross
    PanelMake.SLOT -> Slot
    PanelMake.OPEN_SLOT -> OpenSlot
    PanelMake.COUNT -> Count
    PanelMake.FRAME -> BulbFrame
    PanelMake.STRIKE -> StrikeSign
    PanelMake.BALL -> Ball
    PanelMake.YELLOW_BALL -> YellowBall
    PanelMake.RED_BALL -> RedBall
    PanelMake.PLATE -> NamePlate
    PanelMake.DISH -> Dish
    PanelMake.STAGE -> Stage
    PanelMake.DOORS -> Doors
    PanelMake.RED_LECTERN -> RedLectern
    PanelMake.GREEN_LECTERN -> GreenLectern
    PanelMake.GOLD_LECTERN -> GoldLectern
    PanelMake.BLUE_LECTERN -> BlueLectern
    PanelMake.TAG -> Tag
    PanelMake.SHELF -> Shelf
    PanelMake.CHIP -> Chip
    PanelMake.DARK_SCREEN -> DarkScreen
    PanelMake.GREEN_SCREEN -> GreenScreen
    PanelMake.RED_SCREEN -> RedScreen
    PanelMake.YELLOW_SCREEN -> YellowScreen
    PanelMake.PRINT -> GreenPrint
    PanelMake.DARK_PRINT -> DarkPrint
    PanelMake.TRAPDOOR -> Trapdoor
    PanelMake.JOURNAL -> Journal
    PanelMake.PAGE -> Page
    PanelMake.WINDOW -> DiscWindow
    PanelMake.TIMER -> TickingTimer
    PanelMake.DIAL -> Dial
    PanelMake.ENTRY -> Entry
    PanelMake.ODDS -> Odds
    PanelMake.GOLD_TAPE -> GoldTape
    PanelMake.BLUE_TAPE -> BlueTape
    PanelMake.STOPWATCH -> Stopwatch
    PanelMake.TORN_PAPER -> TornPaper
    PanelMake.PICKED_PAPER -> PickedPaper
    PanelMake.LIT_PAPER -> LitPaper
}

private val Silver = listOf(Color(0xFFF4F6F8), Color(0xFFB4BAC2), Color(0xFFDDE1E5), Color(0xFF8A9099))
private val Plate = listOf(Color.White, Color(0xFFE4E7EA))
private val Foam = Color(0xFF15171B)
private val Gold = listOf(Color(0xFFF0C800), Color(0xFFFFF9CF), Color(0xFFF7D820))
private val GoldEdge = Color(0xFF6B4E00)

private val ClockFace = listOf(Color(0xFF3A4C9C), Color(0xFF0B1030))

private val Plain = PanelLook(Color.White, across = 0.96f, high = 0.96f)
private val Entry = PanelLook(Color.White, across = 0.92f, high = 0.96f, lead = Lead.BESIDE)
// No higher, or those with fewer letters would be larger than the rest
private val Odds = PanelLook(Color(0xFFFFC93C), across = 0.94f, high = 0.86f)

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

private val Stopwatch = PanelLook(Color(0xFFFFC04A), across = 0.86f, high = 0.86f, leadInk = Color(0xFFD8D8DE)) {
    drawRoundRect(Color(0xFF15161B), cornerRadius = CornerRadius(size.minDimension * 0.14f))
    drawRoundRect(Color(0xFF5A5D68), cornerRadius = CornerRadius(size.minDimension * 0.14f), style = Stroke(1.dp.toPx()))
}

private val Case = PanelLook(Ink, across = 0.7f, high = 0.6f, above = 0.26f) {
    val thick = size.height * 0.05f

    drawRoundRect(Silver.last(), Offset(size.width * 0.36f, thick), Size(size.width * 0.28f, size.height * 0.2f), CornerRadius(thick * 1.5f), Stroke(thick))
    silver(left = 0f, top = 0.13f, right = 1f, bottom = 1f)
    plate(left = 0.09f, top = 0.23f, right = 0.91f, bottom = 0.9f)
}

/** Its lid stands up behind what was in it. */
private val OpenCase = PanelLook(Ink, across = 0.84f, high = 0.46f, above = 0.12f) {
    val inside = Path().apply {
        moveTo(size.width * 0.04f, size.height * 0.7f)
        lineTo(size.width * 0.96f, size.height * 0.7f)
        lineTo(size.width, size.height * 0.9f)
        lineTo(0f, size.height * 0.9f)
        close()
    }

    silver(left = 0.04f, top = 0f, right = 0.96f, bottom = 0.7f)
    plate(left = 0.07f, top = 0.1f, right = 0.93f, bottom = 0.6f)
    drawPath(inside, Foam)
    silver(left = 0f, top = 0.88f, right = 1f, bottom = 1f)
}

private val Sum = PanelLook(Color.Black, across = 0.94f, high = 0.9f, lead = Lead.APART) {
    drawRect(Brush.linearGradient(Gold))
    drawRect(GoldEdge, style = Stroke(1.dp.toPx()))
}

private val Clock = PanelLook(Color.White, across = 0.7f, high = 0.5f) { left ->
    val thick = size.minDimension * 0.09f
    val ring = Rect(center, size.minDimension / 2 - thick)

    drawCircle(Brush.radialGradient(ClockFace, center, size.minDimension / 2), size.minDimension / 2)
    drawArc(Color.White, -90f, 360 * left, useCenter = false, ring.topLeft, ring.size, style = Stroke(thick, cap = StrokeCap.Round))
}

internal fun DrawScope.part(left: Float, top: Float, right: Float, bottom: Float) = Rect(size.width * left, size.height * top, size.width * right, size.height * bottom)

private fun DrawScope.silver(left: Float, top: Float, right: Float, bottom: Float) {
    val box = part(left, top, right, bottom)
    val corner = CornerRadius(size.minDimension * 0.06f)

    drawRoundRect(Brush.verticalGradient(Silver, box.top, box.bottom), box.topLeft, box.size, corner)
    drawRoundRect(Color.Black, box.topLeft, box.size, corner, Stroke(Dp.Hairline.toPx()), alpha = 0.5f)
}

private fun DrawScope.plate(left: Float, top: Float, right: Float, bottom: Float) {
    val box = part(left, top, right, bottom)

    drawRect(Brush.verticalGradient(Plate, box.top, box.bottom), box.topLeft, box.size)
}

/** Springs up out of where its halves meet. */
private val OpeningBall = fadeIn() + scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), 0.6f, TransformOrigin(0.5f, 0.7f))

/** What takes up all of its place on a board. One that has been rolled has so much of its way to rest [left], from 1 to 0 */
@Composable
internal fun FillingFace(piece: Piece?, timer: Timer?, left: () -> Float, modifier: Modifier) = when (piece) {
    is Prop -> PropFace(piece, left, modifier)
    is Token -> TokenFace(piece, if (piece.sheet?.hangs == true) modifier.hanging(piece.picture) else modifier)
    is Contraption -> ContraptionFace(piece, modifier)
    else -> if ((piece as? Panel)?.make == PanelMake.DIAL) DialFace(piece.words, timer, modifier)
    // It counts too often to fade
    else if ((piece as? Panel)?.make == PanelMake.STOPWATCH) PanelFace(piece, timer, modifier)
    else AnimatedContent(piece as? Panel, modifier, { (if (initialState?.make == PanelMake.BALL) OpeningBall else fadeIn()) togetherWith fadeOut() using null }) {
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
    val running = timer.takeIf { panel.make == PanelMake.CLOCK || panel.make == PanelMake.LIGHT }
    val left by when {
        panel.make == PanelMake.TIMER -> atTick(LocalTicks.current)
        // In a picture of a table, where no time runs
        panel.make == PanelMake.LIGHT && timer == null -> remember { mutableFloatStateOf(1f) }
        else -> running.left()
    }
    val read = running?.takeIf { panel.make == PanelMake.CLOCK }?.seconds(left)?.toString() ?: panel.words
    val (lead, words) = listOf(panel.lead, read).map { text -> LocalWording.current.of(text).ifEmpty { null }?.shown(LONGEST).orEmpty() }

    val drawn = look.sheet?.let { modifier.pictured(it, look.picture, look.dye) } ?: modifier.drawBehind { if (!size.isEmpty()) look.draw(this, left) }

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

private val Wall = listOf(Color(0xFF2B3F86), Color(0xFF111A40), Color(0xFF05070F))

/** The set that panels are on, lit from above. */
internal fun Modifier.studio() = drawBehind { drawRect(Brush.radialGradient(Wall, Offset(size.width / 2, size.height * 0.2f), size.maxDimension * 0.8f)) }
