package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.ui.Picture

/** What the cards on the table are. */
val LocalDeck = staticCompositionLocalOf { Deck.PLAYING }

internal val CardColor.ink get() = when (this) {
    CardColor.RED -> Color(0xFFE4151C)
    CardColor.YELLOW -> Color(0xFFF2D600)
    CardColor.GREEN -> Color(0xFF2FA234)
    CardColor.BLUE -> Color(0xFF0F6BD0)
}

/** The whole of [card], or the back of any, as the deck has it. */
@Composable
internal fun DeckCard(card: ColorCard?) {
    for (picture in deckPictures(LocalDeck.current, card)) {
        Picture(picture, Modifier.fillMaxSize(), card?.color?.ink ?: Color.Black)
    }
}

/** Every one of [colors] at once. */
@Composable
internal fun ColorsMark(modifier: Modifier, colors: List<Color> = CardColor.entries.map { it.ink }) {
    val sweep = 360f / colors.size

    Canvas(modifier) {
        colors.forEachIndexed { index, color -> drawArc(color, startAngle = sweep * index, sweepAngle = sweep, useCenter = true) }
    }
}
