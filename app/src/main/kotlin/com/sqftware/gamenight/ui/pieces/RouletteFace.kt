package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.EaseOutBounce
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalResources
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.RouletteWheel

// All of this is in `props.js` too. Lengths are for that of the wheel from its middle to its edge, and times for all that it takes

/** How far the wheel turns, and the ball more than that the other way until it has [SETTLED], in degrees. */
private const val TURN = 540f
private const val RUN = 1_800f
private const val SETTLED = 0.8f

/** How far out the ball runs and then lies, and when it leaves the one and is still in the other. */
private const val TRACK = 0.95f
private const val POCKET = 0.67f
private const val DROPS = 0.62f
private const val STILL = 0.92f
private const val BALL = 0.046f

private val double = PictureSheet(R.drawable.roulettewheel)
private val single = PictureSheet(R.drawable.roulettewheelsingle)

/** A [wheel] as high as its place, which cuts off all of it but its left, with so much of the time [left] that it takes. */
@Composable
internal fun RouletteFace(wheel: RouletteWheel, left: () -> Float, modifier: Modifier) {
    val sheet = if (wheel.hasDoubleZero) double else single
    val picture = sheet.read(LocalResources.current)

    Canvas(modifier.clipToBounds()) {
        val radius = size.height / 2
        val middle = Offset(radius, radius)
        val still = left()
        val turned = -TURN * still * still
        val ahead = ((SETTLED - 1 + still) / SETTLED).coerceAtLeast(0f)
        val out = TRACK - (TRACK - POCKET) * EaseOutBounce.transform(((1 - still - DROPS) / (STILL - DROPS)).coerceIn(0f, 1f))
        val ball = around(middle, out * radius, 180 + turned + RUN * ahead * ahead)

        rotate(turned - wheel.stop * 360f / wheel.pockets, middle) {
            put(sheet, picture, Rect(middle, radius))
        }

        val wide = BALL * radius
        drawCircle(Color.Black.copy(alpha = 0.45f), wide, ball + Offset(wide, wide) * 0.3f)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFE9E6DC), Color(0xFF9C978A)), ball - Offset(wide, wide) * 0.35f, wide * 1.5f), wide, ball)
    }
}
