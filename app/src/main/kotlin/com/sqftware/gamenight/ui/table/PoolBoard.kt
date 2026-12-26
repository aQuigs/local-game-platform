package com.sqftware.gamenight.ui.table

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitDragOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.spinBetween
import com.sqftware.gamenight.table.spunBetween
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// All as in the page's pool.js, in meters from the middle of the table: to the right, up it as it is seen from above, and up from the cloth

/** How long the camera takes to swing to another view, in milliseconds. */
private const val SWING = 700

/** How far the cue is drawn away until it is out of sight, in meters. */
private const val GONE = 2f

/** How far from its edge a ball or a pocket can still be touched, and how far a finger goes before it is no tap. */
private val Near = 26.dp
private val Slop = 6.dp

/** How wide what the cue is handled with is, beside the table. */
private val Beside = 72.dp

private val Shade = Color(0xB3101214)
private val Chalk = Color(0xFF3F7FB5)
private val Ferrule = Color(0xFFF2EEDF)
private val Shaft = listOf(Color(0xFFB98D55), Color(0xFFEBC893), Color(0xFFB98D55))
private val Groove = Color(0x99100C0A)
private val Ivory = listOf(Color(0xFFFFFDF4), Color(0xFFE4DDC8), Color(0xFFA9A28E))

internal val PoolBoard = Whole(aspect = 1.9f, isAsWide = true) { pile, ui, touches, modifier -> Shooting(pile, ui, touches, modifier) }

/**
 * A camera so [far] from the point [at] on the cloth, which it shows so far [down] the picture. Its [heading] is how far it is turned clockwise from looking up the table, and
 * its [pitch] how far down it looks, in radians, and so many [degrees] are seen from top to bottom.
 */
private data class PoolPose(val at: Offset, val heading: Float, val pitch: Float, val far: Float, val degrees: Float, val down: Float) {
    /** For a picture so large, in the middle of what is left of it with so much taken off its right side. */
    fun camera(size: Size, beside: Float): CourtCamera {
        val forward = Aloft(cos(pitch) * sin(heading), cos(pitch) * cos(heading), -sin(pitch))
        val target = Aloft(at.x, at.y, 0f)

        return CourtCamera(target - forward * far, target, degrees, size, Offset((size.width - beside) / 2, size.height * down), up = Aloft(sin(pitch) * sin(heading), sin(pitch) * cos(heading), cos(pitch)))
    }
}

private fun between(from: PoolPose, to: PoolPose, by: Float) = PoolPose(
    androidx.compose.ui.geometry.lerp(from.at, to.at, by), from.heading + nearest(to.heading - from.heading) * by, lerp(from.pitch, to.pitch, by), lerp(from.far, to.far, by),
    lerp(from.degrees, to.degrees, by), lerp(from.down, to.down, by),
)

/** From behind the cue ball, along the way of the [cue]. */
private fun PoolView.Sight.along(cue: PoolCue): PoolPose {
    val (looked, level) = (cue.at + cue.way * ahead) * (1 - inward) to back + ahead

    return PoolPose(looked.seen, atan2(cue.way.x, cue.way.y).toFloat(), atan2(up, level).toFloat(), hypot(level, up).toFloat(), degrees.toFloat(), down.toFloat())
}

/** All of the table from over it, as large as there is room for it in a picture so large with so much taken off its right side. */
private fun above(size: Size, beside: Float): PoolPose {
    val scale = min(size.height / 2 / PoolView.HALF_LONG, (size.width - beside) / 2 / PoolView.HALF_WIDE)
    val degrees = 2 * atan(size.height / 2 / (scale * PoolView.ABOVE)) * 180 / PI

    return PoolPose(Offset.Zero, 0f, PI.toFloat() / 2, PoolView.ABOVE.toFloat(), degrees.toFloat(), 0.5f)
}

private val Vector.seen get() = Offset(x.toFloat(), y.toFloat())
private val Offset.lying get() = Vector(x.toDouble(), y.toDouble())
private val PoolTable.Ball.middle get() = Aloft(x / FINE, y / FINE, z / FINE + RADIUS)

