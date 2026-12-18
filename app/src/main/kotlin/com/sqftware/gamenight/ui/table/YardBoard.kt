package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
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

/** Where each racer starts, and how far it goes. */
private const val START = 10f
private val Starts = sides(Aloft(3.8f, START, 0.7f))
private const val LENGTH = 26f

/** Where each ball lies in the bowl, where one pushed is from its racer, and where the first in each side yard is and how far apart they are. */
private val Bowl = listOf(Aloft(-6.9f, 34.6f, 3f), Aloft(-3.9f, 40.6f, 3.4f), Aloft(0f, 41f, 3.4f), Aloft(3.9f, 40.6f, 3.4f), Aloft(6.9f, 34.6f, 3f))
private val Pushed = Aloft(0f, -5.4f, 3.1f)
private val Homes = sides(Aloft(7.3f, 25.4f, 2.85f))
private const val APART = 3.9f

/** How far up the yard the gates are, their hinges, how far a racer reaches back to its tail and ahead to its nose, and a ball either way. */
private const val GATE = 29.6f
private val Hinges = sides(Aloft(5.75f, GATE, 2.1f))
private const val TAIL = 2.5f
private const val NOSE = 3.6f
private const val BALL_REACH = 1.85f

/** Where each button is, and how near the middle of its cap as drawn a press is hard, which alone flips a racer over. */
private val Caps = sides(Aloft(5.6f, 4.6f, 2.6f))
private const val HARD = 1.65f

/** The pictures of a head flipping over end at its facing back, and of a gate swinging, toward the start at the first, shut and toward the bowl at the last. */
private const val LAST = 6f
private const val SHUT = 3f

/** The rows of yardparts.webp, after the racers', whose balls are in the order of their dyes. */
private const val BALLS = 2
private const val GATES = 3
private const val BUTTONS = 5

/** In milliseconds: a head flipping over, a ball rolling to its place, a gate swinging, a button down, and a press shown before its host says so. */
private const val FLIP = 240
private const val ROLL = 300
private const val SWING = 120
private const val DOWN = 90L
private const val AHEAD = 1000L

/** How many pictures a head lifts, and in how many milliseconds it is back: as it nods a step, and as a press at an end fails to flip it over. */
private val Nod = 1f to 120
private val FallBack = 3f to 200

private val yards = PictureSheet(R.drawable.yard)
private val parts = PictureSheet(R.drawable.yardparts, columns = 7, rows = 6)

internal val YardBoard = Whole(Picture.height / Picture.width) { pile, ui, touches, modifier ->
    val seat = ui.seats.firstOrNull { it.here }?.seat
    val press = seat?.let(touches.offers::get)?.run { press?.takeIf(::isLive) }

    Raced(pile, ui.newest, seat, press, { made -> seat?.let { touches.onMove(it, made) } }, modifier)
}

/** Where the middle of [track]'s button is drawn, in widths of the yard from its corner. */
internal fun buttonAt(track: Int) = (Pitch.seen(Caps[track]) - Picture.topLeft) / Picture.width

private fun isHard(at: Offset, track: Int) = (at - buttonAt(track)).getDistance() * Picture.width <= HARD

/** Where a ball lies: from its racer on its [track] where that pushes it, to go along with it, or else on the yard. */
private data class BallPlace(val at: Aloft, val track: Int? = null) {
    private fun up(ys: List<Float>) = track?.let(ys::get) ?: 0f

    /** Where it is, with each racer so far up the yard as [ys] has it. */
    fun where(ys: List<Float>) = at.copy(y = at.y + up(ys))

    /** On its way here from where it [was], so far [by]. */
    fun from(was: BallPlace, ys: List<Float>, by: Float) = copy(at = between(was.where(ys).run { copy(y = y - up(ys)) }, at, by))
}

private fun place(index: Int, track: Int?, home: Int?) = when {
    track == null -> BallPlace(Bowl[index])
    home == null -> BallPlace(Pushed.copy(x = Starts[track].x), track)
    else -> Homes[track].run { BallPlace(copy(y = y - home * APART)) }
}

