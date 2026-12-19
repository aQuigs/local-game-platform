package com.sqftware.gamenight.ui.table

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import kotlin.math.hypot
import kotlinx.coroutines.delay

// All as in the page's mat.js, and the pictures as tools/twister.html draws them

/** The vinyl, its dots as on the real mat and the spinner, and the rings around the dots each seat holds, in seat order. */
private val Vinyl = Color(0xFFFBFBF8)
private val Paints = mapOf(Dye.RED to Color(0xFFD9252B), Dye.BLUE to Color(0xFF1F62C9), Dye.YELLOW to Color(0xFFF6CF12), Dye.GREEN to Color(0xFF1F9A48))
private val Rings = listOf(Color(0xFF1B1B1B), Color(0xFF7A3FB5))

/** How much of its cell a dot fills across, and how much further a finger may roll before it has left the dot. */
private const val DOT = 0.8f
private const val SLACK = 1.35f

/** How far and how long the arrow turns on a spin, as any spinner's does, and how it slows. */
private const val SPIN = 1440f
private const val SPINNING = 1200
private val Slowing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

private val hands = PictureSheet(R.drawable.twisterhands, columns = 4)
private val spinners = PictureSheet(R.drawable.twisterspinner)
private val arrows = PictureSheet(R.drawable.twisterarrow)

/**
 * A mat. On a phone that plays every seat it is the mat itself, lying between its players, whose fingers on its dots are their moves; on any other
 * it is the spinner, for the player whose hands are on the mat to read the call from.
 */
internal val MatBoard = Whole(aspect = 2.2f, isAsWide = true) { pile, ui, touches, modifier ->
    val mat = pile.latest(ui.newest).pieces.firstOrNull() as? Mat ?: return@Whole
    val names = ui.seats.map { it.name.shown() }
    val turned = rememberSpin(pile.rolls.firstOrNull() ?: 0, mat.degrees)

    if (ui.seats.isNotEmpty() && ui.seats.all { it.here }) {
        Held(pile, mat, names, turned, ui, touches, modifier)
    } else {
        Spun(pile, mat, names, turned, modifier)
    }
}

/** Where the arrow is now, in degrees clockwise from straight up, and whether it is still on its way to where the newest spin left it. */
private class Turned(val degrees: () -> Float, val isSpinning: () -> Boolean)

@Composable
private fun rememberSpin(spins: Int, degrees: Int): Turned {
    val target = spins * SPIN + degrees
    val angle = remember { Animatable(target) }

    LaunchedEffect(target) { angle.animateTo(target, tween(SPINNING, easing = Slowing)) }

    return remember { Turned({ angle.value }, { angle.isRunning }) }
}

/** The mat, with the logo and the call at each end, facing the seat at that end: the first at the foot, and the other upside down at the head. */
@Composable
private fun Held(pile: PileView, mat: Mat, names: List<String>, turned: Turned, ui: TableUi, touches: Touches, modifier: Modifier) {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        // Lying flat, a bump would turn the mat out from under every finger
        val was = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (was != null) activity.requestedOrientation = was }
    }

    var size by remember { mutableStateOf(IntSize.Zero) }
    val grips = remember(size) { Grips(pile.id, DotsOf(size)) }
    val settle by rememberUpdatedState {
        for ((seat, move) in grips.moves(mat, ui.moves, ui.live, now())) touches.onMove(seat, move)
    }
    LaunchedEffect(mat, ui.moves, ui.live) { settle() }
    LaunchedEffect(grips) {
        // A finger given time to come back has it only so long
        while (true) {
            delay(TICK_MILLIS)
            settle()
        }
    }

    Column(modifier.background(Vinyl).testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }) {
        // On this phone the call stands once its finger can be put down, which is when a pointer that comes down counts for it
        val isCalled = ui.moves[mat.turn].orEmpty().any { it is Move.Touch && it.isDown }
        End(mat, names, turned, isCalled, ui, Modifier.rotate(180f))
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))
                .onSizeChanged { size = it }
                .pointerInput(grips) {
                    awaitPointerEventScope {
                        while (true) {
                            val changes = awaitPointerEvent().changes
                            val time = now()
                            for (change in changes) {
                                when {
                                    change.changedToDown() -> grips.down(change.id.value, change.position, time)
                                    change.pressed -> grips.moved(change.id.value, change.position)
                                }
                            }
                            grips.up(changes.filter { it.changedToUp() }.map { it.id.value }, time)
                            changes.forEach { it.consume() }
                            settle()
                        }
                    }
                },
        ) {
            val cell = DotsOf(IntSize(size.width.toInt(), size.height.toInt()))
            for (spot in 0 until Mat.DOTS) {
                val center = cell.center(spot)
                drawCircle(Paints.getValue(Mat.colorOf(spot)), cell.radius, center)
                mat.held[spot]?.let { drawCircle(Rings[it.seat.index], cell.radius * 1.12f, center, style = Stroke(cell.radius * 0.12f)) }
            }
        }
        End(mat, names, turned, isCalled, ui, Modifier)
    }
}

