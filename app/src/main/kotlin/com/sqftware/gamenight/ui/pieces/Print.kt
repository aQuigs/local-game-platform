package com.sqftware.gamenight.ui.pieces

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.ui.phone.fontIn

/** What the cards on the table are. */
val LocalDeck = staticCompositionLocalOf { Deck.PLAYING }

internal val Ink = Color(0xFF1E1B16)

/** What is read on this [color]. */
internal fun inkOn(color: Color) = if (color.luminance() > 0.3f) Ink else Color.White

internal val Lettering = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold, FontWeight.Black).map { fontIn(R.font.jost, it) })