private val Yard.Racer.y get() = START + step * LENGTH / Yard.STEPS

/** This racer as drawn: as it will be [ahead] once its host has the presses made here, which depends on those alone, until it has. */
private fun Yard.Racer.drawn(ahead: Yard.Racer?) = ahead?.takeIf { it.presses > presses } ?: this

/** How far its gate is swung: shut, unless it is in it from its tail to its nose, or to the far side of the ball it [pushes], which swings it the way it faces. */
private fun Yard.Racer.gate(pushes: Boolean): Float {
    val front = if (pushes) BALL_REACH - Pushed.y else NOSE
    val reach = if (isComingBack) y - front..y + TAIL else y - TAIL..y + front

    return if (GATE !in reach) SHUT else if (isComingBack) 0f else LAST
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
 * A yard as the [newest] snapshot has it, all of which is touched to make the [press] of [seat]'s button as the finger comes down: hard near
 * the middle of its cap, and soft anywhere else. That shows and is heard at once: the button goes down, and the racer as it will be once its
 * host has the presses made here, until its host says otherwise. It does so itself rather than through AtOnce.kt since every press is a step
 * whatever the other seat does, and the game races its seats the whole time, which turns that off.
 */
@Composable
private fun Raced(table: PileView, newest: State<Snapshot?>?, seat: Seat?, press: Move.Press?, make: (Move.Press) -> Unit, modifier: Modifier) {
    val pile = table.latest(newest)
    val yard = pile.pieces.firstOrNull() as? Yard ?: return
    val own = seat?.index ?: -1
    var ahead by remember { mutableStateOf<Yard.Racer?>(null) }
    var isDown by remember { mutableStateOf(false) }
    val heard = LocalHeard.current
    val onPress by rememberUpdatedState { at: Offset ->
        val host = yard.racers.getOrNull(own)
        if (host != null && press != null) {
            val isHard = isHard(at, own)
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
    val ys = gliding(racers.map { it.y }, between = ::mixed)
    val heads = gliding(racers.map { if (it.isComingBack) LAST else 0f }, FLIP, between = ::mixed)
    val nods = racers.map { nodding(it) }
    val gates = gliding(racers.mapIndexed { track, racer -> racer.gate(pushes = yard.balls.any { it.track == track && it.isPushed }) }, SWING, between = ::mixed)
    val balls = gliding(yard.balls.mapIndexed { index, (_, track, home) -> place(index, track, home) }, ROLL) { from, to, by ->
        val up = ys()
        from.zip(to) { was, place -> place.from(was, up, by) }
    }
    val sheet = parts.read(LocalResources.current)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics {
                contentDescription = pile.label.shown()
                // As by TalkBack, which taps nowhere in particular
                if (press != null) {
                    onClick {
                        onPress(buttonAt(own))
                        true
                    }
                }
            }
            .systemGestureExclusion()
            .onEachDown { onPress(it) }
            .pictured(yards)
            // A layer of their own, so that the yard is not drawn again as they move
            .graphicsLayer {}
            .drawBehind {
                inPicture(Picture) {
                    fun put(at: Aloft, column: Int, row: Int) = put(parts, sheet, Rect(Pitch.seen(at), CELL / 2), column, row)
                    val (up, swung, faced) = listOf(ys(), gates(), heads())
                    val far = Hinges.mapIndexed { track, hinge -> GATE to { put(hinge, swung[track].roundToInt(), GATES + track) } } +
                        balls().zip(yard.balls) { place, ball -> place.where(up).let { at -> at.y to { put(at, ball.dye.ordinal, BALLS) } } } +
                        up.mapIndexed { track, y -> y to { put(Starts[track].copy(y = y), (faced[track] + nods[track]()).roundToInt().coerceIn(0, LAST.toInt()), track) } }

                    far.sortedByDescending { it.first }.forEach { it.second() }
                    Caps.forEachIndexed { track, cap -> put(cap, 2 * track + if (track == own && isDown) 1 else 0, BUTTONS) }
                }
            },
    )
}
