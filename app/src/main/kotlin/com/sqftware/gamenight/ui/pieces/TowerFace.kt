package com.sqftware.gamenight.ui.pieces

import android.animation.ValueAnimator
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.PixelBox
import com.sqftware.gamenight.table.PixelPoint
import com.sqftware.gamenight.table.StandingTower
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

// All of this is in `props.js` too. Lengths are in pixels of the tower's picture, as in its table

/** How wide a picture is before more of the tower comes into sight over it, up to all that its picture has. */
private val Large = 137.dp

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

/** How much wider than its window a tower that stands is seen at the least, which keeps the frame of that in sight. */
private const val FRAMED = 1.3f

/** How many times as large as its foot the picture of one that lies on its board is, for its shadow. */
private const val SHADOWED = 2f

/** How far on its way from its first view to the next one that gets up has come over that picture, which is not quite the same. */
private const val COMES = 0.5f

private val Lain = PictureSheet(R.drawable.towertop)
private val Body = PictureSheet(R.drawable.towerout)
private val Film = PictureSheet(R.drawable.towerdrum, columns = 3, rows = 7)

private val Place = StandingTower.measured
private val Views = PictureSheet(R.drawable.towerrise, columns = Place.rise.views)
private val Numerals = Place.numerals.map { PathParser().parsePathString(it).toPath() }

internal val PixelBox.rect get() = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

/** Whether a tower that is out stands on its own base, which is then under its place, rather than over a stone of its own. */
internal val LocalOnItsBase = staticCompositionLocalOf { false }

/** Whether it is drawn in How to play, where nothing goes on moving by itself. The page has the same in `.shows`. */
internal val LocalInLesson = staticCompositionLocalOf { false }

/** Whether nothing is to go on moving by itself. */
internal val isStillWanted: Boolean
    @Composable get() = LocalInLesson.current || !ValueAnimator.areAnimatorsEnabled()

/** How many quarters clockwise the board that a piece lies on is turned, as what is printed on it is. */
internal val LocalBoardTurned = staticCompositionLocalOf { 0 }

/**
 * A [tower], which is seen from above unless it is out, and then down to its base, from as high as leaves its window in sight, and as large as fills this if it
 * stands on that, while the rest of it reaches past this, with so much of the time [left] that its drum turns.
 */
@Composable
internal fun TowerFace(tower: Tower, left: () -> Float, modifier: Modifier) {
    if (!tower.isOut) {
        val top = Lain.read(LocalResources.current)
        val turned = (tower.faces + LocalBoardTurned.current) * 90f

        return Box(modifier.drawBehind { rotate(turned) { put(Lain, top, Rect(Offset.Zero, size * SHADOWED)) } })
    }

    val (body, film) = listOf(Body, Film).map { it.read(LocalResources.current) }
    val isDark by if (tower.isFlashing) blinking() else remember { derivedStateOf { false } }
    val lit = tower.picture?.let { Place.pictures[it.ordinal % 3].rect }
    val onItsBase = LocalOnItsBase.current

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            inPixels(onItsBase) {
                drawRect(Color.Black, Place.window.rect.topLeft, Place.window.rect.size)
                lit?.let { glow(it) }
                tower.film(left()) { picture, at -> put(Film, film, at, picture.ordinal % 3, picture.ordinal / 3, if (picture == tower.picture) 1f else UNLIT) }
                if (!isDark) {
                    tower.digits.forEachIndexed { place, digit -> translate(left = place * Place.apart.toFloat()) { light(Numerals[digit.digitToInt()]) } }
                }
            }
        }
        // What is lit in it lights the frame too, but no more of the glass. It is kept as it is while the film passes
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            inPixels(onItsBase) {
                val whole = Rect(0f, 0f, Place.width.toFloat(), Place.height.toFloat())

                if (lit == null) put(Body, body, whole) else drawContext.canvas.withSaveLayer(whole, Paint()) {
                    put(Body, body, whole)
                    glow(lit, BlendMode.SrcAtop)
                }
            }
        }
    }
}

/** How large a pixel of the tower's picture is in a place of this [size], and where in that the picture begins, if it stands [onItsBase]. */
private fun Density.scaleIn(size: Size, onItsBase: Boolean) = when {
    onItsBase -> size.height / (Place.base.under.top - Place.top)
    else -> pixelOverStone(size.height.toDp()).toPx()
}

/** How large a pixel of its picture is where it stands over a stone of its own in a place so [tall]. */
private fun pixelOverStone(tall: Dp) = (Large / Place.pictures[1].rect.width).coerceIn(tall / Place.bottom, tall / (Place.bottom - Place.top))

/** How narrow a place so [tall] may be where it stands over a stone of its own. */
internal fun narrowestStanding(tall: Dp) = pixelOverStone(tall) * (Place.window.rect.width * FRAMED)