private const val FINE = PoolTable.FINE.toFloat()
private const val RADIUS = PoolTable.BALL.toFloat()

/** Each ball on its way from where it was, around every bend it took, and one that is gone at once, as it is out of sight by then. */
private fun between(from: PoolTable, to: PoolTable, by: Float): PoolTable {
    if (from.tick > to.tick || by >= 1f) return to

    return to.copy(
        balls = to.balls.map { now ->
            val was = from.balls.firstOrNull { it.number == now.number } ?: return@map now
            val stops = listOf(PoolTable.Bend(0, was.x, was.y)) + now.bends + PoolTable.Bend(GLIDE_MILLIS, now.x, now.y)
            val next = stops.indexOfFirst { it.after > by * GLIDE_MILLIS }.coerceAtLeast(1)
            val (one, other) = stops[next - 1] to stops[next]
            val part = ((by * GLIDE_MILLIS - one.after) / (other.after - one.after).coerceAtLeast(1)).coerceIn(0f, 1f)

            now.copy(x = lerp(one.x, other.x, part), y = lerp(one.y, other.y, part), z = lerp(was.z, now.z, by), turned = spunBetween(was, now, by), spin = spinBetween(was, now, by), bends = emptyList())
        },
    )
}

/** As it is moved from one report to the next. */
private fun between(from: PoolCue, to: PoolCue, by: Float): PoolCue {
    if (from.seat != to.seat || from.isStruck != to.isStruck) return to
    fun radians(cue: PoolCue) = cue.toward * PI.toFloat() / PoolCue.HALF_TURN

    return to.copy(
        toward = PoolCue.toward((radians(from) + nearest(radians(to) - radians(from)) * by).toDouble()), drawn = lerp(from.drawn, to.drawn, by), aside = lerp(from.aside, to.aside, by),
        above = lerp(from.above, to.above, by), x = lerp(from.x, to.x, by), y = lerp(from.y, to.y, by),
    )
}

/** All the picture shows at a moment. */
private data class PoolScene(
    val pose: PoolPose,
    val balls: List<PoolTable.Ball>,

    /** The cue, by its tip and which way its butt is, until it is out of sight. */
    val stick: Pair<Vector3, Vector3>?,

    /** The aiming line, from the cue ball to where that will be as it hits something, where it is shown. */
    val aim: Pair<Vector, Vector>?,
    val isBehindLine: Boolean,

    /** What is called, or has to be hit first, the ball only until the cue strikes. */
    val ball: Vector?,
    val pocket: Pocket?,
)

/** All the uniforms of pooltable.glsl. */
private fun RuntimeShader.show(scene: PoolScene, camera: CourtCamera) {
    val (tip, butt) = scene.stick ?: (Vector3.NONE to Vector3.NONE)
    val (from, to) = (scene.aim ?: (Vector.NONE to Vector.NONE)).let { (from, to) -> from.seen to to.seen }

    show(camera)
    setFloatUniform("at", List(PoolTable.BALLS) { scene.balls.getOrNull(it)?.run { middle.let { (x, y, z) -> listOf(x, y, z, number.toFloat()) } } ?: listOf(0f, 0f, -9f, -1f) }.flatten().toFloatArray())
    setFloatUniform("turn", List(PoolTable.BALLS) { scene.balls.getOrNull(it)?.turn?.run { listOf(i, j, k, w) } ?: listOf(0f, 0f, 0f, 1f) }.flatten().toFloatArray())
    setFloatUniform("tip", tip.x.toFloat(), tip.y.toFloat(), tip.z.toFloat(), if (scene.stick == null) -1f else 1f)
    setFloatUniform("butt", butt.x.toFloat(), butt.y.toFloat(), butt.z.toFloat())
    setFloatUniform("aim", from.x, from.y, to.x, to.y)
    setFloatUniform("lines", if (scene.aim != null) 1f else 0f, if (scene.isBehindLine) 1f else 0f)
    setFloatUniform("ringed", (ringed(scene.ball, RADIUS * 1.4f) + ringed(scene.pocket?.at, (scene.pocket?.radius?.toFloat() ?: 0f) + 0.007f)).toFloatArray())
}

