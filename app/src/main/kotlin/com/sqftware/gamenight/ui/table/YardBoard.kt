package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.Yard.Companion.BALL
import com.sqftware.gamenight.table.Yard.Companion.GATE
import com.sqftware.gamenight.table.Yard.Companion.HALF
import com.sqftware.gamenight.table.Yard.Companion.WALL
import com.sqftware.gamenight.table.Yard.Companion.trackAt
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import com.sqftware.gamenight.ui.pieces.put
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

// All as in the page's yard.js, in centimeters across the yard from its middle, up it from the near edge of the buttons, and up from the table

/** How far down the yard is seen from, as in tools/puppyracers.html, which draws its pictures. */
private val Pitch = Tilt(52)

/** What yard.webp shows, as seen, and the side of a picture of yardparts.webp, which is put at its middle. */
private val Picture = Rect(-10.6f, -39.8f, 10.6f, 1.2f)
private const val CELL = 10f

/** A point on the left of the yard and its twin on the right, given the right. */
private fun sides(right: Aloft) = listOf(right.copy(x = -right.x), right)

/** How far up from the table a racer is, and the hinge of each gate. */
private const val RACER = 0.7f
private val Hinges = sides(Aloft(trackAt(1, GATE).x.toFloat() + 1.95f, GATE.toFloat(), 2.1f))

/** Where each button is, how near the middle of its cap as drawn a finger presses it, and how near a press is hard, which alone flips a racer over. */
private val Caps = sides(Aloft(5.6f, 4.6f, 2.6f))
private const val CAP = 2.75f
private const val HARD = 1.65f

/** The pictures of a head flipping over end at its facing back, and of a gate swinging, toward the start at the first, shut and toward the bowl at the last. */
private const val LAST = 6f
private const val SHUT = 3f

/** The rows of yardparts.webp, after the racers', whose balls are in the order of their dyes. */
private const val BALLS = 2
private const val GATES = 3
private const val BUTTONS = 5

/** In milliseconds: a head flipping over, a gate swinging, a button down, and a press shown before its host says so. */
private const val FLIP = 240
private const val SWING = 120
private const val DOWN = 90L
private const val AHEAD = 1000L

/** How far behind the middle of a racer, as seen, the tag with its player's name starts, and how wide that may be at the most. */
private const val TRAIL = 2.1f
private const val TAG = 7.2f

/** How many pictures a head lifts, and in how many milliseconds it is back: as it nods a step, and as a press at an end fails to flip it over. */
private val Nod = 1f to 120
private val FallBack = 3f to 200

private val yards = PictureSheet(R.drawable.yard)
private val parts = PictureSheet(R.drawable.yardparts, columns = 7, rows = 6)

internal val YardBoard = Whole(Picture.height / Picture.width) { pile, ui, touches, modifier ->
    val seat = ui.here
    val press = seat?.let(touches.offers::get)?.run { press?.takeIf(::isLive) }

    Raced(pile, ui, press, { made -> seat?.let { touches.onMove(it, made) } }, modifier)
}

fun racerTag(track: Int) = "racer:$track"

/** Where the middle of [track]'s button is drawn, in widths of the yard from its corner. */
internal fun buttonAt(track: Int) = (Pitch.seen(Caps[track]) - Picture.topLeft) / Picture.width

private val Yard.Ball.at get() = Aloft(x / 10f, y / 10f, z / 10f)

/** Where a racer on [track] is, so far [up] the yard. */
private fun racerAt(track: Int, up: Float) = Aloft(trackAt(track, up.toDouble()).x.toFloat(), up, RACER)

/** How far to the right of the middle of [track] this is. */
private fun Aloft.off(track: Int) = x - racerAt(track, y).x

/** This racer as drawn: as it will be [ahead] once its host has the presses made here, which depends on those alone, until it has. */
private fun Yard.Racer.drawn(ahead: Yard.Racer?) = ahead?.takeIf { it.presses > presses } ?: this

/**
 * Where [balls] are drawn with this racer drawn on [track]: coming back, each in its way just ahead of its front or of the ball before it,
 * which its host may not have pushed yet, but held at the end of the wall, where its host rolls it out. Going up, its host glances a ball aside, which is not foretold, and one in its side yard is on its way home.
 */