private fun cornerIn(size: Size, scale: Float, onItsBase: Boolean) = Offset((size.width - Place.width * scale) / 2, size.height - (if (onItsBase) Place.base.under.top else Place.bottom) * scale)

/** Has all of this drawn in pixels of the tower's picture. */
private fun DrawScope.inPixels(onItsBase: Boolean, draw: DrawScope.() -> Unit) {
    val scale = scaleIn(size, onItsBase)

    withTransform({
        cornerIn(size, scale, onItsBase).let { translate(it.x, it.y) }
        scale(scale, scale, Offset.Zero)
    }, draw)
}

/** How a tower is seen on its way up from its board: where its anchor is, and how large a pixel of its views is there. */
internal data class Stand(val at: Offset, val scale: Float) {
    /** Part of the way [to] another, growing as many times larger with each step. */
    fun toward(to: Stand, part: Float) = Stand(lerp(at, to.at, part), scale * (to.scale / scale).pow(part))

    /** Where it meets the table, for an eye that has come so far down to that. */
    fun foot(part: Float) = at + Offset(0f, Place.rise.over * scale * sin(part * PI.toFloat() / 2))

    /** Where the picture of its base is, once it is upright. */
    val base: Rect get() = (scale / Place.rise.larger).let { pixel -> Place.base.under.rect.run { Rect(at + (topLeft - Place.anchor.offset) * pixel, size * pixel) } }
}

/** Once it is out, in a place of this [size], if it stands [onItsBase]. */
internal fun Density.standingIn(size: Size, onItsBase: Boolean): Stand = scaleIn(size, onItsBase).let { scale ->
    Stand(cornerIn(size, scale, onItsBase) + Place.anchor.offset * scale, scale * Place.rise.larger)
}

/** How large a pixel of its picture is where it stands on its own base in a place so [tall], from the top of what is seen of it to the bottom of that. */
internal fun pixelOnItsBase(tall: Dp) = tall / (Place.base.under.bottom - Place.top)

/** Where its own base is in a place [wide] under it, where a pixel of its picture is so large. */
internal fun baseUnder(wide: Dp, pixel: Dp) = Place.base.under.rect.let { DpRect(wide / 2 + pixel * (it.left - Place.width / 2f), 0.dp, wide / 2 + pixel * (it.right - Place.width / 2f), pixel * it.height) }

/** On its board, whose middle is [at] and whose cells are so wide. */
internal fun lying(at: Offset, cell: Float) = Stand(at, cell / Place.rise.cell)

/** From here on its way up it stands: its own pictures come over the last of its views, which has the top of it as well, and its base is what looms stands on. */
internal val Upright = 1 - 1f / Place.rise.views

/** It so far on its way up, as one of its views that turns into the next, until it is upright. Lying, it is as its board draws it. */
@Composable
internal fun RisingTower(part: () -> Float, stand: () -> Stand?, modifier: Modifier) {
    val views = Views.read(LocalResources.current)

    Canvas(modifier) {
        val now = stand() ?: return@Canvas
        val way = part() / Upright * (Place.rise.views - 1)
        if (way <= 0) return@Canvas
        val view = with(Place.rise) { Rect(now.at - anchor.offset * now.scale, Size(width.toFloat(), height.toFloat()) * now.scale) }
        val (first, on) = way.toInt() to way % 1

        if (way >= Place.rise.views - 1) return@Canvas clipRect(bottom = now.base.top) { put(Views, views, view, column = Place.rise.views - 1) }

        // Added rather than one over the other, for it to be as solid as either where both have it
        drawContext.canvas.withSaveLayer(size.toRect(), Paint().apply { alpha = (way / COMES).coerceAtMost(1f) }) {
            put(Views, views, view, column = first, alpha = 1 - on)
            put(Views, views, view, column = first + 1, alpha = on, blendMode = BlendMode.Plus)
        }
    }
}

private val PixelPoint.offset get() = Offset(x.toFloat(), y.toFloat())

/** Where each picture of the film is that can be seen, with so much of its way [left]. The drum turns counterclockwise as seen from above, so the next comes from the left. */
private fun Tower.film(left: Float, draw: (TowerPicture, Rect) -> Unit) {
    val at = to - (to - from).mod(Tower.STOPS) * left
    val half = Tower.STOPS / 2f

    for (picture in if (left == 0f) listOfNotNull(picture) else TowerPicture.entries) {
        val ahead = (picture.stop - at + half).mod(Tower.STOPS.toFloat()) - half

        if (abs(ahead) < 1) draw(picture, Place.pictures[picture.ordinal % 3].rect.translate(-ahead * Place.beside, 0f))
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
