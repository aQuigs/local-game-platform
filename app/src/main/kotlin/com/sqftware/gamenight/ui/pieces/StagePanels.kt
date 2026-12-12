package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val Surround = Color(0xFF7A2E08)
private val Glow = listOf(Color(0xFFFFF0B8), Color(0xFFFFC64A), Color(0xFFEE7F16))
private val Bulb = listOf(Color.White, Color(0xFFFFE9A0), Color(0xFFC77A10))
private val DoorFrame = Color(0xFF9DD3F2)
private val Door = listOf(Color(0xFF2E86D1), Color(0xFF1B5CA8))
private val DoorPanel = listOf(Color(0xFF6A4BC4), Color(0xFF41299A))
private val Wood = listOf(Color(0xFF5BE04A), Color(0xFF1E9E2C))
private val Bevel = listOf(Color(0xFFF2F5EE), Color(0xFF8E9A8B))
private val TagCard = listOf(Color(0xFFFFE36B), Color(0xFFF2BE2C))
private val TagEdge = Color(0xFF17120A)
private val ShelfBack = listOf(Color.White, Color(0xFFDCE3EA))
private val ShelfFront = listOf(Color(0xFF2B78C9), Color(0xFF144E92))

/** How many bulbs there are from its top to its foot, around it. */
private const val BULBS = 6

internal val Stage = PanelLook(Color(0xFF2B1300), across = 0.88f, high = 0.6f) {
    val each = size.height / BULBS
    val across = (size.width / each).roundToInt().coerceAtLeast(2)

    drawRect(Surround)
    for (column in 0 until across) for (row in 0 until BULBS) if (column % (across - 1) == 0 || row % (BULBS - 1) == 0) {
        val at = Offset((column + 0.5f) * size.width / across, (row + 0.5f) * each)

        drawCircle(Brush.radialGradient(Bulb, at, each * 0.36f), each * 0.36f, at)
    }
    drawRect(Brush.radialGradient(Glow, center, size.width * 0.6f), Offset(each, each), Size(size.width - 2 * each, size.height - 2 * each))
}

/** Panels in frames, each about as wide as it is tall. */
internal val Doors = PanelLook(Color.White, across = 0.9f, high = 0.6f) {
    val rows = (size.height * 2 / size.width).roundToInt().coerceAtLeast(1)
    val columns = (size.width / size.height * rows).roundToInt()
    val frame = Size(size.width / columns, size.height / rows)

    drawRect(Brush.verticalGradient(Door))
    for (column in 0 until columns) for (row in 0 until rows) {
        val corner = Offset((column + 0.22f) * frame.width, (row + 0.22f) * frame.height)

        drawRect(DoorFrame, Offset(column * frame.width, row * frame.height), frame, style = Stroke(1.5.dp.toPx()))
        drawRect(Brush.linearGradient(DoorPanel, corner, corner + Offset(frame.width, frame.height) * 0.56f), corner, frame * 0.56f)
    }
}

internal val RedLectern = lectern(Color(0xFFE8412F), Color(0xFFA30F14))
internal val GreenLectern = lectern(Color(0xFF12A04A), Color(0xFF04602B))
internal val GoldLectern = lectern(Color(0xFFE58A12), Color(0xFF9A5200))
internal val BlueLectern = lectern(Color(0xFF2B4BE0), Color(0xFF0D1C93))

/** With a screen that is [light] in the middle and [dark] above and below. */
private fun lectern(light: Color, dark: Color) = PanelLook(Color(0xFFF1FFF0), across = 0.8f, high = 0.72f) {
    val edge = size.minDimension * 0.07f

    for ((inset, colors) in listOf(0f to Wood, edge to Bevel, edge * 1.5f to listOf(dark, light, light, dark))) {
        drawRoundRect(Brush.verticalGradient(colors), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), CornerRadius(edge))
    }
}

internal val Tag = PanelLook(TagEdge, across = 0.74f, high = 0.8f) {
    val line = 1.5.dp.toPx()
    val (right, foot) = size.width - line to size.height - line
    val cut = size.height * 0.28f
    val card = Path().apply {
        moveTo(cut, line)
        lineTo(right, line)
        lineTo(right, foot)
        lineTo(cut, foot)
        lineTo(line, size.height - cut)
        lineTo(line, cut)
        close()
    }

    drawPath(card, Brush.verticalGradient(TagCard))
    drawPath(card, TagEdge, style = Stroke(line))
    for ((color, style) in listOf(Color.White to Fill, TagEdge to Stroke(line))) drawCircle(color, size.height * 0.07f, Offset(cut * 0.72f, center.y), style = style)
}

/** With room under what it says for a price. */
internal val Shelf = PanelLook(Color(0xFF14202E), across = 0.9f, high = 0.46f, above = 0.04f) {
    val front = part(0f, 0.53f, 1f, 1f)
    val edge = 2.dp.toPx()

    drawRect(Brush.verticalGradient(ShelfBack))
    drawRect(Brush.verticalGradient(ShelfFront, front.top, front.bottom), front.topLeft, front.size)
    drawRect(Brush.verticalGradient(Bevel, front.top - edge, front.top + edge), Offset(0f, front.top - edge), Size(size.width, edge * 2))
}

/** A picture, and nothing else. */
internal val Chip = PanelLook(Color.White, across = 1f, high = 1f, sheet = PlinkoChip)
