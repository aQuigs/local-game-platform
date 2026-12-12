package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Wedge
import com.sqftware.gamenight.table.WedgeColor
import kotlin.math.pow

/** As near as a free one comes to what the wheels of game shows are lettered in. */
private val Slab = FontFamily(Font(R.font.chonburi))

/** How high a capital of that is, for the size of its print. */
private const val CAPITAL = 0.7f

/** How much thicker its strokes are than they are cut, for that height. */
private const val BOLDER = 0.04f

// Parts of a wheel in shares of its radius, as prizewheel.js has them: where wedges end and the hub begins, and what is on them starts and stops
private const val EDGE = 0.945f
private const val HUB = 0.4f
private const val TOP = 0.915f
private const val FOOT = 0.435f

/** Each line but the last, across, and the letters of that at most. */
private const val LINE = 0.052f
private const val TALLEST = 0.15f

/** There is no room for more. */
private const val LINES = 4

/** How much of its place is over it, for what points at a wedge. */
private const val OVER = 0.08f
private const val PINS = 3

/** The most that is read of a wedge, which is whatever another phone sends. */
private const val LONGEST = 24

private val Rim = Color(0xFF8D929B)
private val RimEdge = Color(0xFF2B2E35)
private val Pin = Color(0xFFE9EDF2)
private val Hub = Color(0xFF2F9A63)
private val HubEdge = Color(0xFF1D6B44)
private val Pointer = Color(0xFFF4F5F7)
private val PointerEdge = Color(0xFF555B66)
private val Shadow = Color.Black.copy(alpha = 0.27f)

private val WedgeColor.paint get() = when (this) {
    WedgeColor.RED -> Color(0xFFD3202F)
    WedgeColor.ORANGE -> Color(0xFFF4571F)
    WedgeColor.YELLOW -> Color(0xFFFBE61B)
    WedgeColor.GREEN -> Color(0xFF43AD6B)
    WedgeColor.BLUE -> Color(0xFF5FB0E2)
    WedgeColor.PURPLE -> Color(0xFF9A6CC4)
    WedgeColor.PINK -> Color(0xFFF093A6)
    WedgeColor.BLACK -> Color(0xFF131313)
    WedgeColor.WHITE -> Color(0xFFF7F7F5)
    WedgeColor.SILVER -> Color(0xFFD2D1D4)
    WedgeColor.GOLD -> Color(0xFFF3C62C)
}

/** Some [text] on a wedge, whose middle is so far from the wheel's, so [high], and as much wider than it is cut as [wide]. */
private class Painted(val text: String, val at: Float, val high: Float, val wide: Float)

/** What is on a wedge from its edge in, as `lettering` in prizewheel.js has it. */
private fun Wedge.prints(): List<Painted> {
    val lines = words.shown(LONGEST).split(' ', limit = LINES)
    val letters = lines.last()
    val isSum = letters.startsWith('$')
    val shares = letters.mapIndexed { index, letter -> if (letter == '$') 0.66f else if (isSum) 1f else 0.88f.pow(index) }
    val top = TOP - LINE * (lines.size - 1)
    val each = (top - FOOT) / shares.sum()
    val ends = shares.runningFold(top) { at, share -> at - share * each }

    return lines.dropLast(1).mapIndexed { index, text -> Painted(text, TOP - LINE * (index + 0.5f), LINE * 0.75f, wide = 1f) } +
        letters.mapIndexed { index, letter -> Painted("$letter", (ends[index] + ends[index + 1]) / 2, minOf(shares[index] * each * 0.82f, TALLEST), wide = if (isSum) 0.88f else 1.4f) }
}

