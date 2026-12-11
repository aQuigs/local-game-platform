package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.ui.Picture

/** What a black joker wears, which would be lost in black. */
private val Motley = Color(0xFFF2B93B)

/** As on a printed pack: a mark for each of a number card's number, face cards with two heads, and the same either way up. */
@Composable
internal fun TraditionalFace(card: Card, width: Dp, ink: Color) {
    Box(Modifier.fillMaxSize()) {
        val picture = traditionalPicture(card)

        when {
            picture == null -> Pips(card, ink)
            card.isJoker -> Picture(picture, Modifier.offset(width * 0.18f, width * 0.13f).size(width * 0.78f, width * 1.14f), if (card.suit.isRed) ink else Motley)
            else -> for (turn in listOf(0f, 180f)) Picture(picture, Modifier.align(Alignment.Center).size(width * 0.57f, width).rotate(turn), ink)
        }

        for (corner in listOf(Modifier, Modifier.align(Alignment.BottomEnd).rotate(180f))) {
            // Smaller than on a card with nothing down its sides
            if (card.isJoker) JokerIndex(width, ink, corner) else CardIndex(card, width * 0.72f, ink, corner)
        }
    }
}

/** The word, down the side of the card. */
@Composable
private fun JokerIndex(width: Dp, ink: Color, modifier: Modifier) {
    val style = with(LocalDensity.current) { TextStyle(color = ink, fontWeight = FontWeight.Bold, fontSize = (width * 0.14f).toSp(), lineHeight = 1.em, textAlign = TextAlign.Center) }

    Text("J\nO\nK\nE\nR", modifier.padding(start = width * 0.05f, top = width * 0.04f), style = style)
}

/** How far down the card its marks are, from 0 for the highest to 1, in a column on each side and one in the [middle]. */
private class Columns(val sides: List<Float> = emptyList(), val middle: List<Float> = emptyList())

private val TWO_EACH = listOf(0f, 1f)
private val THREE_EACH = listOf(0f, 1 / 2f, 1f)
private val FOUR_EACH = listOf(0f, 1 / 3f, 2 / 3f, 1f)
private val ONE = listOf(1 / 2f)

private val PIPS = mapOf(
    Rank.ACE to Columns(middle = ONE),
    Rank.TWO to Columns(middle = TWO_EACH),
    Rank.THREE to Columns(middle = THREE_EACH),
    Rank.FOUR to Columns(TWO_EACH),
    Rank.FIVE to Columns(TWO_EACH, ONE),
    Rank.SIX to Columns(THREE_EACH),
    Rank.SEVEN to Columns(THREE_EACH, listOf(1 / 4f)),
    Rank.EIGHT to Columns(THREE_EACH, listOf(1 / 4f, 3 / 4f)),
    Rank.NINE to Columns(FOUR_EACH, ONE),
    Rank.TEN to Columns(FOUR_EACH, listOf(1 / 6f, 5 / 6f)),
)

/** The marks of a number card, in columns so far from the middle and so [tall], for its width. */
@Composable
internal fun Pips(card: Card, ink: Color, apart: Float = 0.17f, tall: Float = 0.95f) {
    val columns = PIPS.getValue(card.rank)

    Canvas(Modifier.fillMaxSize()) {
        val side = size.width * if (card.rank == Rank.ACE) 0.46f else 0.17f
        val mark = card.suit.shape(side)

        fun column(across: Float, down: List<Float>) = down.forEach { at ->
            val middle = Offset(size.width * across, size.height / 2 + size.width * tall * (at - 0.5f))

            withTransform({
                if (at > 0.5f) rotate(180f, middle)
                translate(middle.x - side / 2, middle.y - side / 2)
            }) { drawPath(mark, ink) }
        }

        column(0.5f - apart, columns.sides)
        column(0.5f, columns.middle)
        column(0.5f + apart, columns.sides)
    }
}
