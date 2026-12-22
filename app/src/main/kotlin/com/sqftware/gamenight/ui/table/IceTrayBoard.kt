package com.sqftware.gamenight.ui.table

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.IceView
import com.sqftware.gamenight.table.Move.Flick
import com.sqftware.gamenight.table.PileView
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// All as in the page's icetray.js

/**
 * How fast a finger swings the mallet at the least where it is lifted, and where it stops, as one that only aims does too, and how fast brings the mallet
 * nearly all the way down, in thousandths of the picture a second.
 */
private const val SWINGS = 1_000f
private const val HALTS = 2_000f
private const val DOWNRIGHT = 4_000f

/**
 * How long after a swing was at its fastest it still counts, how long a finger has to lie still to have stopped, and how long to tell of nothing before it is
 * taken to, as a slow phone may tell of one late, in milliseconds, and how much it may shake then.
 */
private const val RECENT = 150
private const val STOPPED = 40L
private const val SILENT = 80L
private const val SHAKES = 8f

/** How far from the middle of a block a swing may end to be for it: past the nearer half of the next. */
private const val REACH = 1.5f

/** How far a finger goes at least to have swung too slowly rather than slipped as it tapped: about a block at the front. */
private const val SWEEP = 100f

/** How high the mallet waits for its host to say it came down, and for how many milliseconds. */
private const val LOW = 0.25f
private const val WAITS = 1_000L

/** How far away the mallet still is in the picture when it is as high as it goes. */
private const val FARTHEST = 7.5f

/** Where the mallet is while nobody is to swing it, out of sight. */
private val Away = Aloft(9f, -5f, 5f)

/** How stiffly the mallet follows a finger, and how it is lifted again, bouncing off by so much for how fast the finger went. */
private const val FOLLOWS = 3_000f
private const val LIFTS = 120f
private const val BOUNCES = 0.0006f

/** How long the mark of the mallet lasts, and then how long it fades. */
private const val LASTS = 0.7f
private const val FADES = 0.9f

/** How long a finger takes to show how to pick a block and swing, over and over until its player has, how far it goes, and the middle of the block it picks. */
private const val LESSON = 2_600
private const val STROKE = 280f
private val Example = Aloft(4.5f, 1.5f, 0f)

internal val IceTrayBoard = Whole(IceView.HIGH / IceView.WIDE) { pile, ui, touches, modifier -> Iced(pile, ui, touches, modifier) }

/** The mallet over a point of the ice, so far [down] from where it starts, but no farther away than it is still seen. */
private fun over(point: Aloft, down: Float = 0f) = Aloft(point.x, minOf(point.y, FARTHEST), point.z + LOW + (MALLET_HIGH - LOW) * (1 - down))

/** Where the mallet is on its way to, and whether a finger has it, by way of where it [lands] if it has come down more than so many [times], for a finger that went so [fast]. */
private class Goal(val at: Aloft, val isHeld: Boolean, val times: Int, val lands: Aloft, val fast: Int)

/** Where a finger has the mallet, until it has come down more than so many [times]. */
private class Taken(val at: Aloft, val times: Int)

/** A finger that taps a [block] or, once it [isPicked], shows how to swing onto it, so far [through] it: it swings, rests there, and is gone while the mallet is lifted for the next. */
private class Lesson(private val block: Floe, private val isPicked: Boolean, private val through: State<Float>) {
    val down get() = if (!isPicked) 0f else through.value.let { if (it < 0.7f) ((it - 0.35f) / 0.12f).coerceIn(0f, 1f).let { way -> way * way } else 1 - ((it - 0.7f) / 0.2f).coerceIn(0f, 1f) }
    val shown get() = through.value.let { minOf((it - 0.15f) / 0.1f, (0.7f - it) / 0.08f).coerceIn(0f, 1f) }
    val finger get() = iceSeen(block.top) - Offset(0f, if (isPicked) STROKE * (1 - down) else 0f)
}

