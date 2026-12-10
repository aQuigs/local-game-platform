package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.ui.Picture

private val DeedGroup.color get() = when (this) {
    DeedGroup.BROWN -> Color(0xFF8A5638)
    DeedGroup.LIGHT_BLUE -> Color(0xFFA6DCF2)
    DeedGroup.PINK -> Color(0xFFD6408C)
    DeedGroup.ORANGE -> Color(0xFFF0932B)
    DeedGroup.RED -> Color(0xFFD62F2F)
    DeedGroup.YELLOW -> Color(0xFFF7DC3C)
    DeedGroup.GREEN -> Color(0xFF218C4E)
    DeedGroup.DARK_BLUE -> Color(0xFF1268B3)
    DeedGroup.RAILROAD -> Color(0xFF2C2A2E)
    DeedGroup.UTILITY -> Color(0xFFC4C0B4)
}

fun Deed?.spoken() = if (this == null) "Face-down card" else "$this, ${group.word}"

private val Ink = Color(0xFF1E1B16)
private val BackInk = Color(0xFFC8281E)

/** As near as a free one comes to what deeds are printed in. */
private val Lettering = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map { Font(R.font.jost, it, variationSettings = FontVariation.Settings(it, FontStyle.Normal)) })

/** The name of its property, in a band of its group's color or under a picture, over what it charges. */
@Composable
internal fun BoxScope.DeedFace(deed: Deed, width: Dp) {
    val property = deed.property
    val picture = property.picture

    Column(
        Modifier.matchParentSize().background(Color.White).padding(width * 0.04f).border(width * 0.008f, Ink).padding(width * 0.03f),
        Arrangement.SpaceBetween,
        Alignment.CenterHorizontally,
    ) {
        if (picture != null) {
            Picture(deedPicture(picture), Modifier.size(width * 0.34f))
            Heading(property, width, Ink)
        } else {
            val band = deed.group.color
            val onBand = if (band.luminance() > 0.3f) Ink else Color.White

            Column(Modifier.fillMaxWidth().height(width * 0.2f).background(band).border(width * 0.008f, Ink), Arrangement.Center, Alignment.CenterHorizontally) {
                Line("TITLE DEED", width * 0.042f, onBand, FontWeight.Medium, spacing = 0.25f)
                Heading(property, width, onBand)
            }
        }

        Line(property.rent.uppercase(), width * 0.072f)

        Column(Modifier.fillMaxWidth().padding(horizontal = width * 0.06f)) {
            for ((what, charge) in property.raises) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Line(what, width * 0.072f)
                    Line(charge, width * 0.072f)
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            for (term in property.terms) {
                Line(term, width * 0.072f)
            }
        }
    }
}

@Composable
internal fun BoxScope.DeedBack(width: Dp) {
    Box(Modifier.matchParentSize().background(Color.White).padding(width * 0.08f).background(BackInk))
    Picture(deedPicture("DEED"), Modifier.align(Alignment.Center).size(width * 0.5f), Color.White)
}

/** On one line, as large as that lets it be. */
@Composable
private fun Heading(property: Property, width: Dp, ink: Color) =
    Line(property.heading.uppercase(), width * minOf(0.076f, 1.12f / property.heading.length), ink, FontWeight.Bold)

/** Sized from the card, as [CardIndex] is. */
@Composable
private fun Line(text: String, size: Dp, ink: Color = Ink, weight: FontWeight = FontWeight.Normal, spacing: Float = 0.02f) {
    val fontSize = with(LocalDensity.current) { size.toSp() }

    // The font asks for more room around a line than a deed has
    Text(text, Modifier.height(size * 1.15f).wrapContentHeight(unbounded = true), softWrap = false, style = TextStyle(ink, fontSize, weight, fontFamily = Lettering, letterSpacing = spacing.em, textAlign = TextAlign.Center))
}
