package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.ui.Paints
import com.sqftware.gamenight.ui.Picture
import org.w3c.dom.Element

internal val Dye.paint: Color get() = when (this) {
    Dye.RED -> Color(0xFFC0362C)
    Dye.ORANGE -> Color(0xFFE07B28)
    Dye.YELLOW -> Color(0xFFF0C43C)
    Dye.GREEN -> Color(0xFF2F8A4A)
    Dye.BLUE -> Color(0xFF2A5FB0)
    Dye.PURPLE -> Color(0xFF7A3FA0)
    Dye.WHITE -> Color(0xFFFBF7EC)
    Dye.BLACK -> Color(0xFF2C292B)
    Dye.IVORY -> Color(0xFFE9D9B4)
    Dye.BROWN -> Color(0xFF7B4A2B)
    Dye.PINK -> Color(0xFFD8489A)
}

/** How large a cube is, for the room a die has. */
private val DieShape.scale: Float get() = when (this) {
    DieShape.SMALL -> 0.6f
    DieShape.MEDIUM -> 0.8f
    DieShape.CUBE, DieShape.ROUNDED -> 0.87f
    else -> 1f
}

/** How large what is written on a die is, and how far under its middle, for the width of the die. */
private val DieShape.writing: Pair<Float, Float> get() = when (this) {
    DieShape.FOUR -> 0.36f to 0.11f
    DieShape.EIGHT -> 0.36f to 0.02f
    DieShape.TEN -> 0.32f to -0.04f
    DieShape.TWELVE -> 0.28f to 0f
    DieShape.TWENTY -> 0.22f to 0.01f
    else -> 0.55f to 0f
}

/** As [Card.spoken][spoken]. */
fun OddDie.spoken(): String {
    val shape = shape.name.lowercase()
    val made = when {
        this.shape.isSpotted -> "$shape ${color.word} die"
        this.shape == DieShape.CUBE || this.shape == DieShape.ROUNDED -> "${color.word} die"
        else -> "${color.word} $shape-sided die"
    }

    return if (face.isEmpty()) made else "$made showing $face"
}

/** One die [width] wide, as [PlayingCard] is one card. */
@Composable
fun OddDieFace(die: OddDie, width: Dp, modifier: Modifier, said: String?, dimmed: Boolean) {
    // Those of wood are painted in light colors, but for orange
    val body = if (die.shape == DieShape.ROUNDED && die.color != Dye.ORANGE) lerp(die.color.paint, Color.White, 0.45f) else die.color.paint
    // As on those of a Farkle set
    val ink = if (die.shape == DieShape.LARGE && die.color == Dye.ORANGE) Color.White else inkOn(body)
    val engraved = die.ink
    val rank = Rank.entries.find { it.symbol == die.face }
    val colors = if (die.face == OddDie.COLORS) OddDie.colors else OddDie.colors.filter { it.word == die.face }

    // Every cube is one picture
    val drawing = boardPictures.getValue("DIE_${maxOf(die.shape, DieShape.CUBE)}").drawnIn(die.color) { path ->
        when (path.getAttribute("class")) {
            "light" -> Paints(SolidColor(Color.White.copy(alpha = 0.22f)), SolidColor(Ink), width = 1.6f)
            "dark" -> Paints(SolidColor(Color.Black.copy(alpha = 0.2f)), SolidColor(Ink), width = 1.6f)
            else -> Paints(SolidColor(body), SolidColor(Ink), width = 2.4f)
        }
    }

    CarvedFace(drawing, width, modifier, said, Modifier.alpha(if (dimmed) 0.45f else 1f).scale(die.shape.scale)) {
        when {
            die.face.isEmpty() -> Unit
            die.isPictured -> Picture(boardPictures.getValue("DIE_${die.face.uppercase()}"), Modifier.size(width * 0.86f), engraved?.paint ?: ink)
            rank != null && engraved != null -> PokerFace(rank, engraved, width)
            die.shape.isSpotted -> Box(Modifier.size(width).drawBehind { drawSpots(die.face.toInt(), center, ink) })
            colors.isNotEmpty() -> ColorsMark(Modifier.size(width / 2).border(width * 0.02f, Ink, CircleShape), colors.map { it.paint })
            else -> Written(die, width, ink)
        }
    }
}

/** A playing card, as a poker die has it: marks, or someone engraved in one color. */
@Composable
private fun PokerFace(rank: Rank, ink: Dye, width: Dp) {
    val suits = mapOf(Rank.ACE to Suit.SPADES, Rank.TEN to Suit.DIAMONDS, Rank.NINE to Suit.CLUBS)
    val card = Card(rank, suits[rank] ?: Suit.HEARTS)
    val half = traditionalPicture(card)?.drawnIn(ink) { path -> engraving(path, SolidColor(ink.paint)) }

    Box(Modifier.size(width)) {
        if (half == null) return@Box Pips(card, ink.paint, apart = 0.22f, tall = 0.62f)

        for (turn in listOf(0f, 180f)) {
            Box(Modifier.matchParentSize().rotate(turn)) {
                Image(rememberVectorPainter(half), contentDescription = null, Modifier.align(Alignment.Center).size(width * 0.52f, width * 0.78f), contentScale = ContentScale.FillBounds)
                Text(rank.symbol, Modifier.padding(start = width * 0.09f, top = width * 0.05f), style = lettering(ink.paint, width * 0.24f))
            }
        }
    }
}

/** Only the lines of a picture, and not the one around it. */
private fun engraving(path: Element, ink: Brush) = when {
    path.getAttribute("stroke-width") == "12" -> Paints(fill = null, stroke = null, width = 0f)
    path.hasAttribute("stroke") -> Paints(fill = null, ink, width = 18f)
    else -> Paints(ink.takeIf { path.getAttribute("fill") == "#1e1b16" }, stroke = null, width = 0f)
}

@Composable
private fun lettering(ink: Color, size: Dp, family: FontFamily = FontFamily.Serif) = TextStyle(ink, with(LocalDensity.current) { size.toSp() }, FontWeight.Bold, fontFamily = family, lineHeight = 1.em)

@Composable
private fun Written(die: OddDie, width: Dp, ink: Color) {
    val (size, down) = die.shape.writing
    // As on a die of letters
    val isLetter = die.shape == DieShape.TWENTY && die.face.first().isLetter()
    // Which way up it lies
    val underline = TextDecoration.Underline.takeIf { die.face in listOf("6", "9", "M", "N", "W") && die.shape != DieShape.CUBE }

    Text(die.face, Modifier.offset(y = width * if (isLetter) -0.02f else down), style = lettering(ink, width * size * if (die.face.length > 1) 0.86f else 1f, if (isLetter) Lettering else FontFamily.Serif), textDecoration = underline, softWrap = false)
}