private fun ringed(at: Vector?, radius: Float) = at?.seen?.let { listOf(it.x, it.y, radius) } ?: listOf(0f, 0f, 0f)

/**
 * The table as the newest snapshot has it, from behind the cue ball or from over it, as whoever looks likes it. While a seat here has the cue, a finger that is dragged turns
 * it, finely where it goes slowly, or carries a cue ball in hand, and a tap on a ball or a pocket calls it. Beside that are the face of the cue ball, for where to strike it,
 * and the cue to draw back and strike with.
 */
@Composable
private fun Shooting(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val told = pile.pieces.firstOrNull() as? PoolCue ?: return
    val lies = pile.pieces.getOrNull(1) as? PoolTable ?: return
    val (seat, hold) = touches.live { it.hold } ?: (null to null)
    val held = rememberHeld<PoolCue> { it.isStruck }
    LaunchedEffect(hold == null) { if (hold == null) held.value = null }

    val said by rememberUpdatedState(told)
    val lying by rememberUpdatedState(lies)
    var isTouched by remember { mutableStateOf(false) }
    val onHold by rememberUpdatedState(if (seat == null || hold == null) null else { cue: PoolCue -> touches.onMove(seat, hold.copy(held = cue)) })
    val hands = remember {
        object : Hands {
            private var reported = 0L

            override val cue get() = held.value ?: said
            override val canHold get() = onHold != null && !cue.isStruck

            override fun hold(cue: PoolCue, isDone: Boolean) {
                isTouched = !isDone
                val report = onHold?.takeIf { canHold } ?: return
                val now = System.nanoTime() / 1_000_000

                held.value = cue
                if (isDone || now - reported >= REPORTS) report(cue).also { reported = now }
            }
        }
    }

    val isStruck by remember { derivedStateOf { hands.cue.isStruck } }
    val isCentered by remember { derivedStateOf { hands.cue.tip == Vector.NONE } }
    var isAbove by rememberSaveable { mutableStateOf(false) }
    // The camera stays where it is while a finger carries the cue ball, and then goes after it
    var carriedFrom by remember { mutableStateOf<PoolPose?>(null) }
    val isCarried = carriedFrom != null
    val last = remember { arrayOf<PoolPose?>(null) }
    val left = remember(isAbove, isStruck, isCarried) { last[0] }
    val swing = remember(isAbove, isStruck, isCarried) { Animatable(if (left == null) 1f else 0f) }
    LaunchedEffect(swing) { swing.animateTo(1f, tween(SWING)) }

    val balls = gliding(lies, between = ::between)
    val shownCue = gliding(told, REPORTS, between = ::between)
    val pulled by animateFloatAsState(if (isStruck) 0f else 1f, tween(GLIDE_MILLIS, easing = { it * it }))
    // Drawn away once it has struck
    val away by animateFloatAsState(if (isStruck) (lies.tick - PoolView.LEAVES).coerceAtLeast(0) * PoolView.LEAVING.toFloat() else 0f, tween(GLIDE_MILLIS, easing = LinearEasing))
    val pose = { size: Size, beside: Float ->
        val cue = held.value ?: shownCue()
        val goes = if (isAbove) above(size, beside) else (if (isStruck) PoolView.WATCHING else PoolView.AIMING).along(cue)

        (carriedFrom ?: left?.let { between(it, goes, swing.value) } ?: goes).also { last[0] = it }
    }
    val scene = { size: Size, beside: Float ->
        val now = balls()
        val cue = held.value ?: shownCue()
        val call = if (cue.isStruck) null else now.called(cue)

        PoolScene(
            pose(size, beside),
            if (now.inHand == null) now.balls else now.balls + PoolTable.Ball(0, cue.x, cue.y),
            if (away < GONE) PoolView.stick(now.balls, cue, cue.drawn * pulled * PoolView.DRAWS / PoolCue.ALL + away) else null,
            if (now.hasLine && !cue.isStruck) cue.at to now.sighted(cue).first else null,
            isBehindLine = now.inHand == PoolTable.Reach.BEHIND_LINE,
            if (cue.isStruck) null else now.marked(call)?.at,
            if (cue.isStruck) cue.pocket?.let(Pocket.entries::get) else call?.pocket,
        )
    }
    val isSettled by settled { listOf(balls(), held.value ?: shownCue(), carriedFrom, swing.value, pulled, away) }
    val picture = rememberTracedPicture(LocalTableColors.current.pool.shader)
    val isPictured = isPictured
    val beside = if (isPictured) 0.dp else Beside

    Box(modifier) {
        Box(
            Modifier
                .matchParentSize()
                .testTag(pileTag(pile.id))
                .semantics { contentDescription = pile.label.shown() }
                .systemGestureExclusion()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!hands.canHold) return@awaitEachGesture

                        down.consume()
                        val stood = pose(size.toSize(), beside.toPx())
                        val camera = stood.camera(size.toSize(), beside.toPx())
                        val from = hands.cue.at
                        val isOnBall = lying.inHand != null && camera.isNear(from, down.position, Near.toPx())
                        val grip = camera.see(Aloft(from.x.toFloat(), from.y.toFloat(), 0f)) - down.position
                        var toward = hands.cue.toward * PI / PoolCue.HALF_TURN
                        var hasMoved = false
                        var before = down.uptimeMillis to down.position
                        val isLifted = drag(down.id) { change ->
                            change.consume()
                            if (!hasMoved && (change.position - down.position).getDistance() < Slop.toPx()) return@drag

                            val cue = hands.cue
                            if (isOnBall) {
                                carriedFrom = stood
                                hands.hold(lying.turned(cue, cue.with(lying.holding(camera.onFloor(change.position + grip).lying))))
                            } else if (hasMoved) {
                                val (time, at) = before
                                val gone = change.position - at
                                val fine = PoolView.finely(gone.getDistance() / size.width * 1000.0 / (change.uptimeMillis - time).coerceAtLeast(1))
                                toward += fine * if (isAbove) PoolView.swept(from, camera.onFloor(at).lying, camera.onFloor(change.position).lying) else PoolView.TURNS * gone.x / size.width
                                hands.hold(lying.turned(cue, cue.copy(toward = PoolCue.toward(toward))))
                            }
                            hasMoved = true
                            before = change.uptimeMillis to change.position
                        }
                        carriedFrom = null
                        hands.hold(if (hasMoved || !isLifted) hands.cue else lying.named(hands.cue, camera, down.position, Near.toPx()), isDone = true)
                    }
                }
                .drawBehind {
                    val seen = scene(size, beside.toPx())
                    val camera = seen.pose.camera(size, beside.toPx())
                    picture.draw(this, seen, isSettled && !isTouched) { show(seen, camera) }
                },
        )
        if (isPictured) return@Box
        // No wider than the rest, or it would lie over a pocket
        SmallButton(if (isAbove) R.string.pool_from_cue else R.string.pool_from_above, Modifier.align(Alignment.TopEnd).width(Beside).padding(4.dp)) { isAbove = !isAbove }
        Column(Modifier.align(Alignment.BottomEnd).fillMaxHeight().width(Beside).padding(4.dp).padding(top = 56.dp), Arrangement.spacedBy(8.dp, Alignment.Bottom), Alignment.CenterHorizontally) {
            if (hold != null && !isStruck) {
                BallFace(hands)
                SmallButton(R.string.pool_center, Modifier.fillMaxWidth(), isEnabled = !isCentered) { hands.hold(hands.cue.tipped(Vector.NONE), isDone = true) }
                Stroke(hands, lies.strays, { fast, astray -> hands.hold(lying.struck(hands.cue, fast, astray), isDone = true) }, Modifier.weight(1f, fill = false))
            }
        }
    }
}

