package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.EaseInOut
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.RouletteWheel.Companion.LANDING
import com.sqftware.gamenight.table.RouletteWheel.Companion.MILLIS
import kotlin.math.sqrt

// All of this is in `props.js` too. Lengths are for that of the wheel from its middle to its edge, and times in milliseconds

/** How far the wheel turns, in degrees, and how many times around it from its own pocket the ball is let go. */
private const val TURN = 540f
private const val LAPS = 5

/** How far out the ball runs, on the bowl around the wheel, and then lies, and when it leaves the one for the other. */
private const val TRACK = 1.065f
private const val POCKET = 0.67f
private const val LEAVES = 2_000f
private const val BALL = 0.038f

/** How far up the screen the ball looks, in radii, and how much bigger, [TOP] pockets over the wheel, while its shadow stays on it: as the square root of how high it is, for a hop just over a fret to be seen too. */
private const val LIFT = 0.1f
private const val GROWS = 0.35f
private const val TOP = 3f

/** When all of the wheel has come into sight, as much smaller as it takes for the board to have room for it, and when it goes back. */
private const val COMES = 350f
private const val GOES = 4_700f
private const val FIT = 0.86f

private val bowl = PictureSheet(R.drawable.roulettebowl, room = 1.2f)
private val double = PictureSheet(R.drawable.roulettewheel)
private val single = PictureSheet(R.drawable.roulettewheelsingle)

/** Where the ball of a [wheel] is after so many [millis]: how many pockets ahead of its own, how far out, and how many pockets off the wheel. */
private fun bounced(millis: Float, wheel: RouletteWheel): Triple<Float, Float, Float> {
    val strikes = wheel.strikes
    val first = strikes.first()
    if (millis < first.at) {
        // Slowing evenly from where it was let go, to come down onto the pockets at LANDING
        val left = first.at - millis
        val landed = first.before / 100f
        val landing = LANDING / 1_000f
        val slowing = ((LAPS * wheel.pockets - landed - landing * first.at) / (first.at * first.at.toFloat())).coerceAtLeast(0f)
        val fallen = ((millis - LEAVES) / (first.at - LEAVES)).coerceAtLeast(0f)

        return Triple(landed + (landing + slowing * left) * left, lerp(TRACK, POCKET, fallen * fallen), 0f)
    }

    val next = strikes.indexOfFirst { millis < it.at }
    if (next < 0) return Triple(strikes.last().before / 100f, POCKET, 0f)

    val from = strikes[next - 1]
    val to = strikes[next]
    val by = (millis - from.at) / (to.at - from.at)

    return Triple(lerp(from.before.toFloat(), to.before.toFloat(), by) / 100, POCKET, from.high / 100f * 4 * by * (1 - by))
}

/** How far the wheel has come, from its place to the middle of the board. */
private fun come(millis: Float) = EaseInOut.transform(minOf(millis / COMES, (MILLIS - millis) / (MILLIS - GOES), 1f))

/** A [wheel] as high as its place, at rest, where the edge of the board cuts off all of it but its left, with so much of the time [left] that it takes. The board is as wide as that. */
@Composable
internal fun RouletteFace(wheel: RouletteWheel, left: () -> Float, modifier: Modifier) {
    val sheet = if (wheel.hasDoubleZero) double else single
    val (wood, picture) = listOf(bowl, sheet).map { it.read(LocalResources.current) }

    // A layer of its own, or the whole board would be drawn again with each frame
    Canvas(modifier.graphicsLayer {}) {
        val still = left()
        val millis = MILLIS * (1 - still)
        val turned = -TURN * still * still
        val (ahead, out, high) = bounced(millis, wheel)

        val half = size.height / 2
        val come = come(millis)
        val radius = half * lerp(1f, FIT, come)
        val middle = Offset(lerp(half, size.width - half, come), half)
        val ball = around(middle, out * radius, 180 + turned + ahead * 360 / wheel.pockets)
        val wide = BALL * radius

        clipRect(-size.height, -size.height, size.width, size.height * 2) {
            put(bowl, wood, Rect(middle, radius))
            rotate(turned - wheel.stop * 360f / wheel.pockets, middle) {
                put(sheet, picture, Rect(middle, radius))
            }

            val lift = sqrt(high / TOP)
            val near = wide * (1 + GROWS * lift)
            val up = ball - Offset(0f, LIFT * lift * radius)
            drawCircle(Color.Black.copy(alpha = 0.45f), wide, ball + Offset(wide, wide) * 0.3f)
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFE9E6DC), Color(0xFF9C978A)), up - Offset(near, near) * 0.35f, near * 1.5f), near, up)
        }
    }
}
