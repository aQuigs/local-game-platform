package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitDragOrCancellation
import androidx.compose.foundation.gestures.awaitEachGesture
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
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
import com.sqftware.gamenight.table.CueTable
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.CueView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.ui.now
import com.sqftware.gamenight.ui.phone.Shading
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// All as in the page's cueboard.js, in meters from the middle of the table: to the right, up it as it is seen from above, and up from what things lie on

/** How long the camera takes to swing to another view, in milliseconds. */
private const val SWING = 700

/** How far the cue is drawn away until it is out of sight, in meters. */
private const val GONE = 2f

/** How far from its edge something can still be touched, and how far a finger goes before it is no tap. */
private val Near = 26.dp
private val Slop = 6.dp

/** How wide what the cue is handled with is, beside the table. */
internal val HandWidth = 72.dp

internal val Smoke = Color(0xB3101214)
internal val Chalk = Color(0xFF3F7FB5)
private val Ferrule = Color(0xFFF2EEDF)
private val Shaft = listOf(Color(0xFFB98D55), Color(0xFFEBC893), Color(0xFFB98D55))
private val Groove = Color(0x99100C0A)
/** How one kind of [CueTable] is shown, and what is its own of what can be done with a cue there: all the rest is alike wherever one is used, as [Shooting] has it. */
internal interface CueLook<T> where T : Piece, T : CueTable {
    /** What draws it, in the look of the table. */
    @get:Composable
    val shader: String

    /** How far around its middle what the cue strikes reaches, in meters. */
    val radius: Float

    /** How tall a picture of it is for its width, of all of it from above, or null for one from behind the cue. */
    val pictured: Float? get() = null

    /** From where whoever has the cue looks along it. */
    val aiming: CueView.Sight

    /** From where all of it is looked down on. */
    val above: Overhead

    /** That [piece], if it is one of this kind. */
    fun of(piece: Piece): T?

    /** All on it on its way [from] where it was, short of where it goes [to]. */
    fun between(from: T, to: T, by: Float): T

    /** From where whoever struck with the [cue] then watches where all goes. */
    fun watching(table: T, cue: PoolCue): CuePose

    /** Where the tip of the [cue] is, held over all that is behind what it strikes and drawn back [by] so many meters, and which way its butt is from there, one long. */
    fun stick(table: T, cue: PoolCue, by: Double): Pair<Vector3, Vector3>

    /** Which way whoever is at [seat] looks at it, in radians clockwise from up the table. */
    fun heading(table: T, cue: PoolCue, seat: Seat?): Float = 0f

    /** Gives its shader all but the camera, the cue and where that points, which it is told whether to show. */
    fun Shading.show(table: T, cue: PoolCue, hasAim: Boolean)

    /** The [cue] with what a [finger] taps there named, or so [near] it, or as it was. */
    fun named(table: T, cue: PoolCue, camera: CourtCamera, finger: Offset, near: Float): PoolCue = cue

    /** What draws what is struck, as it lies before the cue that a finger draws back: its middle and how far around that it reaches. */
    @Composable
    fun drawsStruck(): DrawScope.(Offset, Float) -> Unit

    /** What else there is to handle, over that cue. */
    @Composable
    fun Handles(hands: Hands) = Unit

    /** What is told beside it. */
    @Composable
    fun Told(table: T, ui: TableUi) = Unit
}

/** Over something half so [wide] and [long], so [high] up. */
internal class Overhead(private val wide: Double, private val long: Double, private val high: Double) {
    /** All of that, as large as there is room for it in a picture so large with so much taken off its right side. */
    fun pose(size: Size, beside: Float, heading: Float): CuePose {
        val scale = min(size.height / 2 / long, (size.width - beside) / 2 / wide)
        val degrees = 2 * atan(size.height / 2 / (scale * high)) * 180 / PI

        return CuePose(Offset.Zero, heading, PI.toFloat() / 2, high.toFloat(), degrees.toFloat(), 0.5f)
    }
}

/** As it is looked at along the way of the [cue]. */
internal fun CueView.Sight.along(cue: PoolCue): CuePose = toward((cue.at + cue.way * ahead) * (1 - inward), cue.way)