/** The whole table, without its balls, in the look of the table. */
@Composable
internal fun PoolSwatch(modifier: Modifier) {
    val picture = rememberTracedPicture(LocalTableColors.current.pool.shader)

    Box(
        modifier.drawBehind {
            val scene = PoolScene(above(size, beside = 0f), emptyList(), stick = null, aim = null, isBehindLine = false, ball = null, pocket = null)
            val camera = scene.pose.camera(size, beside = 0f)

            picture.draw(this, scene, isStill = true) { show(scene, camera) }
        },
    )
}

/** What handles the cue of a seat here: how it is held as this screen has it, and to hold it another way, which others are told now and then, and once that is done. */
private interface Hands {
    val cue: PoolCue
    val canHold: Boolean

    fun hold(cue: PoolCue, isDone: Boolean = false)
}

/** Whether a finger there is at a ball that lies [at] a place, or so near it. */
private fun CourtCamera.isNear(at: Vector, finger: Offset, near: Float): Boolean = off(Aloft(at.x.toFloat(), at.y.toFloat(), RADIUS), RADIUS, finger) < near

/** How far a finger is from the edge of something round there. */
private fun CourtCamera.off(at: Aloft, radius: Float, finger: Offset) = (see(at) - finger).getDistance() - radius * scale(at)

