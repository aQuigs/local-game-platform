package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Gravity
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import com.sqftware.gamenight.ui.pieces.put
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Of maze.webp, as tools/labyrinth.html draws it: so many pixels to the millimeter, and so many of frame on every side of the playing area
private const val PER_MM = 4f
private const val FRAME = 56f
private const val WIDE = Maze.WIDE * PER_MM + 2 * FRAME
private const val HIGH = Maze.HIGH * PER_MM + 2 * FRAME
private const val ASPECT = HIGH / WIDE

/** Of each picture on mazeballs.webp, around the ball, in millimeters. */
private const val BALL = 24f

/**
 * How much of the width a line of caption under a board takes: how far its ball has got, and under a small one in two lines, for where it is
 * narrow, or whose it is and then that.
 */
private const val LINE = 0.05f

/** How far a full tilt leans one's own board, in degrees, as the page's maze.js has it, which is far enough to see and too little to hide any of it. */
private const val LEAN = 8f

/** How far from its middle a finger tilts the board fully, of the picture's size: three quarters of half the playing area, as in maze.js. */
private val Reach = Offset(Maze.WIDE * PER_MM / WIDE, Maze.HIGH * PER_MM / HIGH) * (0.75f / 2)

/** How far the phone is tilted for a full tilt of the board, in radians: 20 degrees, as far as a wrist turns with the screen still in sight. */
private const val STEEPEST = 0.35f

/**
 * A tilt is sent as it is first offered and once either way of it has changed by more than this, at most once in so many milliseconds, which is as
 * often as the host rolls the balls, and as it stays the same so many times more, so long apart, for one lost on the way, as in maze.js.
 */
private const val STEP = 40
private const val EVERY = 50L
private const val AGAIN = 2
private const val RESEND = 1000L

private val LEVEL = 0 to 0

private val boards = PictureSheet(R.drawable.maze)
private val balls = PictureSheet(R.drawable.mazeballs, columns = 2)

/** Which way is up from this phone, where it can tell, to tilt a board by. */
val LocalGravity = staticCompositionLocalOf<Gravity?> { null }

/**
 * Every seat's board in a maze game, of which there are [count]: one's own large under a row of the others, small, each at most a third of
 * the width and in turn from one's own, as the names over them are, or for one with no seat here, all alike in rows, as the page's maze.js has them.
 */
internal fun mazes(count: Int, hasOwn: Boolean): Whole {
    val across = if (hasOwn) maxOf(count - 1, 3) else if (count > 4) 3 else if (count > 1) 2 else 1
    val small = ASPECT / across + 2 * LINE
    val aspect = if (!hasOwn) (count + across - 1) / across * small else ASPECT + LINE + if (count > 1) small else 0f

    return Whole(aspect) { _, ui, touches, modifier -> Mazes(ui, touches, across, modifier) }
}

