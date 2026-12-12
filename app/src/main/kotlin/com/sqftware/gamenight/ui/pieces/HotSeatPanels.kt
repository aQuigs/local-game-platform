package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private val Amber = Color(0xFFFFA526)
private val Glow = Color(0xFF6FA8F5)
private val Night = listOf(Color(0xFF0A1230), Color(0xFF02040C))
private val Lit = listOf(Color(0xFFFFC352), Color(0xFFEE8A0C))
private val Right = listOf(Color(0xFF4FD36B), Color(0xFF14863A))
private val Spot = listOf(Color(0xFF1C4FB8), Color(0xFF1A2C78), Color(0xFF6B5A35), Color(0xFF1A2C78), Color(0xFF1C4FB8))
private val Bars = listOf(Color(0xFFB45CF0), Color(0xFF2E6BF0))
private val Oval = listOf(Color(0xFF2C5FD0), Color(0xFF0C1C58))
private val Red = Color(0xFFE3202B)

internal val AskedPanel = PanelLook(Color.White, across = 0.86f, high = 0.8f) { lozenge(Brush.verticalGradient(Night)) }
internal val AnswerPanel = answer(Color.White, Night, Amber)
internal val FinalPanel = answer(Color.Black, Lit, Color.White)
internal val RightPanel = answer(Color.Black, Right, Color.White)

private fun answer(ink: Color, light: List<Color>, letter: Color) =
    PanelLook(ink, across = 0.82f, high = 0.78f, lead = Lead.BESIDE, leadInk = letter) { lozenge(Brush.verticalGradient(light)) }

internal val Winnings = PanelLook(Amber, across = 0.6f, high = 0.62f) {
    lozenge(Brush.horizontalGradient(Spot))
    for (x in listOf(0.14f, 0.86f)) {
        val lamp = Offset(size.width * x, center.y)
        val around = size.height * 0.2f

        drawCircle(Brush.radialGradient(listOf(Color.White, Amber, Color.Transparent), lamp, around), around, lamp)
    }
}

/** With a point at each end, where it meets the one beside it. */
private fun DrawScope.lozenge(light: Brush) {
    val box = part(0f, 0.04f, 1f, 0.96f)
    val tip = minOf(box.height * 0.3f, box.width * 0.06f)
    val edge = Path().apply {
        moveTo(box.left, box.center.y)
        lineTo(box.left + tip, box.top)
        lineTo(box.right - tip, box.top)
        lineTo(box.right, box.center.y)
        lineTo(box.right - tip, box.bottom)
        lineTo(box.left + tip, box.bottom)
        close()
    }

    drawPath(edge, light)
    drawPath(edge, Glow, style = Stroke(1.5.dp.toPx()))
}

internal val Rung = rung(Amber)
internal val SafeRung = rung(Color.White)
internal val LitRung = rung(Color.Black) { drawRect(Brush.verticalGradient(Lit)) }

private fun rung(ink: Color, draw: DrawScope.(Float) -> Unit = {}) = PanelLook(ink, across = 0.88f, high = 0.96f, lead = Lead.APART, draw = draw)

internal val ChartBar = PanelLook(Color.White, across = 1f, high = 1f) { drawRect(Brush.verticalGradient(Bars)) }

internal val HelpOval = PanelLook(Color.White, across = 0.8f, high = 0.6f) { oval() }
internal val Audience = pictured("M8.5 7.5A3.5 3.5 0 1 1 15.5 7.5A3.5 3.5 0 1 1 8.5 7.5ZM5.5 20C5.5 14.5 8.5 12.5 12 12.5C15.5 12.5 18.5 14.5 18.5 20ZM2 9.5A2.5 2.5 0 1 1 7 9.5A2.5 2.5 0 1 1 2 9.5ZM0 18.5C0 14.5 2 13 4.5 13C5 13 5.7 13.1 6.2 13.3C4.8 14.6 4.1 16.2 4 18.5ZM17 9.5A2.5 2.5 0 1 1 22 9.5A2.5 2.5 0 1 1 17 9.5ZM24 18.5C24 14.5 22 13 19.5 13C19 13 18.3 13.1 17.8 13.3C19.2 14.6 19.9 16.2 20 18.5Z")
internal val Telephone = pictured("M3 5C3 4 4 3 5 3H8C8.8 3 9.2 3.5 9.4 4.2L10.2 7.4C10.4 8.1 10.2 8.7 9.7 9.1L7.9 10.6C9.1 13 11 14.9 13.4 16.1L14.9 14.3C15.3 13.8 15.9 13.6 16.6 13.8L19.8 14.6C20.5 14.8 21 15.2 21 16V19C21 20 20 21 19 21C10.2 21 3 13.8 3 5Z")

/** With a picture on it whose [path] is drawn 24 wide and tall, as the page has it too. */
private fun pictured(path: String): PanelLook {
    val picture by lazy { PathParser().parsePathString(path).toPath() }

    return PanelLook(Color.White, across = 0.8f, high = 0.6f) {
        val across = size.height * 0.6f

        oval()
        translate(center.x - across / 2, center.y - across / 2) { scale(across / 24, Offset.Zero) { drawPath(picture, Color.White) } }
    }
}

private fun DrawScope.oval() {
    val box = part(0.04f, 0.04f, 0.96f, 0.96f)

    drawOval(Brush.verticalGradient(Oval), box.topLeft, box.size)
    drawOval(Glow, box.topLeft, box.size, style = Stroke(1.5.dp.toPx()))
}

internal val Cross = PanelLook(Color.White, across = 1f, high = 1f) {
    val box = part(0.12f, 0.12f, 0.88f, 0.88f)

    drawLine(Red, box.topLeft, box.bottomRight, 4.dp.toPx(), StrokeCap.Round)
    drawLine(Red, box.topRight, box.bottomLeft, 4.dp.toPx(), StrokeCap.Round)
}
