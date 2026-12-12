package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.WedgeColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Parts of it in shares of its place, as `.drum` in style.css has them: how wide the posts beside it are, and its radius
private const val POST = 0.13f
private const val RADIUS = 0.49f

/** How large its print is, for the height of a wedge, and the widest of it for the width of one. */
private const val PRINT = 0.85f
private const val WIDEST = 0.48f

/** The most that is read of a wedge, which is whatever another phone sends. */
private const val LONGEST = 3
private const val BULBS = 22

private val Behind = Color(0xFF17151C)
private val Silver = listOf(Color(0xFF9BA0A8), Color(0xFFF6F7F9), Color(0xFF9BA0A8))
private val Bulb = listOf(Color.White, Color(0xFFFFF1C4), Color(0xFFCFA64E))
private val Gilt = Color(0xFFD9B04C)
private val Arrow = listOf(Color(0xFFFF4A3A), Color(0xFFB40F14))
private val ArrowEdge = Color(0xFF4A0608)

/** The dark that it turns away into, above and below. */
private val Away = arrayOf(0f to Color(0xD9000000), 0.25f to Color(0x40000000), 0.42f to Color.Transparent, 0.58f to Color.Transparent, 0.75f to Color(0x40000000), 1f to Color(0xD9000000))

private val WedgeColor.ground get() = if (this == WedgeColor.GREEN) Color(0xFF4BE04E) else Color(0xFF0C0A0E)
private val WedgeColor.ink get() = when (this) {
    WedgeColor.GREEN -> Color(0xFF0B5E3C)
    WedgeColor.RED -> Color(0xFFE3202C)
    else -> Color.White
}

/** A [wheel] seen from its edge between two posts of lights, with so much of its way [left], from 1 to 0. */
@Composable
internal fun WheelOnEdge(wheel: PrizeWheel, left: () -> Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val apart = 2 * PI / wheel.wedges.size
    val words = wheel.wedges.map { it.words.cutToShow(LONGEST) }

    Spacer(
        modifier.clipToBounds().clearAndSetSemantics { contentDescription = "at ${words[wheel.stop]}" }.drawWithCache {
            val tallest = size.height * RADIUS * 2 * sin(apart / 2).toFloat()
            val style = TextStyle(fontSize = minOf(tallest * PRINT, size.width * (1 - 2 * POST) * WIDEST).toSp(), fontFamily = Lettering, fontWeight = FontWeight.Black)
            val prints = words.map { measurer.measure(it, style) }

            onDrawBehind {
                drawRect(Behind)
                wheel.wedges.forEachIndexed { index, (_, color) ->
                    val at = (index - wheel.stop - wheel.turned * left()) * apart
                    val middle = size.height * (0.5f + RADIUS * sin(at).toFloat())

                    if (cos(at) > 0) wedge(color, prints[index], middle, tallest, share = cos(at).toFloat())
                }
                drawRect(Brush.verticalGradient(*Away))
                posts()
                arrow()
            }
        },
    )
}

/** With silver between it and the next. Away from the middle, only a [share] of how tall it is can be seen. */
private fun DrawScope.wedge(color: WedgeColor, print: TextLayoutResult, middle: Float, tallest: Float, share: Float) {
    val (from, wide) = size.width * POST to size.width * (1 - 2 * POST)
    val at = Offset(center.x, middle)

    scale(1f, share, at) {
        drawRect(color.ground, Offset(from, middle - tallest / 2), Size(wide, tallest))
        for (edge in listOf(-0.5f, 0.465f)) drawRect(Brush.horizontalGradient(Silver, from, from + wide), Offset(from, middle + tallest * edge), Size(wide, tallest * 0.035f))
        for ((ink, style) in listOf(Gilt to Stroke(tallest * 0.13f, join = StrokeJoin.Round), color.ink to Fill)) {
            drawText(print, ink, at - Offset(print.size.width / 2f, print.size.height / 2f), drawStyle = style)
        }
    }
}

private fun DrawScope.posts() {
    val (wide, each) = size.width * POST to size.height / BULBS

    for (from in listOf(0f, size.width - wide)) {
        drawRect(Brush.horizontalGradient(Silver, from, from + wide), Offset(from, 0f), Size(wide, size.height))
        for (bulb in 0 until BULBS) Offset(from + wide / 2, (bulb + 0.5f) * each).let { drawCircle(Brush.radialGradient(Bulb, it, wide / 3), wide / 3, it) }
    }
}

private fun DrawScope.arrow() {
    val high = size.height * 0.05f
    val shape = Path().apply {
        moveTo(size.width * 0.8f, center.y)
        lineTo(size.width, center.y - high)
        lineTo(size.width, center.y + high)
        close()
    }

    drawPath(shape, Brush.verticalGradient(Arrow, center.y - high, center.y + high))
    drawPath(shape, ArrowEdge, style = Stroke(size.width * 0.008f))
}
