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
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.PrizeWheel.Companion.PINS
import com.sqftware.gamenight.table.Wedge
import com.sqftware.gamenight.table.WedgeColor
import com.sqftware.gamenight.ui.phone.fontIn
import kotlin.math.pow
import kotlin.math.sqrt

/** As near as a free one comes to what the wheels of game shows are lettered in. */
private val Slab = FontFamily(fontIn(R.font.chonburi))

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

/** Where a token lies, over the first figure of a sum, and how large it is. */
private const val TOKEN_AT = 0.763f
private const val TOKEN = 0.066f

/** How large a speck of glitter is, how many a wedge has, and how many a token. */
private const val SPECK = 0.007f
private const val ON_WEDGE = 1200
private const val ON_TOKEN = 120

/** How much of its place is over it, for what points at a wedge. */
private const val OVER = 0.08f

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
private val Token = Color(0xFF17703A)
private val TokenEdge = Color(0xFF0B2A17)
private val TokenPrint = Color(0xFFF6C62F)

/** Specks as prizewheel.js has them too, light and dark in turn: how far across and out each lies, in shares of the way. */
private val Specks = List(ON_WEDGE) { uneven(2 * it * 12.9898) to uneven((2 * it + 1) * 12.9898) }

private val WedgeColor.paint get() = when (this) {
    WedgeColor.RED -> Color(0xFFD3202F)
    WedgeColor.ORANGE -> Color(0xFFF4571F)
    WedgeColor.YELLOW -> Color(0xFFFBE61B)
    WedgeColor.GREEN -> Color(0xFF43AD6B)
    WedgeColor.BLUE -> Color(0xFF5FB0E2)
    WedgeColor.PURPLE -> Color(0xFF9169A6)
    WedgeColor.PINK -> Color(0xFFF093A6)
    WedgeColor.BLACK -> Color(0xFF131313)
    WedgeColor.WHITE -> Color(0xFFF7F7F5)
    WedgeColor.SILVER -> Color(0xFFD2D1D4)
    WedgeColor.GOLD -> Color(0xFFF3C62C)
    WedgeColor.AMBER -> Color(0xFFF9A23A)
    WedgeColor.ROSE -> Color(0xFFB4596F)
    WedgeColor.ROYAL_BLUE -> Color(0xFF2A62B4)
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

/** Some [text] on a token, whose middle is so far [over] the token's, so [high], and made to be [wide]. */
private class Stamped(val text: String, val over: Float, val high: Float, val wide: Float, val color: Color)

/** What is on the token on a wedge, as `stamps` in prizewheel.js has it. */
private fun Wedge.stamps(): List<Stamped> {
    val words = token.shown(LONGEST)
    val small = words.substringBeforeLast(' ', missingDelimiterValue = "")

    return (listOf(Stamped(words.substringAfterLast(' '), 0f, 0.04f, 0.112f, Color.White)) + listOf(0.036f, -0.036f).map { Stamped(small, it, 0.018f, 0.06f, TokenPrint) }).filter { it.text.isNotBlank() }
}

/** A [wheel] as large as has its middle at the foot of its place, which has so much of its way [left], from 1 to 0. */
@Composable
internal fun PrizeWheelFace(wheel: PrizeWheel, left: () -> Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val apart = 360f / wheel.wedges.size

    BoxWithConstraints(modifier.clipToBounds(), Alignment.TopCenter) {
        val radius = maxHeight * (1 - OVER)
        val middle = maxHeight - radius

        Box(
            // About its middle, which is at the foot of what is seen of it
            Modifier.offset(y = middle + radius - maxHeight / 2).requiredSize(radius * 2).graphicsLayer { rotationZ = -wheel.turned * apart * left() }.drawWithCache {
                val prints = wheel.wedges.map { wedge -> wedge.prints().map { it to measurer.measure(it.text, styled(it.high * size.width / 2)) } }
                val stamps = wheel.wedges.map { wedge -> wedge.stamps().map { it to measurer.measure(it.text, styled(it.high * size.width / 2)) } }

                onDrawBehind {
                    drawCircle(Rim)
                    drawCircle(RimEdge, style = Stroke(size.width * 0.004f))

                    rotate(-wheel.stop * apart) {
                        wheel.wedges.forEachIndexed { index, wedge -> rotate(index * apart) {
                            wedge(wedge, apart, prints[index])
                            if (wedge.token.isNotEmpty()) token(stamps[index])
                        } }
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
    if (wedge.isGlittering) glitter(center, HUB, EDGE, apart, ON_WEDGE)
    drawPath(slice, Color.Black.copy(alpha = 0.45f), style = Stroke(radius * 0.002f))
    for ((color, off) in listOf(Shadow to 0.007f, (if (wedge.color == WedgeColor.BLACK) Color.White else Color.Black) to 0f)) {
        for ((print, text) in prints) lettered(text, center + Offset(off, off - print.at) * radius, print.high * radius, print.wide, color to Fill, color to Stroke(print.high * radius * BOLDER))
    }
}

/** A token on the wedge at the top, with its [stamps]. */
private fun DrawScope.token(stamps: List<Pair<Stamped, TextLayoutResult>>) {
    val radius = size.width / 2
    val middle = Offset(center.x, center.y - TOKEN_AT * radius)

    drawCircle(Shadow, TOKEN * radius, middle + Offset(0.006f, 0.006f) * radius)
    drawCircle(Token, TOKEN * radius, middle)
    glitter(middle, 0f, TOKEN - 0.005f, 360f, ON_TOKEN)
    drawCircle(TokenEdge, TOKEN * radius, middle, style = Stroke(0.005f * radius))
    for ((stamp, text) in stamps) {
        lettered(text, middle - Offset(0f, stamp.over * radius), stamp.high * radius, stamp.wide * radius / maxOf(text.size.width, 1), TokenEdge to Stroke(stamp.high * radius * 0.35f), stamp.color to Fill)
    }
}

/** Some [text] with its middle [at] there, whose capitals are so [high], as much wider than it is cut as [wide], once in each of [styles]. */
private fun DrawScope.lettered(text: TextLayoutResult, at: Offset, high: Float, wide: Float, vararg styles: Pair<Color, DrawStyle>) = translate(at.x, at.y) {
    scale(wide, 1f, Offset.Zero) {
        for ((color, style) in styles) drawText(text, color, Offset(-text.size.width / 2f, high / 2 - text.firstBaseline), drawStyle = style)
    }
}

/** So [many] specks, light and dark, all over what lies [from] so far [to] so far from the [middle], and so many [degrees] about what is over that. */
private fun DrawScope.glitter(middle: Offset, from: Float, to: Float, degrees: Float, many: Int) {
    val radius = size.width / 2

    for ((odd, color) in listOf(Color.White.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.3f)).withIndex()) {
        val points = (odd until many step 2).map { index ->
            val (across, out) = Specks[index]

            around(middle, radius * sqrt(from * from + out * (to * to - from * from)), (across - 0.5f) * degrees - 90)
        }
        drawPoints(points, PointMode.Points, color, SPECK * radius, StrokeCap.Round)
    }
}