/** A [wheel] as large as has its middle at the foot of its place, which has so much of its way [left], from 1 to 0. */
@Composable
internal fun PrizeWheelFace(wheel: PrizeWheel, left: () -> Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val apart = 360f / wheel.wedges.size

    BoxWithConstraints(modifier.clipToBounds().clearAndSetSemantics { contentDescription = "Wheel at ${wheel.wedges[wheel.stop].words.shown(LONGEST)}" }, Alignment.TopCenter) {
        val radius = maxHeight * (1 - OVER)
        val middle = maxHeight - radius

        Box(
            // About its middle, which is at the foot of what is seen of it
            Modifier.offset(y = middle + radius - maxHeight / 2).requiredSize(radius * 2).graphicsLayer { rotationZ = -wheel.turned * apart * left() }.drawWithCache {
                val prints = wheel.wedges.map { wedge -> wedge.prints().map { it to measurer.measure(it.text, styled(it.high * size.width / 2)) } }

                onDrawBehind {
                    drawCircle(Rim)
                    drawCircle(RimEdge, style = Stroke(size.width * 0.004f))

                    rotate(-wheel.stop * apart) {
                        wheel.wedges.forEachIndexed { index, wedge -> rotate(index * apart) { wedge(wedge, apart, prints[index]) } }
                        for (pin in 0 until wheel.wedges.size * PINS) rotate((pin.toFloat() / PINS - 0.5f) * apart) { pin(Offset(center.x, size.width / 2 * (1 - EDGE) / 2)) }
                    }
                    drawCircle(Hub, size.width / 2 * HUB)
                    drawCircle(HubEdge, size.width / 2 * HUB, style = Stroke(size.width * 0.005f))
                }
            },
        )
        Box(Modifier.requiredSize(maxHeight * 0.075f, maxHeight * 0.15f).drawWithCache {
            val (wide, high) = size
            val shape = Path().apply {
                moveTo(wide / 2, high)
                cubicTo(wide * 0.42f, high * 0.65f, wide * 0.06f, high * 0.5f, wide * 0.06f, high * 0.25f)
                arcTo(Rect(wide * 0.06f, high * 0.03f, wide * 0.94f, high * 0.47f), 180f, 180f, forceMoveTo = false)
                cubicTo(wide * 0.94f, high * 0.5f, wide * 0.58f, high * 0.65f, wide / 2, high)
                close()
            }

            onDrawBehind {
                translate(top = high * 0.02f) { drawPath(shape, Shadow) }
                drawPath(shape, Pointer)
                drawPath(shape, PointerEdge, style = Stroke(high * 0.02f))
                drawCircle(PointerEdge, high * 0.045f, Offset(wide / 2, high * 0.24f), style = Stroke(high * 0.02f))
            }
        })
    }
}

private fun Density.styled(high: Float) = TextStyle(fontSize = (high / CAPITAL).toSp(), fontFamily = Slab)

private fun DrawScope.pin(at: Offset) {
    drawCircle(Pin, size.width * 0.0045f, at)
    drawCircle(RimEdge, size.width * 0.0045f, at, style = Stroke(size.width * 0.0025f))
}

/** A [wedge] that spans so many degrees, [apart] from the next, with its [prints], as if it were the one at the top. */
private fun DrawScope.wedge(wedge: Wedge, apart: Float, prints: List<Pair<Painted, TextLayoutResult>>) {
    val radius = size.width / 2
    val slice = Path().apply {
        arcTo(Rect(center, radius * EDGE), -90 - apart / 2, apart, forceMoveTo = true)
        arcTo(Rect(center, radius * HUB), -90 + apart / 2, -apart, forceMoveTo = false)
        close()
    }

    drawPath(slice, wedge.color.paint)
    drawPath(slice, Color.Black.copy(alpha = 0.45f), style = Stroke(radius * 0.002f))
    for ((color, off) in listOf(Shadow to 0.007f, (if (wedge.color == WedgeColor.BLACK) Color.White else Color.Black) to 0f)) {
        for ((print, text) in prints) {
            translate(center.x + off * radius, center.y + (off - print.at) * radius) {
                scale(print.wide, 1f, Offset.Zero) {
                    for (style in listOf(Fill, Stroke(print.high * radius * BOLDER))) drawText(text, color, Offset(-text.size.width / 2f, print.high * radius / 2 - text.firstBaseline), drawStyle = style)
                }
            }
        }
    }
}