@Composable
private fun Mazes(ui: TableUi, touches: Touches, across: Int, modifier: Modifier) = BoxWithConstraints(modifier) {
    val near = ui.seats.firstOrNull { it.here }
    val here = near?.seat
    val inTurn = (near?.let(ui.seats::inTurnFrom) ?: ui.seats).map { it.seat }
    val piles = ui.view.piles.filter { it.kind == PieceKind.MAZE }.sortedBy { inTurn.indexOf(it.id.seat) }.map { it.latest(ui.newest) }
    val own = piles.firstOrNull { it.id.seat == here }
    val small = (maxWidth - Gap * (across - 1)) / across

    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
        for (row in piles.filter { it != own }.chunked(across)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap, Alignment.CenterHorizontally)) {
                for (pile in row) {
                    Column(Modifier.width(small)) {
                        Board(pile, Modifier.fillMaxWidth().aspectRatio(1 / ASPECT))
                        // Whose it is only to one with no seat, as for everyone else the names over the boards already tell
                        val whose = ui.seats.firstOrNull { it.seat == pile.id.seat }?.name.takeIf { own == null }
                        Text(listOfNotNull(whose, pile.label.shown()).joinToString("\n"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.pileName, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (own != null && here != null) Own(own, touches.offers[here]?.run { tilt?.takeIf(::isLive) }) { touches.onMove(here, it) }
    }
}

/** One's own board over how far its ball has got, which leans as its player tilts their phone or, on one that cannot tell how it is held, presses and holds the board where it is to go down. */
@Composable
private fun Own(pile: PileView, tilt: Move.Tilt?, onTilt: (Move.Tilt) -> Unit) {
    val up = LocalGravity.current?.up
    // Afresh each round, which a finger still down or the last of a phone's tilt would otherwise carry over
    val wanted = remember(tilt != null) { MutableStateFlow(LEVEL) }
    val tilting by rememberUpdatedState(onTilt)
    // At once, by its player's own hand, while only the host can say where the ball rolls
    val leaning by wanted.collectAsState()
    val (aside, ahead) = leaning.toList().map { animateFloatAsState(it * LEAN / Move.Tilt.MOST, tween(EVERY.toInt()), label = "lean") }

    if (tilt != null) {
        // However the phone is held as the round starts is level
        if (up != null) {
            LaunchedEffect(up) {
                var level: Level? = null
                up.collect { now -> wanted.value = (level ?: Level(now).also { level = it }).tilt(now) }
            }
        }

        LaunchedEffect(tilt) {
            var sent: Pair<Int, Int>? = null
            var again = 0

            while (true) {
                val last = sent
                val changed = wanted.filter { isNew(it, last) }
                val new = if (again > 0) withTimeoutOrNull(RESEND - EVERY) { changed.first() } else changed.first()
                val send = new ?: checkNotNull(last)

                tilting(tilt.copy(aside = send.first, ahead = send.second))
                again = if (new != null) AGAIN else again - 1
                sent = send
                delay(EVERY)
            }
        }
    }

    val pressing = if (tilt == null || up != null) Modifier else Modifier.pointerInput(wanted) {
        awaitEachGesture {
            wanted.value = toward(awaitFirstDown().position, size.toSize())
            do {
                val pressed = awaitPointerEvent().changes.firstOrNull { it.pressed }
                pressed?.let { wanted.value = toward(it.position, size.toSize()) }
            } while (pressed != null)
            wanted.value = LEVEL
        }
    }

    Board(
        pile,
        Modifier
            .fillMaxWidth(0.94f)
            .aspectRatio(1 / ASPECT)
            .systemGestureExclusion()
            .then(pressing)
            .graphicsLayer {
                rotationX = ahead.value
                rotationY = aside.value
                cameraDistance = 12 * density
            },
    )
    Text(pile.label.shown(), style = MaterialTheme.typography.pileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Whether a tilt has changed enough since the one last [sent] to be sent: by more than [STEP] either way, or back to level however little, as it is let go. */
private fun isNew(want: Pair<Int, Int>, sent: Pair<Int, Int>?): Boolean {
    val moved = sent?.let { maxOf(abs(want.first - it.first), abs(want.second - it.second)) } ?: return true

    return moved > STEP || want == LEVEL && moved > 0
}

/** A board from straight above, with its ball gliding from where it last was. */
@Composable
private fun Board(pile: PileView, modifier: Modifier) {
    val maze = pile.pieces.firstOrNull() as? Maze ?: return
    val now = gliding(maze, between = ::between)
    val ball = balls.read(LocalResources.current)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .pictured(boards)
            .graphicsLayer {}
            .drawBehind {
                val at = now()
                val middle = Offset(FRAME + at.x * PER_MM / 10, HIGH - FRAME - at.y * PER_MM / 10) * (size.width / WIDE)

                put(balls, ball, Rect(middle, BALL * PER_MM / 2 * size.width / WIDE), column = if (at.hole == null) 0 else 1)
            },
    )
}

/** So much of a full tilt either way, as a [Move.Tilt] has it. */
private fun share(of: Float): Int = (of * Move.Tilt.MOST).roundToInt().coerceIn(-Move.Tilt.MOST, Move.Tilt.MOST)

/** The tilt that a finger pressed [at] a board so large asks for, toward it. */
private fun toward(at: Offset, size: Size): Pair<Int, Int> = share((at.x / size.width - 0.5f) / Reach.x) to share((0.5f - at.y / size.height) / Reach.y)

/** Where a finger presses a board so large to make [tilt], as [toward] has it. */
internal fun pressedFor(tilt: Move.Tilt, size: Size): Offset = size.center + Offset(tilt.aside * Reach.x * size.width, -tilt.ahead * Reach.y * size.height) / Move.Tilt.MOST.toFloat()

private fun between(from: Maze, to: Maze, by: Float): Maze =
    if (from.hole != to.hole || from.round != to.round) to
    else to.copy(x = lerp(from.x, to.x, by), y = lerp(from.y, to.y, by))

/** How far a phone is tilted each way from how it was held as [level], as a [Move.Tilt] has it. */
private class Level(level: Gravity.Up) {
    private val up = level.unit()

    // The screen's right and top, laid level
    private val right = (Gravity.Up(1f, 0f, 0f) - up * up.x).unit()
    private val away = up cross right

    /** Down to the right, then away, as far as [STEEPEST] each way. */
    fun tilt(now: Gravity.Up): Pair<Int, Int> {
        val up = now.unit()
        fun down(toward: Gravity.Up) = share(asin(-(up dot toward).coerceIn(-1f, 1f)) / STEEPEST)

        return down(right) to down(away)
    }

    private infix fun Gravity.Up.dot(other: Gravity.Up) = x * other.x + y * other.y + z * other.z

    private infix fun Gravity.Up.cross(other: Gravity.Up) = Gravity.Up(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

    private operator fun Gravity.Up.minus(other: Gravity.Up) = Gravity.Up(x - other.x, y - other.y, z - other.z)

    private operator fun Gravity.Up.times(by: Float) = Gravity.Up(x * by, y * by, z * by)

    private fun Gravity.Up.unit() = this * (1 / sqrt(this dot this))
}