/** As a place there is looked [at] that [way]. */
internal fun CueView.Sight.toward(at: Vector, way: Vector): CuePose = CuePose(at.seen, atan2(way.x, way.y).toFloat(), atan2(up, back + ahead).toFloat(), hypot(back + ahead, up).toFloat(), degrees.toFloat(), down.toFloat())

internal val Vector.seen get() = Offset(x.toFloat(), y.toFloat())
private val Offset.lying get() = Vector(x.toDouble(), y.toDouble())

/** Where something is [by] so much of the time between two views, on its way from [was] to [now] around every bend it took. */
internal fun between(was: PoolTable.Bend, bends: List<PoolTable.Bend>, now: PoolTable.Bend, by: Float): Pair<Int, Int> {
    val stops = listOf(was.copy(after = 0)) + bends + now.copy(after = GLIDE_MILLIS)
    val next = stops.indexOfFirst { it.after > by * GLIDE_MILLIS }.coerceAtLeast(1)
    val (one, other) = stops[next - 1] to stops[next]
    val part = ((by * GLIDE_MILLIS - one.after) / (other.after - one.after).coerceAtLeast(1)).coerceIn(0f, 1f)

    return lerp(one.x, other.x, part) to lerp(one.y, other.y, part)
}

/**
 * A camera so [far] from the point [at] that things lie on, which it shows so far [down] the picture. Its [heading] is how far it is turned clockwise from looking up the table, and
 * its [pitch] how far down it looks, in radians, and so many [degrees] are seen from top to bottom.
 */
internal data class CuePose(val at: Offset, val heading: Float, val pitch: Float, val far: Float, val degrees: Float, val down: Float) {
    /** For a picture so large, in the middle of what is left of it with so much taken off its right side. */
    fun camera(size: Size, beside: Float): CourtCamera {
        val forward = Aloft(cos(pitch) * sin(heading), cos(pitch) * cos(heading), -sin(pitch))
        val target = Aloft(at.x, at.y, 0f)

        return CourtCamera(target - forward * far, target, degrees, size, Offset((size.width - beside) / 2, size.height * down), up = Aloft(sin(pitch) * sin(heading), sin(pitch) * cos(heading), cos(pitch)))
    }
}

/** As an [angle] in radians, but at most half a turn either way. */
private fun nearest(angle: Float) = (angle + PI.toFloat()).mod(2 * PI.toFloat()) - PI.toFloat()

private fun between(from: CuePose, to: CuePose, by: Float) = CuePose(
    androidx.compose.ui.geometry.lerp(from.at, to.at, by), from.heading + nearest(to.heading - from.heading) * by, lerp(from.pitch, to.pitch, by), lerp(from.far, to.far, by),
    lerp(from.degrees, to.degrees, by), lerp(from.down, to.down, by),
)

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
private data class CueScene<T>(
    val pose: CuePose,
    val table: T,
    val cue: PoolCue,

    /** The cue, by its tip and which way its butt is, until it is out of sight. */
    val stick: Pair<Vector3, Vector3>?,

    /** The aiming line, from what is struck to where that will be as it hits something, where it is shown. */
    val aim: Pair<Vector, Vector>?,
)

/** The uniforms that every table shot at with a cue has. */
private fun Shading.show(scene: CueScene<*>) {
    val (tip, butt) = scene.stick ?: (Vector3.NONE to Vector3.NONE)
    val (from, to) = (scene.aim ?: (Vector.NONE to Vector.NONE)).let { (from, to) -> from.seen to to.seen }

    set("tip", tip.x.toFloat(), tip.y.toFloat(), tip.z.toFloat(), if (scene.stick == null) -1f else 1f)
    set("butt", butt.x.toFloat(), butt.y.toFloat(), butt.z.toFloat())
    set("aim", from.x, from.y, to.x, to.y)
}

/** What a cue is used on in a pile of its own, in this look. */
internal fun <T> CueLook<T>.whole(): Whole where T : Piece, T : CueTable =
    Whole(TALL, isAsWide = true, pictured = pictured ?: TALL) { pile, ui, touches, modifier -> Shooting(pile, this, ui, touches, modifier) }

