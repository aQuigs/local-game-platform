package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.SpringTray
import com.sqftware.gamenight.ui.pieces.DISC_LOOKS
import com.sqftware.gamenight.ui.pieces.DiscSheet
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.around
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

// All as in the page's springtray.js, in inches of the real tray from its outer far-left corner

/** How much farther up a thing one inch high is seen, as the view leans a little from the knob's end, as in tools/boobytrap.html. */
private const val K = 0.35f

/** How long a unit of a [SpringTray.Spot] is. */
private const val INCH = 0.00031f

/** How wide the tray is, how long, how thick its walls and its bar are, how high up the spring is, and how thick a piece is. */
private const val W = 8.75f
private const val L = 12f
private const val WALL = 0.7f
private const val BAR = 0.75f
private const val ROD_Z = 0.45f
private const val DISC_T = 0.36f

/** What is in the picture, and where each part of it goes: the bar's from its face, and the spring's across, from the bar's back to the head wall. */
private val Picture = Rect(-1.1f, -1.5f, 9.85f, 13.45f)
private val LogoAt = Rect(2.525f, -1.5f, 6.225f, -0.55f)
private val TrayAt = Rect(-0.4f, -0.45f, 9.3f, 13.45f)
private val BarAt = Rect(WALL - 0.15f, -0.36f, W - WALL + 0.15f, 1.2f)
private val CoilAcross = W / 2 - 0.2f..W / 2 + 0.42f

/** How long the bar and the pieces take to get where they are, fast as a spring. */
private const val SLAM = 250

/**
 * How a spring throws pieces, under gravity in inches a second squared: how high for each piece it throws, as a harder one throws more, within
 * limits; how far the eye is above the tray, which a piece grows nearer to as it rises; how far it goes sideways for each inch it rises; how
 * far it turns on the way; and how long it takes to fade once down.
 */
private const val GRAVITY = 386f
private const val RISE = 2f
private val Rises = 4f..16f
private const val EYE = 30f
private val Sideways = 0.8f..1.8f
private const val SPIN = 5.2f
private const val FADE = 300

/** How far off a piece a tap still touches it, and how faint one is that cannot be taken while others can. */
private const val REACH = 0.12f
private const val DIM = 0.7f

/** The glow around a piece found held, and the ring around one picked: how wide each stroke is, and its ink. */
private val Held = listOf(0.3f to Color(0x1FFFE678), 0.2f to Color(0x33FFE678), 0.13f to Color(0x59FFE678), 0.088f to Color(0xFFFFF4C2))
private val Picked = listOf(0.07f to Color.White)

private val EaseOut = Easing { 1 - (1 - it).pow(3) }

private val logo = PictureSheet(R.drawable.boobytrap)
private val tray = PictureSheet(R.drawable.springtray, columns = 2)
private val bar = PictureSheet(R.drawable.springbar)
private val coil = PictureSheet(R.drawable.springcoil)

private val DiscSize.across get() = radius * INCH

/** Where the piece at this spot stands on the floor, and where its top is seen. */
private val SpringTray.Spot.at get() = Offset(WALL + x * INCH, WALL + y * INCH)
private val SpringTray.Spot.top get() = at - Offset(0f, DISC_T * K)

/** Where the top of the piece at this spot is seen, on a board so many pixels [wide]. */
internal fun SpringTray.Spot.seen(wide: Int) = (top - Picture.topLeft) * (wide / Picture.width)

internal val SpringTrayBoard = Whole(Picture.height / Picture.width) { pile, _, touches, modifier -> Sprung(pile, touches.piles[pile.id] as? Touch.Pieces, modifier) }

/** Where the pieces stand and the bar's face is. */
private data class Packed(val discs: List<SpringTray.Spot?>, val bar: Float)

/** A share of what a piece does that is its own, from where it lay, the same on every screen. */
private fun SpringTray.Spot.luck(a: Int, b: Int) = (x * a + y * b) % 1000 / 1000f