/** The logo, and what the spinner says: the call while it stands, with how long is left, and whose spin it is until then. */
@Composable
private fun End(mat: Mat, names: List<String>, turned: Turned, isCalled: Boolean, ui: TableUi, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(96.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.twisterlogo), contentDescription = null, Modifier.width(132.dp))
        Spacer(Modifier.weight(1f))
        Call(mat, names, turned, isCalled, ui.timer.takeIf { isCalled }, Modifier.height(80.dp))
    }
}

/** The spinner's call, once its arrow is still: whose spin, the hand with the finger in red, the finger and the color, beside a small spinner. */
@Composable
private fun Call(mat: Mat, names: List<String>, turned: Turned, isCalled: Boolean, timer: Timer?, modifier: Modifier) {
    Row(modifier.background(Color.White, RoundedCornerShape(14.dp)).padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        SpinnerFace(turned, Modifier.size(56.dp))
        if (!isCalled) {
            Text(stringResource(R.string.table_spin, names.getOrElse(mat.turn.index) { "" }), color = Color.Black, style = MaterialTheme.typography.titleMedium)
        } else {
            Box(Modifier.size(44.dp, 53.dp).pictured(hands, mat.call.finger.ordinal))
            Column {
                Text(names.getOrElse(mat.turn.index) { "" }, color = Color.DarkGray, style = MaterialTheme.typography.labelMedium)
                Text(mat.call.finger.name, color = Color.Black, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).background(Paints.getValue(mat.call.dye), CircleShape))
                    Text(" ${mat.call.dye.name}", color = Color.Black, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            timer?.let { Clock(it, Modifier.size(28.dp)) }
        }
    }
}

/** How much of [timer] is left, as a ring that empties. */
@Composable
private fun Clock(timer: Timer, modifier: Modifier) {
    var left by remember(timer) { mutableStateOf(1f) }
    LaunchedEffect(timer) {
        while (left > 0f) {
            left = (-timer.end.elapsedNow() / timer.lasts).toFloat().coerceIn(0f, 1f)
            delay(TICK_MILLIS)
        }
    }

    Canvas(modifier) {
        drawCircle(Color.LightGray, style = Stroke(size.minDimension * 0.14f))
        drawArc(Color.Black, -90f, 360f * left, useCenter = false, style = Stroke(size.minDimension * 0.14f))
    }
}

@Composable
private fun SpinnerFace(turned: Turned, modifier: Modifier) {
    Box(modifier.pictured(spinners)) {
        Box(Modifier.fillMaxSize().rotate(turned.degrees()).pictured(arrows))
    }
}

/** The spinner as large as there is room for, whose spin it is and then its call, and the mat small below, for who holds which dot. */
@Composable
private fun Spun(pile: PileView, mat: Mat, names: List<String>, turned: Turned, modifier: Modifier) {
    BoxWithConstraints(modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight * 0.5f)

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.table_spin, names.getOrElse(mat.turn.index) { "" }), style = MaterialTheme.typography.titleMedium)
            SpinnerFace(turned, Modifier.size(side))
            Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!turned.isSpinning()) {
                    Text(mat.call.finger.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                    Box(Modifier.padding(start = 16.dp, end = 8.dp).size(28.dp).background(Paints.getValue(mat.call.dye), CircleShape))
                    Text(mat.call.dye.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                }
            }
            SmallMat(mat, Modifier.width(side * 0.45f).aspectRatio(Mat.ACROSS / Mat.ROWS.toFloat()))
        }
    }
}

@Composable
private fun SmallMat(mat: Mat, modifier: Modifier) {
    Canvas(modifier.background(Vinyl, RoundedCornerShape(4.dp))) {
        val cell = DotsOf(IntSize(size.width.toInt(), size.height.toInt()))
        for (spot in 0 until Mat.DOTS) {
            val center = cell.center(spot)
            drawCircle(Paints.getValue(Mat.colorOf(spot)), cell.radius, center)
            mat.held[spot]?.let { drawCircle(Rings[it.seat.index], cell.radius * 0.55f, center) }
        }
    }
}

/** The dots of a mat drawn [size], in its rows from the first seat's end at the foot. */
private class DotsOf(private val size: IntSize) : Dots {
    private val across = size.width / Mat.ACROSS.toFloat()
    private val down = size.height / Mat.ROWS.toFloat()
    val radius = minOf(across, down) * DOT / 2

    fun center(spot: Int) = Offset(across * (spot % Mat.ACROSS + 0.5f), size.height - down * (spot / Mat.ACROSS + 0.5f))

    private fun nearest(at: Offset): Int? {
        val column = (at.x / across).toInt()
        val row = ((size.height - at.y) / down).toInt()
        return if (column in 0 until Mat.ACROSS && row in 0 until Mat.ROWS) row * Mat.ACROSS + column else null
    }

    private fun distance(at: Offset, spot: Int) = center(spot).let { hypot(at.x - it.x, at.y - it.y) }

    override fun under(at: Offset) = nearest(at)?.takeIf { distance(at, it) <= radius }

    override fun isOn(at: Offset, spot: Int) = distance(at, spot) <= radius * SLACK
}

private const val TICK_MILLIS = 100L

private fun now() = System.nanoTime() / 1_000_000
