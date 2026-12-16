package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Desk.Football
import com.sqftware.gamenight.table.Move.Flick
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// All as in the page's desk.js, in meters to the right of the middle of the near edge, away from it and up

/** How large the picture is, in its own pixels, and how near to the ball a finger starts to flick it. */
private const val ACROSS = 1000f
private const val HIGH = 1180f
private const val REACH = 260f

/** How long the end of a flick is, in milliseconds, which is as fast as the whole of it. */
private const val LAST = 90

private const val WIDE = Desk.WIDE.toFloat()
private const val LONG = Desk.LONG.toFloat()
private const val LEG = Desk.LEG.toFloat()
private const val THICK = Desk.THICK.toFloat()

/** How high the fingertip is that holds the ball, and how far the middle of that is from under its upper point. */
private const val FINGERTIP = 0.0785f
private val Beside = LEG / sqrt(18f)

/** From where a goal is seen in the picture of the finger. */
private val Middle = Aloft(0f, LONG / 2, FINGERTIP)

private val Lines = Color(0xB086ABD3)
private val Fold = Color(0xFFA39E8F)
private val Rim = Color(0x998F8B80)
private val Layers = Color(0x558F8B80)
private val Shade = Color(0xFF281405)
private val Edges = listOf(0xFFCFCCC2, 0xFFDEDBD2, 0xFFC2BFB4, 0xFFE4E1D8, 0xFFB9B6AB).map(::Color)
private val Paper = listOf(Color(0xFFFFFEF9), Color(0xFFF1EEE4))

private val desks = PictureSheet(R.drawable.desk)
private val goals = PictureSheet(R.drawable.deskgoal)
private val hands = PictureSheet(R.drawable.deskhands)
private val finger = PictureSheet(R.drawable.deskfinger)

private val Picture = Rect(0f, 0f, ACROSS, HIGH)
private val HandsAt = Rect(283f, 328f, 717f, 588f)
private val FingerAt = Rect(-540f, 346f, 526f, 694f)

internal val DeskBoard = Whole(HIGH / ACROSS) { pile, ui, touches, modifier -> Flicked(pile, ui, touches, modifier) }

/** Looks straight ahead and down, as in tools/paperfootball.html: from a place so far away from the near edge and up, to another. */
private class Camera(private val y: Float, private val z: Float, toY: Float, toZ: Float, fov: Double) {
    private val long = hypot(toY - y, toZ - z)
    private val ahead = (toY - y) / long
    private val up = (toZ - z) / long
    private val far = (650 / tan(fov / 2 * PI / 180)).toFloat()

    /** How large a meter is drawn there. */
    fun size(at: Aloft) = far / ((at.y - y) * ahead + (at.z - z) * up)

    fun see(at: Aloft) = size(at).let { size -> Offset(ACROSS / 2 + size * at.x, 530 - size * ((at.z - z) * ahead - (at.y - y) * up)) }

    /** Whether what faces [out] is seen from its front. */
    fun faces(at: Aloft, out: Aloft) = -at.x * out.x + (y - at.y) * out.y + (z - at.z) * out.z > 0
}

private val OverDesk = Camera(y = -0.42f, z = 0.86f, toY = 0.385f, toZ = 0f, fov = 43.0)
private val BehindBall = Camera(y = -0.3f, z = 0.27f, toY = 0.62f, toZ = 0.07f, fov = 38.0)

private val Desk.camera get() = if (isGoal) BehindBall else OverDesk

private fun Desk.at() = Aloft(ball.x / 10_000f, ball.y / 10_000f, ball.z / 10_000f)

internal fun Desk.ballAt(): Offset = camera.see(at())

/** This as it is seen from the far edge. */
internal fun Desk.across() = copy(ball = ball.run { Football(-x, (Desk.LONG * 10_000).roundToInt() - y, z, turned + 180, -tipped, -rolled) })