/** The cue with what a finger taps there called, a ball that may be or a pocket, or as it was. */
private fun PoolTable.named(cue: PoolCue, camera: CourtCamera, finger: Offset, near: Float): PoolCue {
    val ball = balls.filter { it.number in calls }.minByOrNull { camera.off(it.middle, RADIUS, finger) }?.takeIf { camera.off(it.middle, RADIUS, finger) < near }
    fun off(pocket: Pocket) = camera.off(Aloft(pocket.at.x.toFloat(), pocket.at.y.toFloat(), 0f), pocket.radius.toFloat(), finger)
    val pocket = Pocket.entries.minBy(::off).takeIf { off(it) < near }

    return when {
        ball != null -> cue.copy(ball = ball.number, pocket = null)
        pocket != null -> called(cue)?.let { cue.copy(ball = it.ball, pocket = pocket.ordinal) } ?: cue
        else -> cue
    }
}

@Composable
private fun SmallButton(text: Int, modifier: Modifier, isEnabled: Boolean = true, onClick: () -> Unit) {
    val colors = ButtonDefaults.buttonColors(Shade, Color.White, Shade, Color.White.copy(alpha = 0.38f))

    Button(onClick, modifier, isEnabled, colors = colors, contentPadding = PaddingValues(4.dp)) { Text(stringResource(text), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) }
}

/** The cue ball as it is seen along the cue, on which a finger that is dragged moves the tip from where it was, within the circle where it does not slip off. */
@Composable
private fun BallFace(hands: Hands) {
    val told = stringResource(R.string.pool_spin)

    Canvas(
        Modifier.size(Beside - 8.dp).testTag("pool spin").semantics { contentDescription = told }.systemGestureExclusion().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val reach = size.width / 2 * PoolView.FACE
                var tip = hands.cue.tip

                down.consume()
                drag(down.id) { change ->
                    val gone = change.positionChange()

                    change.consume()
                    tip = PoolView.slid(tip, Vector(gone.x / reach, -gone.y / reach))
                    hands.hold(hands.cue.tipped(tip))
                }
                hands.hold(hands.cue, isDone = true)
            }
        },
    ) {
        val radius = size.minDimension / 2
        val reach = radius * PoolView.FACE.toFloat()
        val cue = hands.cue

        drawCircle(Brush.radialGradient(0f to Ivory[0], 0.7f to Ivory[1], 1f to Ivory[2], center = center - Offset(radius, radius) * 0.3f, radius = radius * 1.5f), radius)
        drawCircle(Color(0x40000000), reach, style = Stroke(1.dp.toPx()))
        drawLine(Color(0x30000000), center - Offset(reach, 0f), center + Offset(reach, 0f), 1.dp.toPx())
        drawLine(Color(0x30000000), center - Offset(0f, reach), center + Offset(0f, reach), 1.dp.toPx())
        drawCircle(Chalk, 6.dp.toPx(), center + Offset(cue.tip.x.toFloat(), -cue.tip.y.toFloat()) * reach)
    }
}

