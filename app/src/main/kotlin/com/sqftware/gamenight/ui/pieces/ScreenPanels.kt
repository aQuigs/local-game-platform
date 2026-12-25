package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R

private val Print = PictureSheet(R.drawable.thumbprint)

private val Glass = Color(0xD0000000)
private val GlassEdge = Color(0xFF2C7A34)
private val GreenLight = listOf(Color(0xFF3FB649), Color(0xFF14701F))
private val RedLight = listOf(Color(0xFFF2544A), Color(0xFFB0090C))
private val YellowLight = listOf(Color(0xFFDDB02E), Color(0xFF8F6A0C))

private val Planks = listOf(Color(0xFF8A5A30), Color(0xFF6E4422), Color(0xFF7D5029))
private val Gap = Color(0xFF2A170A)
private val Iron = Color(0xFF3A3A3E)

private val Leather = listOf(Color(0xFF2E2E33), Color(0xFF141417))
private val Strap = Color(0xFF050506)
private val Paper = Color(0xFFF7F1DF)
private val Rule = Color(0xFFB9CBE0)
private val Margin = Color(0xFFD98C88)

internal val DarkScreen = PanelLook(Color.White, across = 0.94f, high = 0.9f) {
    drawRect(Glass)
    drawRect(GlassEdge, style = Stroke(1.dp.toPx()))
}
internal val GreenScreen = lit(GreenLight)
internal val RedScreen = lit(RedLight)
internal val YellowScreen = lit(YellowLight)

internal val GreenPrint = PanelLook(Color.White, across = 1f, high = 1f, sheet = Print, dye = ColorFilter.tint(Color(0xFF3AC84A)))
internal val DarkPrint = PanelLook(Color.White, across = 1f, high = 1f, sheet = Print, dye = ColorFilter.tint(Color(0xFF06080A)))

internal val Trapdoor = PanelLook(Color(0xFFFFF3D6), across = 0.7f, high = 0.8f) {
    val plank = size.width / 5

    repeat(5) { drawRect(Planks[it % Planks.size], Offset(plank * it, 0f), Size(plank, size.height)) }
    repeat(4) { drawLine(Gap, Offset(plank * (it + 1), 0f), Offset(plank * (it + 1), size.height), 1.dp.toPx()) }
    drawRect(Iron, style = Stroke(size.minDimension * 0.12f))
}

internal val Journal = PanelLook(Color(0xFFD9C79A), across = 0.7f, high = 0.5f) {
    val corner = CornerRadius(size.height * 0.1f)

    drawRoundRect(Brush.verticalGradient(Leather), cornerRadius = corner)
    drawRect(Strap, Offset(size.width * 0.91f, 0f), Size(size.width * 0.025f, size.height))
}

internal val Page = PanelLook(Ink, across = 0.86f, high = 0.9f) {
    drawRect(Paper)
    for (line in 1..5) drawLine(Rule, Offset(0f, size.height * line / 6), Offset(size.width, size.height * line / 6), 1.dp.toPx())
    drawLine(Margin, Offset(size.width * 0.05f, 0f), Offset(size.width * 0.05f, size.height), 1.dp.toPx())
}

private fun lit(light: List<Color>) = PanelLook(Color.White, across = 0.94f, high = 0.9f) { drawRect(Brush.radialGradient(light, radius = size.maxDimension * 0.6f)) }