private fun between(from: Desk, to: Desk, by: Float): Desk {
    fun mix(of: (Football) -> Int) = (of(from.ball) + (of(to.ball) - of(from.ball)) * by).roundToInt()

    // A ball put back is there at once
    return if (from.near != to.near || from.isGoal != to.isGoal || to.ball.z > from.ball.z + 3000) to
    else to.copy(ball = Football(mix { it.x }, mix { it.y }, mix { it.z }, mix { it.turned }, mix { it.tipped }, mix { it.rolled }))
}

/**
 * The desk as the first player here sees it, but a kick as whoever kicks does, upside down for one across this phone. A finger that starts near
 * the ball and leaves the screen on its way flicks it.
 */
@Composable
private fun Flicked(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val desk = pile.pieces.firstOrNull() as? Desk ?: return
    val here = ui.seats.filter { it.here }.map { it.seat }
    val isFar = here.isNotEmpty() && desk.near != here.first()
    val isAcross = isFar && !desk.isGoal
    val isTurned = isFar && desk.isGoal && desk.near in here
    val seen = if (isAcross) desk.across() else desk
    val now = gliding(seen, between = ::between)

    val flick = touches.offers[desk.near]?.run { flick?.takeIf(::isLive) }
    val canFlick by rememberUpdatedState { at: Offset -> flick != null && (at - seen.ballAt()).getDistance() < REACH }
    val onFlick by rememberUpdatedState { speed: Offset ->
        val (aside, ahead) = (if (isAcross) -speed else speed).run { listOf(x, -y) }.map { it.roundToInt().coerceIn(-Flick.FASTEST, Flick.FASTEST) }

        flick?.copy(aside = aside, ahead = ahead)?.takeIf(flick::covers)?.let { touches.onMove(desk.near, it) }
    }

    val resources = LocalResources.current
    val pictures = listOf(desks, goals, hands, finger).associateWith { it.read(resources) }

    Box(
        modifier
            .turned(isTurned)
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun PointerInputChange.at() = position * (ACROSS / size.width)

                    val down = awaitFirstDown()
                    if (!canFlick(down.at())) return@awaitEachGesture

                    val trail = mutableListOf(down.uptimeMillis to down.at())
                    val isLifted = drag(down.id) {
                        it.consume()
                        trail += it.uptimeMillis to it.at()
                    }
                    if (!isLifted) return@awaitEachGesture

                    currentEvent.changes.firstOrNull { it.id == down.id }?.let { trail += it.uptimeMillis to it.at() }
                    val (until, end) = trail.last()
                    val (since, start) = trail.first { (time) -> until - time < LAST }
                    onFlick((end - start) * (1000f / maxOf(until - since, 12)))
                }
            }
            .graphicsLayer { clip = true }
            .drawBehind { scale(size.width / ACROSS, Offset.Zero) { DeskDrawing(this, pictures, now()).draw() } },
    )
}

private class DeskDrawing(private val scope: DrawScope, private val pictures: Map<PictureSheet, ImageBitmap>, private val desk: Desk) {
    private val camera = desk.camera
    private val at = desk.at()

    // Its sharp points are one above the other while it stands
    private fun placed(a: Float, b: Float, up: Float): Aloft {
        val lying = if (desk.isGoal) Aloft(Beside - (a + b) / sqrt(2f), -up, (b - a) / sqrt(2f)) else Aloft(a, b, up)
        val turned = lying.turned(radians(desk.ball.turned))
        val tipped = radians(desk.ball.tipped).let { angle -> turned.copy(y = turned.y * cos(angle) + turned.z * sin(angle), z = turned.z * cos(angle) - turned.y * sin(angle)) }
        val (x, y, z) = radians(desk.ball.rolled).let { angle -> tipped.copy(x = tipped.x * cos(angle) + tipped.z * sin(angle), z = tipped.z * cos(angle) - tipped.x * sin(angle)) }

        return Aloft(x + at.x, y + at.y, z + at.z)
    }

    private fun radians(degrees: Int) = (degrees * PI / 180).toFloat()

