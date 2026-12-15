package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.PixelBox
import com.sqftware.gamenight.table.StandingTower
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import kotlin.math.abs

// All of this is in `props.js` too. Lengths are in pixels of the tower's picture, as in its table

/** How wide a picture is before more of the tower comes into sight over it, up to all that its picture has. */
private val Large = 160.dp

/** How much is seen of the film as it passes, unlit. */
private const val UNLIT = 0.08f

/** How far from its middle a picture lights what is around it. */
private const val REACH = 460f
private val Lamp = Color(0xFFFFD9A0)

private val Segment = Color(0xFFFF3B24)

/** How wide the light around a segment is, in so many steps that each add to it. */
private val Halo = 6..48 step 6
private const val HAZE = 0.05f

private const val BLINK_MILLIS = 550

private val Body = PictureSheet(R.drawable.towerout)
private val Film = PictureSheet(R.drawable.towerdrum, columns = 3, rows = 7)

private val Place = StandingTower.measured
private val Numerals = Place.numerals.map { PathParser().parsePathString(it).toPath() }

private val PixelBox.rect get() = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

/** A [tower], which is in the board's own picture unless it is out, and then as large as leaves its window in sight, with so much of the time [left] that its drum turns. */
@Composable
internal fun TowerFace(tower: Tower, left: () -> Float, modifier: Modifier) {
    if (!tower.isOut) return Box(modifier)

    val (body, film) = listOf(Body, Film).map { it.read(LocalResources.current) }
    val isDark by if (tower.isFlashing) blinking() else remember { derivedStateOf { false } }
    val lit = tower.picture?.let { Place.pictures[it.ordinal % 3].rect }

    Box(modifier.clipToBounds()) {
        Canvas(Modifier.fillMaxSize()) {
            inPixels {
                drawRect(Color.Black, Place.window.rect.topLeft, Place.window.rect.size)
                lit?.let { glow(it) }
                tower.film(left()) { picture, at -> put(Film, film, at, picture.ordinal % 3, picture.ordinal / 3, if (picture == tower.picture) 1f else UNLIT) }
                if (!isDark) {
                    tower.digits.forEachIndexed { place, digit -> translate(left = place * Place.apart.toFloat()) { light(Numerals[digit.digitToInt()]) } }
                }
            }
        }
        // What is lit in it lights the frame too, but no more of the glass. It is kept as it is while the film passes
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            inPixels {
                put(Body, body, Rect(0f, 0f, Place.width.toFloat(), Place.height.toFloat()))
                lit?.let { glow(it, BlendMode.SrcAtop) }
            }
        }
    }
}

/** Has all of this drawn in pixels of the tower's picture. */
private fun DrawScope.inPixels(draw: DrawScope.() -> Unit) {
    val scale = (Large.toPx() / Place.pictures[1].rect.width).coerceIn(size.height / Place.bottom, size.height / (Place.bottom - Place.top))

    withTransform({
        translate(center.x - Place.width * scale / 2, size.height - Place.bottom * scale)
        scale(scale, scale, Offset.Zero)
    }, draw)
}

/** Where each picture of the film is that can be seen, with so much of its way [left]. */
private fun Tower.film(left: Float, draw: (TowerPicture, Rect) -> Unit) {
    val at = to - (to - from).mod(Tower.STOPS) * left
    val half = Tower.STOPS / 2f

    for (picture in if (left == 0f) listOfNotNull(picture) else TowerPicture.entries) {
        val ahead = (picture.stop - at + half).mod(Tower.STOPS.toFloat()) - half

        if (abs(ahead) < 1) draw(picture, Place.pictures[picture.ordinal % 3].rect.translate(ahead * Place.beside, 0f))
    }
}

private fun DrawScope.light(numeral: Path) {
    for (width in Halo) drawPath(numeral, Segment, HAZE, Stroke(width.toFloat(), join = StrokeJoin.Round))
    drawPath(numeral, Segment)
}

/** The light of what is at [from]. */
private fun DrawScope.glow(from: Rect, blendMode: BlendMode = BlendMode.SrcOver) =
    drawCircle(Brush.radialGradient(0.4f to Lamp.copy(alpha = 0.22f), 1f to Lamp.copy(alpha = 0f), center = from.center, radius = REACH), REACH, from.center, blendMode = blendMode)

/** Whether it is dark just now, which it never is where nothing moves. */
@Composable
private fun blinking() = rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(BLINK_MILLIS, easing = LinearEasing))).let { phase ->
    remember { derivedStateOf { phase.value > 0.5f && phase.value < 1 } }
}
