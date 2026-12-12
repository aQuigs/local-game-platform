package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val Grout = Color(0xFF07090F)
private val TileInk = Color(0xFF0B0B0D)
private val Strip = listOf(Color(0xFF0B1A6A), Color(0xFF1F49C8), Color(0xFF1F49C8), Color(0xFF0B1A6A))
private val StripEdge = Color(0xFF58C4FF)

internal val SpareTile = tile(Color(0x663CC39A)) { Brush.radialGradient(listOf(Color(0xFF2FA57E), Color(0xFF17805F), Color(0xFF0B5A45)), radius = size.maxDimension * 0.7f) }
internal val LetterTile = tile(Color.White) { Brush.verticalGradient(listOf(Color.White, Color(0xFFF1ECF4), Color(0xFFDCD5E3))) }
internal val LitTile = tile(Color(0xFF8FB0FF)) { Brush.radialGradient(listOf(Color(0xFF5B8DFF), Color(0xFF1B3DF0), Color(0xFF0F22B4)), radius = size.maxDimension * 0.7f) }

/** Lit from behind, in a black frame. */
private fun tile(edge: Color, light: DrawScope.() -> Brush) = PanelLook(TileInk, across = 0.88f, high = 0.8f) {
    val lit = Rect(Offset.Zero, size).deflate(size.minDimension * 0.04f)

    drawRect(Grout)
    drawRect(light(), lit.topLeft, lit.size)
    drawRect(edge, lit.topLeft, lit.size, style = Stroke(1.dp.toPx()))
}

internal val Caption = PanelLook(Color.White, across = 0.9f, high = 0.86f) {
    drawRect(Brush.horizontalGradient(Strip))
    for (edge in listOf(0f, size.height)) drawLine(StripEdge, Offset(0f, edge), Offset(size.width, edge), 2.dp.toPx())
}
