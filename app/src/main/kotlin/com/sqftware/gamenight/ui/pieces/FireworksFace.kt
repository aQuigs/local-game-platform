package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.core.graphics.toColorInt
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardPictures
import com.sqftware.gamenight.table.Fireworks
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.picturesIn

private val sky = PictureSheet(R.drawable.hanabisky)
private val fires = PictureSheet(R.drawable.hanabifires, columns = 6)
private val symbols by lazy { picturesIn(CardPictures.hanabi) }

/** All of a front of Hanabi. */
@Composable
internal fun FireworksFace(card: Fireworks) {
    val lit = fires.read(LocalResources.current)
    val ink = Color(card.ink.toColorInt())

    Box(
        Modifier.fillMaxSize().pictured(sky).drawBehind {
            for (burst in card.bursts) put(fires, lit, Rect(Offset(burst.left * size.width, burst.top * size.height), Size(burst.wide, burst.wide) * size.width), column = card.at)
        },
    )
    for (symbol in card.symbols) Picture(symbols.getValue(symbol), Modifier.fillMaxSize(), ink)
}