/** The mallet as it is seen, by where its [foot] is, and the [mark] it last left on the ice, which is plain while [fresh]. It has been seen to come down so many [times]. */
private class Arm(private var times: Int) {
    var foot by mutableStateOf(Away)
        private set
    var mark by mutableStateOf(Offset.Zero)
        private set
    var fresh by mutableFloatStateOf(0f)
        private set
    private var speed = Aloft(0f, 0f, 0f)
    private var setOut: Aloft? = null
    private var since = 0f

    fun isAt(goal: Goal) = foot == goal.at && goal.times <= times && fresh == 0f

    /** So many [seconds] on: a strike comes down faster and faster, and bounces off as hard as it came, and otherwise it goes as a spring that never swings past has it. */
    fun move(goal: Goal, seconds: Float) {
        since += seconds
        fresh = (fresh - seconds / FADES).coerceAtLeast(0f)

        if (goal.times > times) {
            val from = setOut ?: foot.also {
                setOut = it
                since = 0f
            }
            val by = minOf(since * 1000 / IceTray.SWING, 1f)
            foot = between(from, goal.lands, by * by)
            if (by < 1) return

            speed = Aloft(0f, 0f, goal.fast * BOUNCES)
            mark = Offset(foot.x, foot.y)
            fresh = 1 + LASTS / FADES
        }
        times = goal.times
        setOut = null

        val left = foot - goal.at
        if (left dot left < 0.00003f && speed dot speed < 0.003f) {
            foot = goal.at
            speed = Aloft(0f, 0f, 0f)
            return
        }
        val quick = sqrt(if (goal.isHeld) FOLLOWS else LIFTS)
        val push = speed + left * quick
        val fades = exp(-quick * seconds)
        foot = goal.at + (left + push * seconds) * fades
        speed = (speed - push * (quick * seconds)) * fades
    }
}

/** The mallet on its way to wherever its [goal] is. */
@Composable
private fun rememberArm(goal: () -> Goal): Arm {
    val aim by rememberUpdatedState(goal)
    val arm = remember { Arm(goal().times) }

    LaunchedEffect(arm) {
        while (true) {
            snapshotFlow { arm.isAt(aim()) }.first { !it }
            var now = withFrameNanos { it }
            while (!arm.isAt(aim())) {
                val then = now
                now = withFrameNanos { it }
                arm.move(aim(), (now - then) / 1e9f)
            }
        }
    }
    return arm
}

/** Where a finger came down and where it ended, how fast it had swung, which is not at all for one that tapped, and whether it stopped after a swing before it was lifted. */
private class Stroke(val from: Offset, val to: Offset, val fast: Float, val isStopped: Boolean)

/** The fastest a finger went lately along its [trail], as of a moment. */
private fun swung(trail: List<Pair<Long, Offset>>, now: Long): Offset =
    trail.indices.filter { now - trail[it].first < RECENT }.map { flicked(trail.take(it + 1)) }.maxByOrNull { it.getDistance() } ?: Offset.Zero

private fun hasStopped(trail: List<Pair<Long, Offset>>, now: Long): Boolean {
    val (_, end) = trail.last()
    val (since) = trail.takeLastWhile { (_, at) -> (at - end).getDistance() < SHAKES }.first()

    return now - since >= STOPPED
}

/**
 * Follows a finger that swings the mallet, in the units of the picture, which lies in [box]: [onMove] has where it is and how fast it swings. Its stroke,
 * once it is lifted or stops, whichever comes first, or null if it was taken away. One that goes up the screen may be drawing back, so only lifting it ends that.
 */
