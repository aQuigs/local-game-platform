package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.ui.Picture

/** What a card is printed in, from its top to its foot, the [type] on its coin, and what is in its [corner]. */
private class Print(val top: Color, val foot: Color, val type: Color, val corner: Color = paper)

private val paper = Color(0xFFFBF7EC)
private val umber = Color(0xFF3D2600)

private val ink = Print(Color(0xFF5A5566), Color(0xFF211E2A), Color(0xFF4B4658))
private val gold = Print(Color(0xFFE2B552), Color(0xFFA9751C), Color(0xFF8F5F10), umber)
private val plum = Print(Color(0xFF8D4A78), Color(0xFF54224A), Color(0xFF7B2F66))

private val ColorCard.print get() = when (color) {
    CardColor.RED -> Print(Color(0xFFE8605F), Color(0xFFB01F2C), Color(0xFFC22B34))
    CardColor.YELLOW -> Print(Color(0xFFF9CB52), Color(0xFFDD8F0C), Color(0xFFC97C00), umber)
    CardColor.GREEN -> Print(Color(0xFF56B878), Color(0xFF1B7440), Color(0xFF1F8248))
    CardColor.BLUE -> Print(Color(0xFF5C9DE6), Color(0xFF1D53A3), Color(0xFF2160B8))
    null -> when (sign) {
        CardSign.PLUS, CardSign.TIMES -> gold
        CardSign.MINUS, CardSign.DIVIDE -> plum
        else -> ink
    }
}

/** Along its foot, where a picture alone would not tell a new player what it does. */
private val ColorCard.caption: String? get() = when (sign) {
    CardSign.FREEZE, CardSign.SWAP, CardSign.STEAL, CardSign.DISCARD, CardSign.LUCKY, CardSign.UNLUCKY -> sign.says.trim()
    CardSign.FLIP -> toString()
    CardSign.HEART -> "2nd chance"
    CardSign.ONE_MORE -> "one more"
    else -> null
}?.uppercase()

/** Its color to the edge of a border, with what it is on a coin in the middle. */
@Composable
internal fun ColorCardFace(card: ColorCard, width: Dp) {
    val print = card.print
    val caption = card.caption

    Box(
        Modifier
            .fillMaxSize()
            .padding(width * 0.055f)
            .clip(RoundedCornerShape(width * 0.05f))
            .background(Brush.verticalGradient(listOf(print.top, print.foot))),
    ) {
        Corner(card, print, width)
        Coin(card, print, width, Modifier.align(Alignment.Center))
        if (caption == null) {
            Corner(card, print, width, Modifier.align(Alignment.BottomEnd).rotate(180f))
        } else {
            Text(caption, Modifier.align(Alignment.BottomCenter).padding(bottom = width * 0.03f), style = type(width * 0.105f, paper), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Corner(card: ColorCard, print: Print, width: Dp, modifier: Modifier = Modifier) {
    val typed = card.printed.takeIf { card.sign != CardSign.FLIP }

    Box(modifier.padding(start = width * 0.05f, top = width * 0.02f)) {
        when {
            typed != null -> Text(typed, style = type(width * if (typed.length > 2) 0.22f else 0.28f, print.corner).copy(shadow = Shadow(Color.Black.copy(alpha = 0.4f), blurRadius = 2f).takeIf { print.corner == paper }), maxLines = 1, softWrap = false)
            card.color != null -> Sign(card, print.corner, Modifier.padding(top = width * 0.04f).size(width * 0.23f))
            // Some of its colors would be lost on the card's
            else -> Sign(card, print.type, Modifier.padding(top = width * 0.03f).size(width * 0.26f).clip(CircleShape).background(paper).padding(width * 0.04f))
        }
    }
}

@Composable
private fun Coin(card: ColorCard, print: Print, width: Dp, modifier: Modifier) {
    Box(
        modifier
            .size(width * 0.66f)
            .shadow(width * 0.05f, CircleShape)
            .background(Brush.radialGradient(listOf(Color.White, paper, Color(0xFFE6DCC2))), CircleShape)
            .padding(width * 0.022f)
            .border(width * 0.018f, lerp(print.type, Color.White, 0.55f), CircleShape),
        Alignment.Center,
    ) {
        CoinFace(card, print, width)
    }
}

@Composable
private fun BoxScope.CoinFace(card: ColorCard, print: Print, width: Dp) {
    val typed = card.printed

    @Composable
    fun typed(size: Float, color: Color = print.type, modifier: Modifier = Modifier) = Text(typed.orEmpty(), modifier, style = type(width * size, color), maxLines = 1, softWrap = false)

    when (card.sign) {
        CardSign.LUCKY, CardSign.UNLUCKY -> {
            Sign(card, print.type, Modifier.align(Alignment.TopCenter).offset(y = width * 0.05f).size(width * 0.25f))
            typed(0.3f, modifier = Modifier.align(Alignment.BottomCenter).offset(y = -width * 0.03f))
        }

        CardSign.FLIP -> {
            Sign(card, print.type, Modifier.size(width * 0.45f))
            typed(0.24f, Color(0xFF1E1B16), Modifier.offset(y = -width * 0.05f))
        }

        CardSign.WILD_DRAW -> {
            Sign(card, print.type, Modifier.size(width * 0.56f))
            Box(Modifier.background(paper, CircleShape).padding(horizontal = width * 0.04f)) { typed(0.24f) }
        }

        else -> if (typed == null) {
            Sign(card, print.type, Modifier.size(width * 0.45f))
        } else {
            typed(listOf(0.5f, 0.4f, 0.29f)[typed.length.coerceAtMost(3) - 1])
        }
    }
}

@Composable
private fun Sign(card: ColorCard, ink: Color, modifier: Modifier) {
    signPicture(card.sign)?.let { Picture(it, modifier, ink) }
}

/** Every color at once. */
@Composable
internal fun ColorsMark(size: Dp) {
    signPicture(CardSign.WILD)?.let { Picture(it, Modifier.size(size)) }
}

/** Sized from the card, as [CardIndex] is. */
@Composable
private fun type(size: Dp, color: Color) =
    with(LocalDensity.current) { TextStyle(color = color, fontWeight = FontWeight.Black, fontSize = size.toSp(), lineHeight = 1.1.em, letterSpacing = (-0.04).em) }