/** The cue as a finger draws it back and pushes it on, which strikes, so fast and so far astray, once it is back at the ball, or is let go on its way there. */
@Composable
private fun Stroke(hands: Hands, strays: Int, onStruck: (fast: Int, astray: Double) -> Unit, modifier: Modifier) {
    val told = stringResource(R.string.pool_stroke)
    val strike by rememberUpdatedState(onStruck)
    val share by rememberUpdatedState(strays)
    var off by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier.width(44.dp).heightIn(min = 90.dp, max = 260.dp).fillMaxHeight().testTag("pool stroke").semantics { contentDescription = told }.systemGestureExclusion().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (!hands.canHold) return@awaitEachGesture

                down.consume()
                // In dp, from where the cue was last at the ball
                val trail = mutableListOf(down.uptimeMillis to down.position / density)

                fun strikes(): Boolean {
                    val turn = trail.indices.maxBy { trail[it].second.y }
                    val (began, back, now) = listOf(0, turn, trail.lastIndex).map { trail[it].second.y.toDouble() }
                    val fast = PoolView.stroke(began, back, now, -flicked(trail.drop(turn)).y.toDouble()) ?: return false

                    strike(fast, off * PoolView.ASTRAY)
                    return true
                }

                while (true) {
                    val change = awaitDragOrCancellation(down.id) ?: break
                    change.consume()
                    // Every move since the last frame, or one drawn late would blunt a quick stroke
                    trail += change.historical.map { it.uptimeMillis to it.position / density } + (change.uptimeMillis to change.position / density)
                    val (began, now) = trail.first().second to trail.last().second
                    val isAtBall = now.y <= began.y

                    off = PoolView.off(began.lying, trail.maxBy { (_, at) -> at.y }.second.lying, now.lying, share).toFloat()
                    if ((isAtBall || !change.pressed) && strikes()) return@awaitEachGesture
                    if (!change.pressed) break

                    if (isAtBall) trail.subList(0, trail.lastIndex).clear()
                    hands.hold(hands.cue.copy(drawn = ((now.y - began.y) * density / (size.height * PoolView.TRAVELS) * PoolCue.ALL).roundToInt().coerceIn(0, PoolCue.ALL)))
                }

                off = 0f
                hands.hold(hands.cue.copy(drawn = 0), isDone = true)
            }
        },
    ) {
        val ball = size.width * 0.28f
        val wide = size.width * 0.36f
        val aside = (off.dp.toPx()).coerceIn((wide - size.width) / 2, (size.width - wide) / 2)
        val left = (size.width - wide) / 2 + aside
        val top = 2.4f * ball + size.height * PoolView.TRAVELS.toFloat() * hands.cue.drawn / PoolCue.ALL

        drawRoundRect(Groove, cornerRadius = CornerRadius(size.width / 2))
        drawCircle(Brush.radialGradient(Ivory, center = Offset(center.x - ball * 0.3f, ball), radius = ball * 1.5f), ball, Offset(center.x, 1.3f * ball))
        clipRect(bottom = size.height - 2.dp.toPx()) {
            drawRoundRect(Chalk, Offset(left, top), Size(wide, wide), CornerRadius(wide / 3))
            drawRect(Ferrule, Offset(left, top + wide * 0.35f), Size(wide, wide * 0.8f))
            drawRect(Brush.horizontalGradient(Shaft, left, left + wide), Offset(left, top + wide * 1.15f), Size(wide, size.height))
        }
    }
}