private const val TALL = 1.9f

/**
 * What a cue is used on as the newest snapshot has it, as [look] shows it, from behind the cue or from above, as whoever looks likes it. While a seat here has the cue, a
 * finger that is dragged turns it, finely where it goes slowly, or carries what it strikes, where that may be put down. Beside that is the cue to draw back and strike with,
 * under whatever else there is to handle.
 */
@Composable
internal fun <T> Shooting(table: PileView, look: CueLook<T>, ui: TableUi, touches: Touches, modifier: Modifier) where T : Piece, T : CueTable {
    val pile = table.latest(ui.newest)
    val told = pile.pieces.firstOrNull() as? PoolCue ?: return
    val lies = look.of(pile.pieces.getOrNull(1) ?: return) ?: return
    val (seat, hold) = touches.live { it.hold } ?: (null to null)
    val held = rememberHeld<PoolCue> { it.isStruck }
    LaunchedEffect(hold == null) { if (hold == null) held.value = null }

    val said by rememberUpdatedState(told)
    val lying by rememberUpdatedState(lies)
    var isTouched by remember { mutableStateOf(false) }
    val onHold by rememberUpdatedState(if (seat == null || hold == null) null else { cue: PoolCue -> touches.onMove(seat, hold.copy(held = cue)) })
    val hands = remember {
        object : Hands {
            private var reported = -REPORTS.toLong()

            override val cue get() = held.value ?: said
            override val canHold get() = onHold != null && !cue.isStruck

            override fun hold(cue: PoolCue, isDone: Boolean) {
                isTouched = !isDone
                val report = onHold?.takeIf { canHold } ?: return
                val now = now()

                held.value = cue
                if (isDone || now - reported >= REPORTS) report(cue).also { reported = now }
            }
        }
    }

    val isStruck by remember { derivedStateOf { hands.cue.isStruck } }
    val isPictured = isPictured
    var isAbove by rememberSaveable { mutableStateOf(isPictured && look.pictured != null) }
    // The camera stays where it is while a finger carries what the cue strikes, and then goes after it
    var carriedFrom by remember { mutableStateOf<CuePose?>(null) }
    val isCarried = carriedFrom != null
    val last = remember { arrayOf<CuePose?>(null) }
    val left = remember(isAbove, isStruck, isCarried) { last[0] }
    val swing = remember(isAbove, isStruck, isCarried) { Animatable(if (left == null) 1f else 0f) }
    LaunchedEffect(swing) { swing.animateTo(1f, tween(SWING)) }

    val shown = gliding(lies) { from, to, by -> if (from.tick > to.tick || by >= 1f) to else look.between(from, to, by) }
    val shownCue = gliding(told, REPORTS, between = ::between)
    val pulled by animateFloatAsState(if (isStruck) 0f else 1f, tween(GLIDE_MILLIS, easing = { it * it }))
    // Drawn away once it has struck
    val away by animateFloatAsState(if (isStruck) (lies.tick - CueView.LEAVES).coerceAtLeast(0) * CueView.LEAVING.toFloat() else 0f, tween(GLIDE_MILLIS, easing = LinearEasing))
    val here = ui.seats.filter { it.here }
    val looks by rememberUpdatedState(here.singleOrNull()?.seat ?: if (here.isEmpty()) ui.seats.firstOrNull()?.seat else told.seat)
    val pose = { size: Size, beside: Float ->
        val cue = held.value ?: shownCue()
        val goes = if (isAbove) look.above.pose(size, beside, look.heading(lying, cue, looks)) else if (isStruck) look.watching(lying, cue) else look.aiming.along(cue)

        (carriedFrom ?: left?.let { between(it, goes, swing.value) } ?: goes).also { last[0] = it }
    }
    val scene = { size: Size, beside: Float ->
        val now = shown()
        val cue = held.value ?: shownCue()

        CueScene(
            pose(size, beside),
            now,
            cue,
            if (away < GONE) look.stick(now, cue, cue.drawn * pulled * CueView.DRAWS / PoolCue.ALL + away) else null,
            if (now.hasLine && !cue.isStruck) cue.at to now.sighted(cue).first else null,
        )
    }
    val isSettled by settled { listOf(shown(), held.value ?: shownCue(), carriedFrom, swing.value, pulled, away) }
    val picture = rememberTracedPicture(look.shader)
    val beside = if (isPictured) 0.dp else HandWidth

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
                        val isOnStruck = lying.isInHand && camera.isNear(from, look.radius, down.position, Near.toPx())
                        val grip = camera.see(Aloft(from.x.toFloat(), from.y.toFloat(), 0f)) - down.position
                        var toward = hands.cue.toward * PI / PoolCue.HALF_TURN
                        var hasMoved = false
                        var before = down.uptimeMillis to down.position
                        val isLifted = drag(down.id) { change ->
                            change.consume()
                            if (!hasMoved && (change.position - down.position).getDistance() < Slop.toPx()) return@drag

                            val cue = hands.cue
                            if (isOnStruck) {
                                carriedFrom = stood
                                hands.hold(lying.turned(cue, cue.with(lying.holding(camera.onFloor(change.position + grip).lying))))
                            } else if (hasMoved) {
                                val (time, at) = before
                                val gone = change.position - at
                                val fine = CueView.finely(gone.getDistance() / size.width * 1000.0 / (change.uptimeMillis - time).coerceAtLeast(1))
                                toward += fine * if (isAbove) CueView.swept(from, camera.onFloor(at).lying, camera.onFloor(change.position).lying) else CueView.TURNS * gone.x / size.width
                                hands.hold(lying.turned(cue, cue.copy(toward = PoolCue.toward(toward))))
                            }
                            hasMoved = true
                            before = change.uptimeMillis to change.position
                        }
                        carriedFrom = null
                        hands.hold(if (hasMoved || !isLifted) hands.cue else look.named(lying, hands.cue, camera, down.position, Near.toPx()), isDone = true)
                    }
                }
                .drawBehind {
                    draw(scene(size, beside.toPx()), look, picture, beside.toPx(), isStill = isSettled && !isTouched)
                },
        )
        if (isPictured) return@Box
        // Nothing is any wider, or it would lie over the table
        Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(HandWidth).padding(4.dp), Arrangement.spacedBy(8.dp)) {
            SmallButton(if (isAbove) R.string.cue_from_behind else R.string.cue_from_above, Modifier.fillMaxWidth()) { isAbove = !isAbove }
            look.Told(lies, ui)
            if (hold != null && !isStruck) Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp, Alignment.Bottom), Alignment.CenterHorizontally) {
                look.Handles(hands)
                Stroke(hands, lies.strays, { fast, astray -> hands.hold(lying.struck(hands.cue, fast, astray), isDone = true) }, look.drawsStruck(), Modifier.weight(1f, fill = false))
            }
        }
    }
}

