package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import com.sqftware.gamenight.R

private val Balls = PictureSheet(R.drawable.goldballs, columns = 3)
private val Round = GenericShape { size, _ -> addOval(Rect(Offset(size.width * 0.5f, size.height * 0.42f), size.width * 0.385f)) }

private val Nickel = listOf(Color(0xFFF7F5F0), Color(0xFFC9C5BC), Color(0xFFE9E6DF), Color(0xFF8F8A80))
private val NickelEdge = Color(0xFF5E5A52)
private val Dished = listOf(Color(0xFFE8473A), Color(0xFFB01912), Color(0xFF5E0805))

internal val Ball = PanelLook(Color.White, across = 0.6f, high = 0.3f, sheet = Balls, outline = Round)
internal val YellowBall = PanelLook(Color.Black, across = 0.66f, high = 0.3f, above = 0.245f, sheet = Balls, picture = 1, outline = Round)
internal val RedBall = PanelLook(Color.Black, across = 0.63f, high = 0.17f, above = 0.31f, sheet = Balls, picture = 2, outline = Round)

internal val NamePlate = PanelLook(Ink, across = 0.78f, high = 0.8f, outline = GenericShape { size, _ -> addOval(size.toRect()) }) {
    drawOval(Brush.verticalGradient(Nickel))
    drawOval(NickelEdge, style = Stroke(size.height * 0.05f))
}

internal val Dish = PanelLook(Color.White, across = 0.9f, high = 0.9f) {
    drawOval(Brush.verticalGradient(Dished))
    drawOval(Dished.last(), Offset(size.width * 0.06f, size.height * 0.08f), Size(size.width * 0.88f, size.height * 0.5f))
}
