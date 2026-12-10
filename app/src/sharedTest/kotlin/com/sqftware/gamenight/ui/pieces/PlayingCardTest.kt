package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.FaceStyle
import com.sqftware.gamenight.ui.theme.LocalTableColors
import com.sqftware.gamenight.ui.theme.TableColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayingCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyBackIsDrawnHoweverSmallTheCard() {
        compose.show {
            Row {
                for (back in CardBack.entries) {
                    CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(cardBack = back)) {
                        for (width in listOf(1, 4, 8, 9)) PlayingCard(card = null, width.dp)
                    }
                }
            }
        }

        compose.pixels()
    }

    @Test
    fun faceCardsAndJokersArePicturedInTheColorOfTheirSuitHoweverSmallTheCard() {
        val pictured = listOf(Rank.JACK, Rank.QUEEN, Rank.KING, Rank.JOKER)
        val cards = listOf(Suit.SPADES, Suit.HEARTS).map { suit -> (listOf(Rank.TEN, Rank.ACE) + pictured).map { Card(it, suit) } }
        lateinit var colors: TableColors
        compose.show {
            colors = LocalTableColors.current
            Column { for (width in listOf(1, 8, 60)) cards.forEach { row -> Row { row.forEach { PlayingCard(it, width.dp) } } } }
        }

        for (card in cards.flatten()) {
            val clothes = compose.pixels(compose.onAllNodesWithContentDescription(card.spoken()).onLast()).run { get(width / 4, height * 19 / 20) }

            assertEquals(card.spoken(), if (card.rank !in pictured) colors.cardFace else if (card.suit.isRed) colors.cardRed else colors.cardInk, clothes)
        }
    }

    @Test
    fun noTwoCardsLookAlikeInAnyStyle() {
        val pack = pack(jokers = true)
        compose.show {
            Column {
                for (style in FaceStyle.entries) {
                    CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(faceStyle = style)) {
                        Row { pack.forEach { PlayingCard(it, 1.dp, said = null) } }
                        pack.chunked(9).forEach { row -> Row { row.forEach { PlayingCard(it, 36.dp) } } }
                    }
                }
            }
        }

        val screen = compose.pixels()
        val drawn = pack.flatMap { card ->
            compose.onAllNodesWithContentDescription(card.spoken()).assertCountEquals(FaceStyle.entries.size).fetchSemanticsNodes().map { node ->
                val at = node.boundsInRoot

                List(at.width.toInt() * at.height.toInt()) { screen[at.left.toInt() + it % at.width.toInt(), at.top.toInt() + it / at.width.toInt()] }
            }
        }
        assertEquals(pack.size * FaceStyle.entries.size, drawn.toSet().size)
    }

    @Test
    fun noTwoColorCardsLookAlikeHoweverSmall() {
        val signs = CardSign.entries.flatMap { sign -> (if (sign.counts) listOf(2, 10) else listOf(0)).map { sign to it } }
        val cards = (CardColor.entries + null).flatMap { color -> signs.map { (sign, number) -> ColorCard(sign, number, color) } }
        compose.show {
            Column {
                Row { cards.forEach { PlayingCard(it, 1.dp, said = null) } }
                cards.chunked(10).forEach { row -> Row { row.forEach { PlayingCard(it, 36.dp) } } }
            }
        }

        val drawn = cards.map { compose.pixels(compose.onNodeWithContentDescription("$it")).buffer.toList() }
        assertEquals(cards.size, drawn.toSet().size)
    }

    @Test
    fun aJokerIsReadAloudByItsColorAndDrawnInItHoweverSmallTheCard() {
        var red = Color.Unspecified
        compose.show {
            red = LocalTableColors.current.cardRed
            Row { for (width in listOf(1, 8, 70)) twoJokers.forEach { PlayingCard(it, width.dp) } }
        }

        val showRed = listOf("red joker", "black joker").map { joker ->
            val largest = compose.onAllNodesWithContentDescription(joker).assertCountEquals(3).onLast()

            compose.pixels(largest).buffer.any { it == red.toArgb() }
        }
        assertEquals(listOf(true, false), showRed)
    }
}