private fun <T> DrawScope.draw(scene: CueScene<T>, look: CueLook<T>, picture: TracedPicture, beside: Float, isStill: Boolean) where T : Piece, T : CueTable {
    val camera = scene.pose.camera(size, beside)

    picture.draw(this, scene, isStill) {
        show(camera)
        show(scene)
        look.run { show(scene.table, scene.cue, hasAim = scene.aim != null) }
    }
}

/** An [empty] one from above, in the look of the table. */
@Composable
internal fun <T> Swatch(empty: T, look: CueLook<T>, modifier: Modifier) where T : Piece, T : CueTable {
    val picture = rememberTracedPicture(look.shader)

    // Struck, so that nothing is aimed at
    Box(modifier.drawBehind { draw(CueScene(look.above.pose(size, beside = 0f, heading = 0f), empty, PoolCue(Seat(0), fast = PoolCue.SLOWEST), stick = null, aim = null), look, picture, beside = 0f, isStill = true) })
}

/** What handles the cue of a seat here: how it is held as this screen has it, and to hold it another way, which others are told now and then, and once that is done. */
internal interface Hands {
    val cue: PoolCue
    val canHold: Boolean

    fun hold(cue: PoolCue, isDone: Boolean = false)
}

/** Whether a finger there is at something with a [radius] that lies [at] a place, or so near it. */
private fun CourtCamera.isNear(at: Vector, radius: Float, finger: Offset, near: Float): Boolean = off(Aloft(at.x.toFloat(), at.y.toFloat(), radius), radius, finger) < near