/** How the piece at [spot] flies when a spring throws it: up, nearer the eye, and away in a direction of its own, to land beyond the tray. */
private class Fling(val spot: SpringTray.Spot, rise: Float) {
    val high = rise * (0.7f + 0.6f * spot.luck(37, 101))
    val heading = around(Offset.Zero, 1f, 360 * spot.luck(59, 23))

    /** In milliseconds: up and down again, as fast as gravity has it. */
    val time = 2000 * sqrt(2 * high / GRAVITY)

    val far = maxOf(lerp(Sideways.start, Sideways.endInclusive, spot.luck(11, 7)) * high, out(spot.at, heading, TrayAt.inflate(spot.size.across)))
}

/** How far from [from] the way [heading] leaves [bounds]. */
private fun out(from: Offset, heading: Offset, bounds: Rect): Float {
    fun to(at: Float, way: Float, low: Float, high: Float) = if (way > 0) (high - at) / way else if (way < 0) (low - at) / way else Float.MAX_VALUE

    return minOf(to(from.x, heading.x, bounds.left, bounds.right), to(from.y, heading.y, bounds.top, bounds.bottom))
}

/** How each of the pieces a spring threw flies. */
private fun flung(spots: List<SpringTray.Spot>) = spots.map { Fling(it, (RISE * spots.size).coerceIn(Rises)) }

/**
 * A tray of pieces held tight by a spring-loaded bar, with its logo above it. What moves between one view and the next gets there quickly,
 * and those that pop are thrown up and out every way, higher the more there are. A tap on a piece touches it.
 */
@Composable
private fun Sprung(pile: PileView, touch: Touch.Pieces?, modifier: Modifier) {
    val spring = pile.pieces.firstOrNull() as? SpringTray ?: return
    val packed = gliding(Packed(spring.discs, WALL + spring.bar * INCH), SLAM, EaseOut) { from, to, by ->
        Packed(to.discs.mapIndexed { index, now -> from.discs.getOrNull(index)?.let { was -> now?.copy(x = lerp(was.x, now.x, by), y = lerp(was.y, now.y, by)) } ?: now }, lerp(from.bar, to.bar, by))
    }
    val flight = remember { Animatable(Float.MAX_VALUE) }
    var flying by remember { mutableStateOf(flung(spring.popped)) }
    // The next move clears what popped, which must not cut a throw short
    val thrown = spring.popped.ifEmpty { flying.map { it.spot } }
    LaunchedEffect(thrown) {
        if (thrown == flying.map { it.spot }) return@LaunchedEffect

        flying = flung(thrown)
        val millis = flying.maxOf { it.time } + FADE
        flight.snapTo(0f)
        flight.animateTo(millis, tween(millis.toInt(), easing = LinearEasing))
    }

    val offer = touch?.offer
    fun canTake(index: Int) = offer?.canPlay(pile.id, spring.position(index)) == true
    val isAnyTaken = spring.discs.withIndex().any { (index, spot) -> spot != null && canTake(index) }
    fun isPicked(index: Int) = offer?.isPicked(pile.id, spring.position(index)) == true
    fun isDim(index: Int) = isAnyTaken && !canTake(index)

    val onTap by rememberUpdatedState { at: Offset ->
        val (far, index) = spring.discs.mapIndexedNotNull { index, spot -> spot?.let { (at - it.top).getDistance() - it.size.across to index } }.minByOrNull { it.first } ?: return@rememberUpdatedState

        if (far < REACH && offer?.canTouch(pile.id, spring.position(index)) == true) touch?.onTouch(spring.position(index))
    }

    val resources = LocalResources.current
    val pictures = listOf(logo, tray, bar, coil, DiscSheet).associateWith { it.read(resources) }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .pointerInput(Unit) { detectTapGestures { onTap(it / (size.width / Picture.width) + Picture.topLeft) } }
            .graphicsLayer {}
            .drawBehind {
                val inch = size.width / Picture.width
                withTransform({
                    scale(inch, inch, Offset.Zero)
                    translate(-Picture.left, -Picture.top)
                }) {
                    TrayDrawing(this, pictures, inch).draw(packed(), spring.held, ::isPicked, ::isDim, flying, flight.value)
                }
            },
    )
}

