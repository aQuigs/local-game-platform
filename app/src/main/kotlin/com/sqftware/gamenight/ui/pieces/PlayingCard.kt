package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.FaceStyle
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.roundToInt

/** A card is this many times as tall as it is wide. */
const val CARD_ASPECT = 1.4f

/** Its corners are rounded to this much of its width. */
const val CARD_CORNER = 0.09f

/** How a card is read aloud and found by tests, since its face is drawn rather than written. */
fun Card?.spoken(): String = when {
    this == null -> "Face-down card"
    isJoker -> toString()
    else -> "${rank.name.lowercase()} of ${suit.name.lowercase()}"
}

/**
 * One card [width] wide: its face, or its back when [card] is null because this player may not see it. It is read aloud
 * as [said], if at all. One that is [dimmed] cannot be played now, among others that can.
 */
@Composable
fun PlayingCard(card: Card?, width: Dp, modifier: Modifier = Modifier, said: String? = card.spoken(), dimmed: Boolean = false) {
    val colors = LocalTableColors.current

    CardFrame(card == null, width, modifier, said, dimmed) {
        if (card != null) {
            val ink = if (card.suit.isRed) colors.cardRed else colors.cardInk

            when (colors.faceStyle) {
                FaceStyle.STORYBOOK -> StorybookFace(card, width, ink, paper = colors.cardFace)
                FaceStyle.TRADITIONAL -> TraditionalFace(card, width, ink)
            }
        }
    }
}

/** As [PlayingCard]. */
@Composable
fun PlayingCard(card: ColorCard, width: Dp, modifier: Modifier = Modifier, said: String? = "$card", dimmed: Boolean = false) =
    CardFrame(isBack = false, width, modifier, said, dimmed) { DeckCard(card) }

@Composable
internal fun CardFrame(isBack: Boolean, width: Dp, modifier: Modifier, said: String?, dimmed: Boolean, aspect: Float = CARD_ASPECT, corner: Float = CARD_CORNER, face: @Composable BoxScope.() -> Unit) {
    val colors = LocalTableColors.current
    val shape = RoundedCornerShape(width * corner)

    Box(
        modifier
            .size(width, width * aspect)
            .clip(shape)
            .background(if (isBack) colors.cardBack.color else colors.cardFace)
            .border(width * 0.015f, colors.cardEdge, shape)
            // The rank written in the corner would otherwise be read out a second time, after the card's name
            .clearAndSetSemantics { if (said != null) contentDescription = said },
    ) {
        when {
            !isBack -> face()
            LocalDeck.current == Deck.PLAYING -> BackPattern(colors.cardBack, width)
            LocalDeck.current in Print.sheets -> PrintFace(LocalDeck.current, print = null)
            LocalDeck.current.back != null -> LocalDeck.current.back?.let { ScannedFace(it, width, isTurned = aspect < 1 && !it.isWide) }
            else -> DeckCard(card = null)
        }

        // Not made see-through, which would show the card it lies over
        if (dimmed) {
            Box(Modifier.fillMaxSize().background(colors.dimmed))
        }
    }
}

@Composable
private fun StorybookFace(card: Card, width: Dp, ink: Color, paper: Color) {
    val picture = storybookPicture(card.rank)

    Box(Modifier.fillMaxSize()) {
        if (picture != null) {
            Picture(picture, Modifier.fillMaxSize(), ink)
        }

        CardIndex(card, width, ink)

        if (picture == null) {
            // At both ends, to be read from either. A picture leaves no room for it, and is known any way up
            CardIndex(card, width, ink, Modifier.align(Alignment.BottomEnd).rotate(180f))
            SuitMark(card.suit, ink, width * 0.46f, Modifier.align(Alignment.Center))
        } else if (!card.isJoker) {
            // On the chest of whoever is pictured
            SuitMark(card.suit, paper, width * 0.17f, Modifier.offset(x = width * 0.495f, y = width * 1.2f))
        }
    }
}

/** What a card is, in its corner, as large as suits a card [width] wide. */
@Composable
internal fun CardIndex(card: Card, width: Dp, ink: Color, modifier: Modifier = Modifier) {
    // Sized from the card rather than in sp, so a large system font cannot push it off a small card
    val style = with(LocalDensity.current) { TextStyle(color = ink, fontWeight = FontWeight.Bold, fontSize = (width * 0.26f).toSp()) }
    // A 10 is as narrow as it can be, to keep off what is beside it
    val narrowed = if (card.rank == Rank.TEN) style.copy(letterSpacing = (-0.06).em, textGeometricTransform = TextGeometricTransform(scaleX = 0.8f)) else style

    Column(modifier.padding(start = width * 0.06f, top = width * 0.03f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(card.rank.symbol, style = narrowed)
        if (!card.isJoker) {
            SuitMark(card.suit, ink, width * 0.2f)
        }
    }
}

/** A line of print on a card, sized from that as [CardIndex] is. */
@Composable
internal fun PrintedLine(text: String, size: Dp, style: TextStyle, modifier: Modifier = Modifier) {
    val fontSize = with(LocalDensity.current) { size.toSp() }

    // The font asks for more room around a line than a card has
    Text(text, modifier.height(size * 1.15f).wrapContentHeight(unbounded = true), softWrap = false, style = style.copy(fontSize = fontSize))
}

/** A line of type in white, or another [color], with a dark edge, to be read on anything of any color. */
@Composable
internal fun OutlinedLine(text: String, size: Dp, color: Color = Color.White) {
    val plain = TextStyle(color, fontWeight = FontWeight.Bold, fontFamily = Lettering)
    val outline = plain.copy(Color(0xFF14100A), drawStyle = with(LocalDensity.current) { Stroke((size * 0.19f).toPx(), join = StrokeJoin.Round) })

    Box { for (style in listOf(outline, plain)) PrintedLine(text, size, style) }
}

/** Drawn rather than written: as text, a suit comes out as a color emoji on many phones, in the phone's own style. */
@Composable
fun SuitMark(suit: Suit, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).drawWithCache {
            val shape = suit.shape(this.size.minDimension)

            onDrawBehind { drawPath(shape, color) }
        },
    )
}