/** How far a finger is from the edge of something round there. */
internal fun CourtCamera.off(at: Aloft, radius: Float, finger: Offset) = (see(at) - finger).getDistance() - radius * scale(at)

@Composable
internal fun SmallButton(text: Int, modifier: Modifier, isEnabled: Boolean = true, onClick: () -> Unit) {
    val colors = ButtonDefaults.buttonColors(Smoke, Color.White, Smoke, Color.White.copy(alpha = 0.38f))

    Button(onClick, modifier, isEnabled, colors = colors, contentPadding = PaddingValues(4.dp)) { Text(stringResource(text), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) }
}

/** The cue as a finger draws it back and pushes it on, which strikes, so fast and so far astray, once it is back at what it strikes, or is let go on its way there. */
@Composable
private fun Stroke(hands: Hands, strays: Int, onStruck: (fast: Int, astray: Double) -> Unit, drawStruck: DrawScope.(Offset, Float) -> Unit, modifier: Modifier) {
    val told = stringResource(R.string.cue_stroke)
    val strike by rememberUpdatedState(onStruck)
    val share by rememberUpdatedState(strays)
    var off by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier.width(44.dp).heightIn(min = 90.dp, max = 260.dp).fillMaxHeight().testTag("cue stroke").semantics { contentDescription = told }.systemGestureExclusion().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (!hands.canHold) return@awaitEachGesture

                down.consume()
                // In dp, from where the cue was last at the ball
                val trail = mutableListOf(down.uptimeMillis to down.position / density)

                fun strikes(): Boolean {
                    val turn = trail.indices.maxBy { trail[it].second.y }
                    val (began, back, now) = listOf(0, turn, trail.lastIndex).map { trail[it].second.y.toDouble() }
                    val fast = CueView.stroke(began, back, now, -flicked(trail.drop(turn)).y.toDouble()) ?: return false

                    strike(fast, off * CueView.ASTRAY)
                    return true
                }

                while (true) {
                    val change = awaitDragOrCancellation(down.id) ?: break
                    change.consume()
                    // Every move since the last frame, or one drawn late would blunt a quick stroke
                    trail += change.historical.map { it.uptimeMillis to it.position / density } + (change.uptimeMillis to change.position / density)
                    val (began, now) = trail.first().second to trail.last().second
                    val isAtBall = now.y <= began.y

                    off = CueView.off(began.lying, trail.maxBy { (_, at) -> at.y }.second.lying, now.lying, share).toFloat()
                    if ((isAtBall || !change.pressed) && strikes()) return@awaitEachGesture
                    if (!change.pressed) break

                    if (isAtBall) trail.subList(0, trail.lastIndex).clear()
                    hands.hold(hands.cue.copy(drawn = ((now.y - began.y) * density / (size.height * CueView.TRAVELS) * PoolCue.ALL).roundToInt().coerceIn(0, PoolCue.ALL)))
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
        val top = 2.4f * ball + size.height * CueView.TRAVELS.toFloat() * hands.cue.drawn / PoolCue.ALL

        drawRoundRect(Groove, cornerRadius = CornerRadius(size.width / 2))
        drawStruck(Offset(center.x, 1.3f * ball), ball)
        clipRect(bottom = size.height - 2.dp.toPx()) {
            drawRoundRect(Chalk, Offset(left, top), Size(wide, wide), CornerRadius(wide / 3))
            drawRect(Ferrule, Offset(left, top + wide * 0.35f), Size(wide, wide * 0.8f))
            drawRect(Brush.horizontalGradient(Shaft, left, left + wide), Offset(left, top + wide * 1.15f), Size(wide, size.height))
        }
    }
}