private fun Yard.Racer.clearing(balls: List<Aloft>, track: Int): List<Aloft> {
    if (!isComingBack) return balls

    val drawn = balls.toMutableList()
    var front = span.start
    for (i in balls.indices.sortedByDescending { balls[it].y }) {
        val ball = balls[i]
        val across = ball.off(track)
        // From its tail, as a press or two made here may have carried it past where its host has it
        if (abs(across) >= HALF || ball.y > span.endInclusive) continue

        val at = minOf(ball.y.toDouble(), maxOf(front, WALL) - BALL)
        drawn[i] = racerAt(track, at.toFloat()).let { ball.copy(x = it.x + across, y = it.y) }
        front = at - BALL
    }

    return drawn
}

/** How far the gate of [track] is swung: shut, unless its racer is in it, which swings it the way it faces, or one of [balls], which only go out through it. */
private fun Yard.Racer.gate(track: Int, balls: List<Aloft>): Float {
    val isIn = GATE in span

    return when {
        isIn && !isComingBack -> LAST
        isIn || balls.any { abs(it.off(track)) < HALF + BALL && abs(it.y - GATE) < BALL } -> 0f
        else -> SHUT
    }
}

private fun mixed(from: List<Float>, to: List<Float>, by: Float) = from.zip(to) { a, b -> lerp(a, b, by) }

/** How many pictures a [racer]'s head is lifted from how it faces, as it nods a step, or at an end starts to flip over and falls back. */
@Composable
private fun nodding(racer: Yard.Racer): () -> Float {
    val way = remember { Animatable(1f) }
    var was by remember { mutableStateOf(racer) }
    var lift by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(racer.presses) {
        val last = was.also { was = racer }
        if (racer.presses < last.presses) way.snapTo(1f)
        // Where it flips over, its head stays as far as it had lifted, as the nod is cut short, and goes on over from there
        if (racer.presses <= last.presses || racer.isComingBack != last.isComingBack) return@LaunchedEffect

        val (high, millis) = if (racer.step != last.step) Nod else FallBack
        lift = if (racer.isComingBack) -high else high
        way.snapTo(0f)
        way.animateTo(1f, tween(millis, easing = LinearEasing))
    }

    return { lift * sin(PI.toFloat() * way.value) }
}

/**
 * A yard as the newest snapshot has it, where a finger coming down on the button of the seat here makes its [press]: hard near the middle of
 * its cap, and soft anywhere else on it. That shows and is heard at once: the button goes down, and the racer as it will be once its host has the
 * presses made here, until its host says otherwise. It does so itself rather than through AtOnce.kt since every press is a step
 * whatever the other seat does, and the game races its seats the whole time, which turns that off.
 */
