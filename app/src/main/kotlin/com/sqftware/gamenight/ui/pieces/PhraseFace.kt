package com.sqftware.gamenight.ui.pieces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.phone.fontIn

/** What is printed on one may be whatever another phone sends. */
private const val LONGEST = 160

/** What is over its words, and those, as they are shown. */
@Composable
internal fun Phrase.lines(): List<String> = listOf(lead, words).map { LocalWording.current.of(it).cutToShow(LONGEST) }

/** Written on with a marker. */
internal val Scrawl = FontFamily(fontIn(R.font.marker))

internal val Paper.color get() = when (this) {
    Paper.WHITE -> Color.White
    Paper.YELLOW -> Color(0xFFFBE36B)
    Paper.GREEN -> Color(0xFFCFE6C0)
    Paper.RED -> Color(0xFFF48A7C)
}
