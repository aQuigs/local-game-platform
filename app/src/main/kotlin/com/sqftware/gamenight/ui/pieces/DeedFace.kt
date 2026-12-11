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
import androidx.compose.foundation.shape.CircleShape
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
    DeedGroup.BROWN -> Color(0xFF8C5237)
    DeedGroup.LIGHT_BLUE -> Color(0xFFAEE0F5)
    DeedGroup.PINK -> Color(0xFFD63A8E)
    DeedGroup.ORANGE -> Color(0xFFF0922B)
    DeedGroup.RED -> Color(0xFFDF2A2E)
    DeedGroup.YELLOW -> Color(0xFFFDEA1D)
    DeedGroup.GREEN -> Color(0xFF1FA352)
    DeedGroup.DARK_BLUE -> Color(0xFF0B6BB5)
    DeedGroup.RAILROAD -> Color(0xFF2C2A2E)
    DeedGroup.UTILITY -> Color(0xFFC4C0B4)
}

fun Deed?.spoken() = if (this == null) "Face-down card" else "$this, ${group.word}${if (isMortgaged) ", mortgaged" else ""}"

internal val Ink = Color(0xFF1E1B16)

/** What is read on this [color]. */
internal fun inkOn(color: Color) = if (color.luminance() > 0.3f) Ink else Color.White

private val BackInk = Color(0xFFC8281E)

/** As near as a free one comes to what deeds are printed in. */
internal val Lettering = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold, FontWeight.Black).map { Font(R.font.jost, it, variationSettings = FontVariation.Settings(it, FontStyle.Normal)) })

private val Print = TextStyle(Ink, fontFamily = Lettering, textAlign = TextAlign.Center, lineHeight = 1.15.em)

/** The name of its property, in a band of its group's color or under a picture, over what it charges. */
@Composable
internal fun BoxScope.DeedFace(property: Property, width: Dp) {
    val picture = property.picture

    Column(Modifier.matchParentSize().background(Color.White).padding(width * 0.045f).border(width * 0.006f, Ink).padding(width * 0.035f), horizontalAlignment = Alignment.CenterHorizontally) {
        if (picture != null) {
            Picture(deedPicture(picture), Modifier.size(width * 0.32f))
            Rule(width)
            Heading(property, width, Ink)
            Rule(width)
        } else {
            val band = property.group.color
            val ink = inkOn(band)

            Column(Modifier.fillMaxWidth().height(width * 0.18f).background(band).border(width * 0.008f, Ink), Arrangement.Center, Alignment.CenterHorizontally) {
                Line("TITLE DEED", width * 0.042f, ink, FontWeight.Medium, spacing = 0.25f)
                Heading(property, width, ink)
            }
        }

        Column(Modifier.fillMaxWidth().padding(width * 0.05f, width * 0.035f), horizontalAlignment = Alignment.CenterHorizontally) {
            for (term in property.terms) {
                Row(if ('\t' in term) Modifier.fillMaxWidth() else Modifier, Arrangement.SpaceBetween) {
                    for (part in term.split('\t')) Line(part, width * 0.06f)
                }
            }
        }

        Text(property.note, style = Print.copy(fontSize = with(LocalDensity.current) { (width * 0.034f).toSp() }))
    }
}

/** What is on the other side of it. */
@Composable
internal fun BoxScope.MortgagedFace(property: Property, width: Dp) = Column(Modifier.matchParentSize().background(Color.White).padding(vertical = width * 0.08f), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
    val dot = Modifier.size(width * 0.018f).background(Ink, CircleShape)
    val name = property.title.uppercase()
    val first = name.substringBeforeLast(' ')

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Line(first, width * minOf(0.095f, 0.95f / first.length), weight = FontWeight.Bold, spacing = 0.1f)
        if (first != name) Line(name.substringAfterLast(' '), width * 0.07f, weight = FontWeight.Bold, spacing = 0.1f)
    }
    Box(dot)
    Column(horizontalAlignment = Alignment.CenterHorizontally) { for (line in listOf("MORTGAGED", "FOR $${property.mortgage}")) Line(line, width * 0.08f) }
    Box(dot)
    Column(horizontalAlignment = Alignment.CenterHorizontally) { for (line in listOf("Card must be turned this side", "up if property is mortgaged")) Line(line, width * 0.055f) }
}

@Composable
internal fun BoxScope.DeedBack(width: Dp) {
    Box(Modifier.matchParentSize().background(Color.White).padding(width * 0.08f).background(BackInk))
    Picture(deedPicture("DEED"), Modifier.align(Alignment.Center).size(width * 0.5f), Color.White)
}

@Composable
private fun Rule(width: Dp) = Box(Modifier.padding(horizontal = width * 0.05f).fillMaxWidth().height(width * 0.006f).background(Ink))

/** On one line, as large as that lets it be. */
@Composable
private fun Heading(property: Property, width: Dp, ink: Color) =
    Line(property.heading.uppercase(), width * minOf(0.068f, 1.02f / property.heading.length), ink, FontWeight.Bold, spacing = 0.1f)

@Composable
private fun Line(text: String, size: Dp, ink: Color = Ink, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) =
    PrintedLine(text, size, Print.copy(ink, fontWeight = weight, letterSpacing = spacing.em))