/** The suit's outline in a square [side] across, as curves between points given in fractions of that square. */
internal fun Suit.shape(side: Float): Path = Path().apply {
    fun move(x: Float, y: Float) = moveTo(x * side, y * side)
    fun line(x: Float, y: Float) = lineTo(x * side, y * side)
    fun curve(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = cubicTo(x1 * side, y1 * side, x2 * side, y2 * side, x * side, y * side)
    fun dot(x: Float, y: Float, radius: Float) = addOval(Rect(Offset(x * side, y * side), radius * side))
    fun stem() {
        move(0.5f, 0.55f)
        line(0.66f, 1f)
        line(0.34f, 1f)
        close()
    }

    when (this@shape) {
        Suit.DIAMONDS -> {
            move(0.5f, 0f)
            line(0.9f, 0.5f)
            line(0.5f, 1f)
            line(0.1f, 0.5f)
            close()
        }

        Suit.HEARTS -> {
            move(0.5f, 1f)
            curve(0.2f, 0.75f, 0f, 0.55f, 0f, 0.3f)
            curve(0f, 0.1f, 0.15f, 0f, 0.27f, 0f)
            curve(0.38f, 0f, 0.47f, 0.07f, 0.5f, 0.2f)
            curve(0.53f, 0.07f, 0.62f, 0f, 0.73f, 0f)
            curve(0.85f, 0f, 1f, 0.1f, 1f, 0.3f)
            curve(1f, 0.55f, 0.8f, 0.75f, 0.5f, 1f)
            close()
        }

        Suit.SPADES -> {
            move(0.5f, 0f)
            curve(0.8f, 0.25f, 1f, 0.4f, 1f, 0.58f)
            curve(1f, 0.72f, 0.87f, 0.8f, 0.75f, 0.8f)
            curve(0.64f, 0.8f, 0.55f, 0.75f, 0.5f, 0.66f)
            curve(0.45f, 0.75f, 0.36f, 0.8f, 0.25f, 0.8f)
            curve(0.13f, 0.8f, 0f, 0.72f, 0f, 0.58f)
            curve(0f, 0.4f, 0.2f, 0.25f, 0.5f, 0f)
            close()
            stem()
        }

        Suit.CLUBS -> {
            dot(0.5f, 0.24f, 0.24f)
            dot(0.24f, 0.58f, 0.24f)
            dot(0.76f, 0.58f, 0.24f)
            dot(0.5f, 0.5f, 0.14f)
            stem()
        }
    }
}

@Composable
private fun BackPattern(back: CardBack, width: Dp) {
    // In proportion to the card, since a crowded table in a small window draws one narrower than any fixed margin
    Canvas(Modifier.fillMaxSize().padding(width * 0.06f)) {
        // Squeezed to nothing, its lines would be no way apart and never reach its edge
        if (size.isEmpty()) return@Canvas

        when (back) {
            CardBack.LATTICE -> {
                diagonals(back.ink)
                diagonals(back.ink, rising = true)
            }

            CardBack.STRIPES -> diagonals(back.ink, rising = true)

            CardBack.DIAMONDS -> spots { middle, step ->
                val mark = Suit.DIAMONDS.shape(step * 0.8f).apply { translate(middle - Offset(step, step) * 0.4f) }

                drawPath(mark, back.ink)
            }

            CardBack.DOTS -> spots { middle, step -> drawCircle(back.ink, step * 0.25f, middle) }
        }
    }
}

/** Lines across the card and past its edges, which cut them off. */
private fun DrawScope.diagonals(ink: Color, rising: Boolean = false) {
    val step = size.width / 4
    val (start, end) = if (rising) size.height to 0f else 0f to size.height
    var offset = -size.height

    while (offset < size.width) {
        drawLine(ink, Offset(offset, start), Offset(offset + size.height, end), strokeWidth = step / 6)
        offset += step
    }
}

/** Calls [draw] with the middle of each of the squares, about a step across, that the card divides into. */
private fun DrawScope.spots(draw: (middle: Offset, step: Float) -> Unit) {
    val step = size.width / 4
    val rows = (size.height / step).roundToInt()

    for (row in 0 until rows) {
        for (column in 0 until 4) {
            draw(Offset((column + 0.5f) * step, (row + 0.5f) * size.height / rows), step)
        }
    }
}
