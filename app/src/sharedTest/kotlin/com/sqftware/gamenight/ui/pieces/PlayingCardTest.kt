package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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
import com.sqftware.gamenight.table.Deck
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
                        // As in a row with no room left
                        PlayingCard(card = null, 9.dp, Modifier.width(0.dp))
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
    fun noTwoCardsOfADeckLookAlike() {
        fun of(colors: List<CardColor?>, vararg signs: CardSign, numbers: Iterable<Int> = listOf(0)) = colors.flatMap { color -> signs.flatMap { sign -> numbers.map { ColorCard(sign, it, color) } } }
        val colors = CardColor.entries
        val wilds = colors + null
        val decks = mapOf(
            Deck.OVAL to of(colors, CardSign.NUMBER, numbers = 0..9) + of(colors, CardSign.SKIP, CardSign.REVERSE) + of(wilds, CardSign.WILD) + of(wilds, CardSign.WILD_DRAW, numbers = 4..4) + of(colors, CardSign.PLUS, numbers = 2..2),
            Deck.MERCILESS to of(colors, CardSign.NUMBER, numbers = 0..9) + of(colors, CardSign.SKIP, CardSign.SKIP_ALL, CardSign.REVERSE, CardSign.DISCARD_ALL) + of(colors, CardSign.PLUS, numbers = listOf(2, 4)) +
                of(wilds, CardSign.WILD_REVERSE_DRAW, numbers = listOf(4)) + of(wilds, CardSign.WILD_DRAW, numbers = listOf(6, 10)) + of(wilds, CardSign.WILD_ROULETTE),
            Deck.BANDED to of(colors, CardSign.NUMBER, numbers = 1..12) + of(listOf(null), CardSign.SKIP, CardSign.WILD),
            Deck.NUMERAL to of(listOf(null), CardSign.NUMBER, numbers = 1..12) + of(listOf(null), CardSign.WILD),
            Deck.DECO to of(listOf(null), CardSign.NUMBER, numbers = 0..13) + of(listOf(null), CardSign.FREEZE, CardSign.HEART, CardSign.ONE_MORE, CardSign.SWAP, CardSign.STEAL, CardSign.DISCARD),
        )
        compose.show {
            Column {
                for ((deck, cards) in decks) {
                    CompositionLocalProvider(LocalDeck provides deck) {
                        (cards + null).chunked(16).forEach { row ->
                            Row { row.forEach { card -> "$deck $card".let { if (card == null) PlayingCard(card, 20.dp, said = it) else PlayingCard(card, 20.dp, said = it) } } }
                        }
                    }
                }
            }
        }

        val drawn = decks.flatMap { (deck, cards) -> (cards + null).map { compose.pixels(compose.onNodeWithContentDescription("$deck $it")).buffer.toList() } }
        assertEquals(drawn.size, drawn.toSet().size)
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
