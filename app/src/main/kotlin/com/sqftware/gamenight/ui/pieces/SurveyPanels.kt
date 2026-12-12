package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val Glass = listOf(Color(0xFF3E86C6), Color(0xFF1B5596), Color(0xFF0D3468))
private val Bright = listOf(Color(0xFF8CC4EE), Color(0xFF3F83BE))
private val Shine = Color(0xFF9AD0F5)
private val Well = listOf(Color(0xFF0F2F66), Color(0xFF061638))
private val AmberRim = listOf(Color(0xFFFFB43A), Color(0xFFE07808), Color(0xFFA84E02))
private val Bulb = listOf(Color.White, Color(0xFFFFF0A8), Color(0x00FFD34D))
private val StrikeRed = Color(0xFFE8141C)
private val Backing = Color(0xCC12060A)

internal val Slot = PanelLook(Color.White, across = 0.3f, high = 0.56f) {
    val oval = Rect(center, size.height * 0.4f).let { Rect(it.left - it.width * 0.35f, it.top, it.right + it.width * 0.35f, it.bottom) }

    glass()
    drawOval(Brush.verticalGradient(Well, oval.top, oval.bottom), oval.topLeft, oval.size)
    drawOval(Shine, oval.topLeft, oval.size, style = Stroke(1.5.dp.toPx()))
}

internal val OpenSlot = PanelLook(Color.White, across = 0.94f, high = 0.96f, lead = Lead.BESIDE) { glass() }
internal val Count = PanelLook(Color.White, across = 0.8f, high = 0.64f) { glass(Bright) }

/** With a line of light along its top, and apart from those beside it. */
private fun DrawScope.glass(light: List<Color> = Glass) {
    val pane = part(0f, 0.03f, 1f, 0.97f)

    drawRect(Brush.verticalGradient(light, pane.top, pane.bottom), pane.topLeft, pane.size)
    drawLine(Shine, pane.topLeft, pane.topRight, 1.dp.toPx())
}

/** How wide the rim is, for its height. The bulbs on it are as far apart. */
private const val RIM = 0.08f

internal val BulbFrame = PanelLook(Color.White, across = 1f, high = 1f) {
    val rim = size.height * RIM
    val (across, down) = listOf(size.width, size.height).map { (it / rim).roundToInt() }
    val (wide, high) = size.width / across to size.height / down

    drawRoundRect(Brush.verticalGradient(AmberRim), cornerRadius = CornerRadius(rim))
    drawRect(Brush.verticalGradient(Well), Offset(wide, high), size.copy(size.width - wide * 2, size.height - high * 2))
    for (column in 0 until across) {
        for (row in if (column == 0 || column == across - 1) 0 until down else listOf(0, down - 1)) {
            val bulb = Offset(wide * (column + 0.5f), high * (row + 0.5f))

            drawCircle(Brush.radialGradient(Bulb, bulb, rim * 0.45f), rim * 0.45f, bulb)
        }
    }
}

internal val StrikeSign = PanelLook(Color.White, across = 1f, high = 1f) {
    val thick = size.minDimension * 0.08f
    val box = part(0.04f, 0.04f, 0.96f, 0.96f)
    val mark = part(0.22f, 0.22f, 0.78f, 0.78f)

    drawRect(Backing, box.topLeft, box.size)
    drawRect(StrikeRed, box.topLeft, box.size, style = Stroke(thick))
    drawLine(StrikeRed, mark.topLeft, mark.bottomRight, thick * 2.2f, StrokeCap.Square)
    drawLine(StrikeRed, mark.topRight, mark.bottomLeft, thick * 2.2f, StrokeCap.Square)
}
