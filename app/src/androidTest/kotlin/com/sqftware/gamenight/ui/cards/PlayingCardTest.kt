package com.sqftware.gamenight.ui.cards

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.show
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.LocalTableColors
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

        compose.onRoot().captureToImage()
    }

    @Test
    fun aJokerIsReadAloudByItsColorAndDrawnInItHoweverSmallTheCard() {
        var red = Color.Unspecified
        compose.show {
            red = LocalTableColors.current.cardRed
            Row { for (width in listOf(1, 8, 70)) twoJokers.forEach { PlayingCard(it, width.dp) } }
        }

        val showRed = listOf("red joker", "black joker").map { joker ->
            val largest = compose.onAllNodesWithContentDescription(joker).assertCountEquals(3).onLast().captureToImage()

            IntArray(largest.width * largest.height).also(largest::readPixels).any { it == red.toArgb() }
        }
        assertEquals(listOf(true, false), showRed)
    }
}