    /** From the back to the front. */
    fun draw() {
        val isUnder = at.z < 0 && at.y > 0
        val isPast = !isUnder && at.y > Desk.GOAL

        if (isUnder) ball()
        put(if (desk.isGoal) goals else desks, Picture)
        if (isPast) ball()
        if (desk.isGoal) put(hands, HandsAt)
        if (!isUnder && !isPast) ball()
        if (desk.isGoal && desk.ball.tipped == 0) finger()
    }

    private fun put(sheet: PictureSheet, at: Rect) = scope.put(sheet, pictures.getValue(sheet), at)

    /** On top of the ball, whose picture is of one in the middle of the desk. */
    private fun finger() {
        val tip = at.copy(z = FINGERTIP)
        val by = camera.size(tip) / camera.size(Middle)
        val corner = camera.see(tip) + (FingerAt.topLeft - camera.see(Middle)) * by

        put(finger, Rect(corner, FingerAt.size * by))
    }

    private fun ball() {
        val (under, over) = listOf(-THICK / 2, THICK / 2).map { up -> Desk.outline.map { (a, b) -> placed(a.toFloat(), b.toFloat(), up) } }
        val isOver = camera.faces(over[0], over[0] - under[0])
        val shown = outline((if (isOver) over else under).map(camera::see))
        val fine = camera.size(at) / 900

        if (at.z > 0 && abs(at.x) < WIDE / 2 && at.y in 0f..LONG) shade(under)
        for (side in under.indices) side(side, under, over)

        fun on(a: Float, b: Float) = camera.see(placed((a - 1 / 3f) * LEG, (b - 1 / 3f) * LEG, if (isOver) THICK / 2 else -THICK / 2))
        fun line(from: Offset, to: Offset, ink: Color, wide: Float) = scope.drawLine(ink, from, to, wide * fine)

        scope.drawPath(shown, Brush.linearGradient(Paper, on(0f, 0f), on(0.5f, 0.5f)))
        scope.clipPath(shown) {
            for (far in lines(until = 1f)) line(on(0f, far), on(1 - far, far), Lines, 1.05f)

            // The flap that is tucked in, with the lines of the other side of the sheet
            val flap = outline(listOf(on(0f, 0f), on(0.36f, 0f), on(0.36f, 0.7f), on(0f, 1.1f)))
            for (soft in 1..3) line(on(0.36f, 0f), on(0.36f, 0.64f), Fold.copy(alpha = 0.16f), soft * 3.5f)
            scope.drawPath(flap, Paper[0])
            clipPath(flap) { for (far in lines(until = 0.36f)) line(on(far, 0f), on(far, 1f), Lines, 1.05f) }
            line(on(0.36f, 0f), on(0.36f, 0.66f), Fold, 1.3f)
        }
        scope.drawPath(shown, Rim, style = Stroke(1.2f * fine))
    }

    private fun lines(until: Float) = generateSequence(0.08f) { it + 0.127f }.takeWhile { it < until }

    /** The layers of the sheet show along each side. */
    private fun side(index: Int, under: List<Aloft>, over: List<Aloft>) {
        val next = (index + 1) % under.size
        val (a, b, c, d) = listOf(under[index], under[next], over[next], over[index]).map(camera::see)

        scope.drawPath(outline(listOf(a, b, c, d)), Edges[index])
        for (up in listOf(0.35f, 0.68f)) scope.drawLine(Layers, lerp(a, d, up), lerp(b, c, up), 1f)
    }

    /** What falls on the desk under the ball, softer the higher that is. */
    private fun shade(under: List<Aloft>) {
        val cast = outline(under.map { (x, y, z) -> camera.see(Aloft(x + z * 0.4f + 0.002f, minOf(y - z * 0.25f - 0.002f, LONG), 0f)) })
        val soft = 4 + at.z * 60
        val ink = Shade.copy(alpha = 0.14f / (1 + at.z * 12))

        scope.drawPath(cast, ink)
        for (wide in 1..3) scope.drawPath(cast, ink, style = Stroke(soft * wide))
    }

    private fun outline(points: List<Offset>) = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (point in points.drop(1)) lineTo(point.x, point.y)
        close()
    }
}