/** Draws in inches, on a board with so many pixels to the [inch]. */
private class TrayDrawing(private val scope: DrawScope, private val pictures: Map<PictureSheet, ImageBitmap>, private val inch: Float) {
    /** From the floor up: the tray under the pieces, the pieces from the far wall on, the bar and the spring, and the tray over them, with those that pop over it all, so long [since]. */
    fun draw(packed: Packed, held: Int?, isPicked: (Int) -> Boolean, isDim: (Int) -> Boolean, flying: List<Fling>, since: Float) {
        val coilTop = packed.bar + BAR - ROD_Z * K
        val coilEnd = L - WALL - ROD_Z * K
        val discs = packed.discs.withIndex().mapNotNull { (index, spot) -> spot?.let { index to it } }

        put(logo, LogoAt)
        put(tray, TrayAt)
        discs.sortedBy { it.second.y }.forEach { (index, spot) -> disc(spot, index % DISC_LOOKS, alpha = if (isDim(index)) DIM else 1f) }
        put(bar, BarAt.translate(0f, packed.bar))
        if (coilEnd > coilTop) put(coil, Rect(CoilAcross.start, coilTop, CoilAcross.endInclusive, coilEnd))
        held?.let(packed.discs::getOrNull)?.let { ring(it, 0.12f, Held) }
        discs.filter { isPicked(it.first) }.forEach { ring(it.second, 0.06f, Picked) }
        put(tray, TrayAt, column = 1)
        flying.forEach { fly(it, since) }
    }

    /** In pixels, since a picture is placed and sized in whole units, which in inches drew a piece 1 inch wide instead of 1.4. */
    private fun put(sheet: PictureSheet, at: Rect, column: Int = 0, row: Int = 0, alpha: Float = 1f) = scope.withTransform({
        translate(at.left, at.top)
        scale(1 / inch, 1 / inch, Offset.Zero)
    }) {
        scope.put(sheet, pictures.getValue(sheet), Rect(Offset.Zero, at.size * inch), column, row, alpha)
    }

    private fun disc(spot: SpringTray.Spot, look: Int, at: Offset = spot.at, alpha: Float = 1f) = put(DiscSheet, Rect(at, 0.5f), look, spot.size.ordinal, alpha)

    private fun ring(spot: SpringTray.Spot, away: Float, strokes: List<Pair<Float, Color>>) = strokes.forEach { (wide, ink) ->
        scope.drawCircle(ink, spot.size.across + away, spot.top, style = Stroke(wide))
    }

    /** One that pops, so long [since] it was thrown, tumbling as it flies, and fading once down. */
    private fun fly(fling: Fling, since: Float) {
        val t = minOf(since / fling.time, 1f)
        val z = 4 * fling.high * t * (1 - t)
        val near = EYE / (EYE - z)
        val at = fling.spot.at + fling.heading * (fling.far * t) - Offset(0f, z * K)

        scope.withTransform({
            translate(at.x, at.y)
            rotate(t * SPIN * 180 / PI.toFloat() * if (fling.heading.x < 0) -1 else 1, Offset.Zero)
            scale(near, near * (0.55f + 0.45f * abs(cos(t * 2 * PI.toFloat()))), Offset.Zero)
        }) {
            disc(fling.spot, (fling.spot.x + fling.spot.y) % DISC_LOOKS, Offset.Zero, alpha = (1 - (since - fling.time) / FADE).coerceIn(0f, 1f))
        }
    }
}