private suspend fun AwaitPointerEventScope.swing(down: PointerInputChange, box: Rect, onMove: (Offset, Float) -> Unit): Stroke? {
    fun at(change: PointerInputChange) = change.uptimeMillis to (change.position - box.topLeft) * (IceView.WIDE / box.width)
    val trail = mutableListOf(at(down))
    val (_, start) = trail.first()
    var now = down.uptimeMillis
    var hasMoved = false
    var isStopped = false

    while (true) {
        // A finger that lies still may tell of nothing
        val event = withTimeoutOrNull(SILENT) { awaitPointerEvent() }
        val change = event?.changes?.firstOrNull { it.id == down.id }
        if (event != null && change == null) continue
        // As when the system takes it for a gesture of its own
        if (change?.isConsumed == true) return null

        now = change?.uptimeMillis ?: (now + SILENT)
        change?.consume()
        change?.let { trail += at(it) }
        // All but the last of what is long past
        trail.subList(0, trail.indexOfLast { now - it.first > 2 * RECENT }.coerceAtLeast(0)).clear()
        val (_, end) = trail.last()
        // A finger that only rolls as it taps has swung nothing, however fast
        hasMoved = hasMoved || (end - start).getDistance() > viewConfiguration.touchSlop * IceView.WIDE / box.width
        val speed = if (hasMoved) swung(trail, now) else Offset.Zero
        val fast = speed.getDistance()
        val isStill = hasMoved && hasStopped(trail, now)
        // As it stops, the swing that brought it there is still recent
        isStopped = isStill && (isStopped || fast >= SWINGS)

        if (change?.pressed == false || fast >= HALTS && speed.y > -abs(speed.x) && isStill) return Stroke(start, end, fast, isStopped)
        onMove(end, fast)
    }
}

/**
 * The frame with its ice as the [newest][TableUi.newest] snapshot has it. Whoever is to strike has the mallet over the ice, high up, until a finger takes
 * it, from anywhere above the frame too: it comes down as that swings, whichever way, since a phone between players is swiped from every side, and strikes
 * where the finger ends, as hard as it went at its fastest. That is always on the block with the rings on it, near its edge if the finger ends beyond, and
 * only a tap picks another, for its player alone. A swing that strikes nothing says why.
 */
