package com.sqftware.gamenight.ui.cards

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Suit

private val COURTS = mapOf(
    Suit.CLUBS to listOf(R.drawable.jack_of_clubs, R.drawable.queen_of_clubs, R.drawable.king_of_clubs),
    Suit.DIAMONDS to listOf(R.drawable.jack_of_diamonds, R.drawable.queen_of_diamonds, R.drawable.king_of_diamonds),
    Suit.HEARTS to listOf(R.drawable.jack_of_hearts, R.drawable.queen_of_hearts, R.drawable.king_of_hearts),
    Suit.SPADES to listOf(R.drawable.jack_of_spades, R.drawable.queen_of_spades, R.drawable.king_of_spades),
)

/** As on a printed pack: a mark for each of a number card's number, face cards with two heads, and the same either way up. */
@Composable
internal fun TraditionalFace(card: Card, width: Dp, ink: Color) {
    Box(Modifier.fillMaxSize()) {
        when (card.rank) {
            Rank.JOKER -> CardPicture(card.rank, ink, Modifier.fillMaxSize())
            in Rank.JACK..Rank.KING -> Court(COURTS.getValue(card.suit)[card.rank - Rank.JACK], Modifier.align(Alignment.Center).size(width * 0.61f, width))
            else -> Pips(card, ink)
        }

        // Smaller than on a card with nothing down its sides
        val index = width * 0.72f
        CardIndex(card, index, ink)
        if (!card.isJoker) {
            CardIndex(card, index, ink, Modifier.align(Alignment.BottomEnd).rotate(180f))
        }
    }
}

private operator fun Rank.minus(other: Rank) = ordinal - other.ordinal

@Composable
private fun Court(@DrawableRes half: Int, modifier: Modifier) {
    val painter = painterResource(half)

    Box(modifier) {
        for (turn in listOf(0f, 180f)) {
            Image(painter, contentDescription = null, Modifier.fillMaxSize().rotate(turn), contentScale = ContentScale.FillBounds)
        }
    }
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

@Composable
private fun Pips(card: Card, ink: Color) {
    val columns = PIPS.getValue(card.rank)

    Canvas(Modifier.fillMaxSize()) {
        val side = size.width * if (card.rank == Rank.ACE) 0.46f else 0.17f
        val mark = card.suit.shape(side)

        fun column(across: Float, down: List<Float>) = down.forEach { at ->
            val middle = Offset(size.width * across, size.height / 2 + size.width * 0.95f * (at - 0.5f))

            withTransform({
                if (at > 0.5f) rotate(180f, middle)
                translate(middle.x - side / 2, middle.y - side / 2)
            }) { drawPath(mark, ink) }
        }

        column(0.33f, columns.sides)
        column(0.5f, columns.middle)
        column(0.67f, columns.sides)
    }
}
