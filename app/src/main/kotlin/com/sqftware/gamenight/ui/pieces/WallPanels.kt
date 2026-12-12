package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val Print = Color.White
private val PricePrint = Color(0xFFF0B44A)
private val Glass = listOf(Color(0xFF1C36D6), Color(0xFF0B1A94))
private val GlassEdge = Color(0xFF02051C)
private val Glow = listOf(Color(0xFFFFF3D6), Color(0xFFFFA24D))

internal val Screen = PanelLook(Print, across = 0.96f, high = 0.86f) { screen() }
internal val Price = PanelLook(PricePrint, across = 0.84f, high = 0.62f) { screen() }

internal val Light = PanelLook(Print, across = 1f, high = 1f) { left ->
    val lit = part((1 - left) / 2, 0.2f, (1 + left) / 2, 0.8f)

    drawRoundRect(Brush.verticalGradient(Glow, lit.top, lit.bottom), lit.topLeft, lit.size, CornerRadius(lit.height / 2))
}

private fun DrawScope.screen() {
    val corner = CornerRadius(3.dp.toPx())

    drawRoundRect(Brush.radialGradient(Glass, Offset(center.x, size.height * 0.3f), size.maxDimension * 0.75f), cornerRadius = corner)
    drawRoundRect(GlassEdge, cornerRadius = corner, style = Stroke(1.dp.toPx()))
}