@Composable
private fun Raced(table: PileView, ui: TableUi, press: Move.Press?, make: (Move.Press) -> Unit, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val yard = pile.pieces.firstOrNull() as? Yard ?: return
    val own = ui.here?.index ?: -1
    var ahead by remember { mutableStateOf<Yard.Racer?>(null) }
    var isDown by remember { mutableStateOf(false) }
    val heard = LocalHeard.current
    val onPress by rememberUpdatedState { isHard: Boolean ->
        val host = yard.racers.getOrNull(own)
        if (host != null && press != null) {
            val drawn = host.drawn(ahead)
            val next = drawn.pressed(isHard)
            ahead = next
            make(press.copy(isHard = isHard))
            heard(Cue.PRESS)
            if (next.isComingBack != drawn.isComingBack) heard(Cue.FLIP)
        }
    }
    LaunchedEffect(ahead) {
        if (ahead == null) return@LaunchedEffect
        isDown = true
        delay(DOWN)
        isDown = false
        delay(AHEAD - DOWN)
        ahead = null
    }

    val racers = yard.racers.mapIndexed { at, racer -> if (at == own) racer.drawn(ahead) else racer }
    val spots = yard.balls.map { it.at }.let { at -> racers.getOrNull(own)?.clearing(at, own) ?: at }
    val ys = gliding(racers.map { it.y.toFloat() }, between = ::mixed)
    val heads = gliding(racers.map { if (it.isComingBack) LAST else 0f }, FLIP, between = ::mixed)
    val nods = racers.map { nodding(it) }
    val gates = gliding(racers.mapIndexed { track, racer -> racer.gate(track, spots) }, SWING, between = ::mixed)
    val balls = gliding(spots) { from, to, by -> from.zip(to) { was, now -> between(was, now, by) } }
    val sheet = parts.read(LocalResources.current)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics {
                contentDescription = pile.label.shown()
                // As by TalkBack, which taps nowhere in particular
                if (press != null) {
                    onClick {
                        onPress(true)
                        true
                    }
                }
            }
            .systemGestureExclusion()
            .then(if (ui.here == null) Modifier else Modifier.onButton(own) { onPress(it) })
            .pictured(yards)
            // A layer of their own, so that the yard is not drawn again as they move
            .graphicsLayer {}
            .drawBehind {
                inPicture(Picture) {
                    fun put(at: Aloft, column: Int, row: Int) = put(parts, sheet, Rect(Pitch.seen(at), CELL / 2), column, row)
                    val (up, swung, faced) = listOf(ys(), gates(), heads())
                    val far = Hinges.mapIndexed { track, hinge -> hinge.y to { put(hinge, swung[track].roundToInt(), GATES + track) } } +
                        balls().zip(yard.balls) { at, ball -> at.y to { put(at, ball.dye.ordinal, BALLS) } } +
                        up.mapIndexed { track, y -> y to { put(racerAt(track, y), (faced[track] + nods[track]()).roundToInt().coerceIn(0, LAST.toInt()), track) } }

                    far.sortedByDescending { it.first }.forEach { it.second() }
                    Caps.forEachIndexed { track, cap -> put(cap, 2 * track + if (track == own && isDown) 1 else 0, BUTTONS) }
                }
            },
    ) {
        for (seat in ui.seats) {
            val track = seat.seat.index
            val behind = Modifier.behind(track, { Pitch.seen(racerAt(track, ys()[track])) }, { heads()[track] / LAST })

            // Never lit as one the table waits on, since both are for the whole race
            Box(behind.testTag(racerTag(track)).padding(horizontal = Gap).tagged(LocalTableColors.current.cardInk)) { SeatName(seat.copy(toAct = false)) }
        }
    }
}

/**
 * Trails behind the racer on [track] that is [at] a point as seen, its head [turned] from not at all to all the way back, so as to cover nothing
 * it runs at or pushes, and stays on its own half, as two abreast in the bowl are nearer than their tags are wide.
 */
private fun Modifier.behind(track: Int, at: () -> Offset, turned: () -> Float) = layout { measurable, constraints ->
    val unit = constraints.maxWidth / Picture.width
    val tag = measurable.measure(Constraints(maxWidth = (TAG * unit).roundToInt()))

    layout(constraints.maxWidth, constraints.maxHeight) {
        val middle = (at() - Picture.topLeft) * unit
        val down = lerp(1f, -1f, turned()) * (TRAIL * unit + tag.height / 2f)
        val half = constraints.maxWidth / 2f
        val apart = 6.dp.toPx()
        val left = (middle.x - tag.width / 2f).let { if (track == 0) minOf(it, half - apart - tag.width) else maxOf(it, half + apart) }
        tag.place(Offset(left, middle.y + down - tag.height / 2f).round())
    }
}

/**
 * Does [press], hard or not, as a finger comes down on the button of [track], but only while no finger that pressed it before is still
 * down, as the button has to come back up before it goes down again, so that a second finger cannot press it twice as fast. It is the
 * first [press] given, so it reads what changes from state.
 */
private fun Modifier.onButton(track: Int, press: (isHard: Boolean) -> Unit) = pointerInput(track) {
    val holding = mutableSetOf<PointerId>()

    awaitPointerEventScope {
        while (true) {
            val changes = awaitPointerEvent().changes
            holding.removeAll { id -> changes.none { it.id == id && it.pressed } }
            for (down in changes) {
                val off = (down.position / size.width.toFloat() - buttonAt(track)).getDistance() * Picture.width
                if (!down.changedToDown() || off > CAP) continue

                if (holding.isEmpty()) press(off <= HARD)
                holding += down.id
            }
        }
    }
}