@Composable
private fun Iced(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val tray = pile.pieces.firstOrNull() as? IceTray ?: return
    val blocks = pile.pieces.drop(1).filterIsInstance<IceBlock>().map { it.floe() }
    val lying = gliding(blocks) { from, to, by -> if (from.size == to.size) from.zip(to) { was, now -> was.toward(now, by) } else to }
    val (seat, strikes) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.strikes.filter(offer::isLive).takeIf { it.isNotEmpty() }?.let { seat to it } } ?: (null to emptyList())

    var picked by remember(strikes.map { it.position }) { mutableStateOf<Int?>(null) }
    var held by remember { mutableStateOf<Taken?>(null) }
    val isHeld by remember { derivedStateOf { held != null } }
    var hasSwung by remember { mutableStateOf(false) }
    val aimed = picked ?: tray.target

    val example = if (hasSwung || isHeld || strikes.isEmpty()) null else aimed ?: strikes.minBy { blocks[it.position - 1].far(Example) }.position
    val lesson = example?.let { Lesson(blocks[it - 1], isPicked = aimed != null, rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(LESSON, easing = LinearEasing)))) }
    val arm = rememberArm {
        val taken = held?.takeIf { it.times == tray.strikes }?.at ?: lesson?.run { over(iceSeenAt(finger, blocks).second, down) }
        val hung = aimed?.let { over(blocks[it - 1].top) } ?: if (strikes.isEmpty()) Away else over(Example)
        val struck = Aloft(tray.x.toFloat(), tray.y.toFloat(), 0f) * (1f / IceTray.BLOCK)
        val under = blocks.firstOrNull { !it.isOut && it.far(struck) < it.half }

        Goal(taken ?: hung, isHeld = taken != null, tray.strikes, struck.copy(z = under?.top?.z ?: 0f), tray.fast)
    }

    val scope = rememberCoroutineScope()
    val drawn = LocalFlight.current.drawn
    val resources = LocalResources.current
    val onMove by rememberUpdatedState { at: Offset, swing: Float ->
        // No higher than the picture, past which it would be far off to the side
        held = if (strikes.isEmpty()) null else Taken(over(iceSeenAt(at.copy(y = maxOf(at.y, 0f)), blocks).second, minOf(swing / DOWNRIGHT, 1f)), tray.strikes)
    }
    val onEnd by rememberUpdatedState { stroke: Stroke ->
        val (on, point) = iceSeenAt(stroke.to, blocks)
        val swing = stroke.fast
        val strike = strikes.firstOrNull { it.position == aimed }?.takeIf { blocks[it.position - 1].far(point) < REACH }
        fun onTray(far: Float) = (far * IceTray.BLOCK).roundToInt().coerceIn(0, IceTray.ACROSS * IceTray.BLOCK)

        // Over the rings, or where the finger ended while there are none
        fun tell(@StringRes words: Int) {
            val box = drawn.piles[pile.id]?.box ?: return
            val over = aimed?.let { blocks[it - 1] }?.run { iceSeen(top + Aloft(0f, half, 0f)) } ?: stroke.to

            drawn.why = Why(Rect(box.topLeft + over * (box.width / IceView.WIDE), Size.Zero), resources.getString(words))
        }

        when {
            seat == null -> Unit
            // A finger may roll as it taps, but not off its block
            swing < SWINGS && on != null && on == iceSeenAt(stroke.from, blocks).first -> picked = strikes.firstOrNull { it.position == on }?.position ?: picked
            swing < SWINGS && (stroke.to - stroke.from).getDistance() < SWEEP -> Unit
            aimed == null -> {
                // Shown again that it has to pick one first
                hasSwung = false
                tell(R.string.table_swing_unpicked)
            }
            swing < SWINGS -> tell(if (stroke.isStopped) R.string.table_swing_stopped else R.string.table_swing_slow)
            strike == null -> tell(R.string.table_swing_wide)
            else -> {
                val low = Taken(over(point, down = 1f), tray.strikes)

                hasSwung = true
                held = low
                scope.launch {
                    delay(WAITS)
                    if (held === low) held = null
                }
                touches.onMove(seat, strike.copy(x = onTray(point.x), y = onTray(point.y), fast = swing.roundToInt().coerceAtMost(Flick.FASTEST)))
            }
        }
    }

    val seen by rememberUpdatedState {
        IceScene(
            lying(),
            aimed,
            arm.foot.takeIf { it != Away },
            Aloft(arm.mark.x, arm.mark.y, minOf(arm.fresh, 1f)),
            lesson?.finger ?: Offset.Zero,
            lesson?.shown ?: 0f,
        )
    }
    val scene = remember { derivedStateOf { seen() } }
    Box(
        modifier
            .testTag(pileTag(pile.id))
            .drawnAs(pile.id)
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .iced(scene),
    )

    DisposableEffect(drawn, pile.id) {
        drawn.onStray = stray@{ down ->
            val box = drawn.piles[pile.id]?.box?.translate(-drawn.corner) ?: return@stray
            if (down.position.x !in box.left..box.right || down.position.y > box.bottom) return@stray

            val ended = try {
                swing(down, box) { at, fast -> onMove(at, fast) }
            } finally {
                held = null
            }

            if (ended != null) onEnd(ended)
        }
        onDispose { drawn.onStray = null }
    }
}

/** Draws what [scene] has, in all its detail once that no longer changes. */
@Composable
private fun Modifier.iced(scene: State<IceScene>): Modifier {
    val picture = rememberTracedPicture(IceTray.shader)
    val isStill by settled { scene.value }

    return drawBehind {
        val seen = scene.value
        picture.draw(this, seen, isStill, units = IceView.WIDE) { show(seen) }
    }
}
