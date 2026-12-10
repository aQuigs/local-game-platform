package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.ui.theme.LocalTableColors

private val DeedGroup.color get() = when (this) {
    DeedGroup.BROWN -> Color(0xFF8A5638)
    DeedGroup.LIGHT_BLUE -> Color(0xFFA6DCF2)
    DeedGroup.PINK -> Color(0xFFD6408C)
    DeedGroup.ORANGE -> Color(0xFFF0932B)
    DeedGroup.RED -> Color(0xFFD62F2F)
    DeedGroup.YELLOW -> Color(0xFFF7DC3C)
    DeedGroup.GREEN -> Color(0xFF218C4E)
    DeedGroup.DARK_BLUE -> Color(0xFF20509E)
    DeedGroup.RAILROAD -> Color(0xFF2C2A2E)
    DeedGroup.UTILITY -> Color(0xFFC4C0B4)
}

fun Deed.spoken() = "$this, ${group.word}"

/** A band of its group's color, which says so too for those who cannot tell colors apart, over its name. All of it keeps to the left, which shows in a hand. */
@Composable
internal fun DeedFace(deed: Deed, width: Dp) {
    val ink = LocalTableColors.current.cardInk
    val band = deed.group.color

    Column(Modifier.fillMaxSize().padding(width * 0.05f).border(width * 0.015f, ink)) {
        Box(Modifier.fillMaxWidth().height(width * 0.44f).background(band).border(width * 0.015f, ink).padding(horizontal = width * 0.06f), Alignment.CenterStart) {
            Text(deed.group.word.uppercase(), style = type(width * 0.13f, if (band.luminance() > 0.3f) ink else Color.White))
        }

        // As large as its longest word lets it be
        val longest = "$deed".split(' ').maxOf { it.length }
        Text("$deed", Modifier.padding(start = width * 0.06f, top = width * 0.08f), style = type(width * minOf(0.165f, 1.3f / longest), ink))
    }
}

/** Sized from the card, as [CardIndex] is. */
@Composable
private fun type(size: Dp, color: Color) =
    with(LocalDensity.current) { TextStyle(color = color, fontWeight = FontWeight.Bold, fontSize = size.toSp(), lineHeight = 1.15.em, letterSpacing = (-0.02).em) }
