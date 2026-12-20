package com.sqftware.gamenight.ui.table

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.left
import com.sqftware.gamenight.ui.pieces.pictured
import kotlinx.coroutines.delay

// All as in the page's mat.js, and the pictures as tools/twister.html draws them

/** The vinyl, its dots as on the real mat and the spinner, and the rings around the dots each seat holds, in seat order. */
private val Vinyl = Color(0xFFFBFBF8)
private val Paints = mapOf(Dye.RED to Color(0xFFD9252B), Dye.BLUE to Color(0xFF1F62C9), Dye.YELLOW to Color(0xFFF6CF12), Dye.GREEN to Color(0xFF1F9A48))
private val Rings = listOf(Color(0xFF1B1B1B), Color(0xFF7A3FB5))

/** How much of its cell a dot fills across, and how much further a finger may roll before it has left the dot. */
private const val DOT = 0.8f
private const val SLACK = 1.35f

/** How tall each end of the mat is, with the logo and the call. */
internal val MatEnd = 96.dp

private val hands = PictureSheet(R.drawable.twisterhands, columns = 4)
private val spinners = PictureSheet(R.drawable.twisterspinner)
private val arrows = PictureSheet(R.drawable.twisterarrow)

/**
 * A mat. On a phone that plays every seat it is the mat itself, lying between its players, whose fingers on its dots are their moves; on any other
 * it is the spinner, for the player whose hands are on the mat to read the call from.
 */
internal val MatBoard = Whole(aspect = 2.2f, isAsWide = true) { pile, ui, touches, modifier ->
    val mat = pile.latest(ui.newest).pieces.firstOrNull() as? Mat ?: return@Whole
    val spin = Spin(mat, ui.seats.firstOrNull { it.seat == mat.turn }?.name?.shown().orEmpty(), rememberTumble(pile, 0), ui.timer)
    val all = Modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }

    if (ui.seats.isNotEmpty() && ui.seats.all { it.here }) Held(pile, spin, ui, touches, modifier.then(all)) else Spun(spin, modifier.then(all))
}

/** The spinner's [mat], which [whose] spin it is, the arrow's [tumble] to rest, while it has one, and the [timer] of its call, once it stands. */
private class Spin(val mat: Mat, val whose: String, val tumble: Tumble?, val timer: Timer?) {
    // Only then may its finger be put down, which is when a pointer that comes down counts for it
    val isCalled get() = timer != null
}

/** The mat, with the logo and the call at each end, facing the seat at that end: the first at the foot, and the other upside down at the head. */
@Composable
private fun Held(pile: PileView, spin: Spin, ui: TableUi, touches: Touches, modifier: Modifier) {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        // Lying flat, a bump would turn the mat out from under every finger
        val was = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (was != null) activity.requestedOrientation = was }
    }

    var size by remember { mutableStateOf(Size.Zero) }
    val slop = LocalViewConfiguration.current.touchSlop
    val grips = remember { Grips(pile.id, DotsOf { size }, slop) }
    var due by remember { mutableStateOf<Long?>(null) }
    val settle by rememberUpdatedState {
        for ((seat, move) in grips.moves(spin.mat, ui.live, now())) touches.onMove(seat, move)
        due = grips.due
    }
    LaunchedEffect(spin.mat, ui.live) { settle() }
    // A finger given time to come back has it only so long, and one that slid has landed once it stops
    LaunchedEffect(due) {
        val until = due ?: return@LaunchedEffect
        while (now() < until) delay(until - now())
        settle()
    }
    val left by spin.timer.left()

    Column(modifier.background(Vinyl)) {
        End(spin, left, Modifier.rotate(180f))
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))
                .onSizeChanged { size = it.toSize() }
                .pointerInput(grips) {
                    awaitPointerEventScope {
                        while (true) {
                            val changes = awaitPointerEvent().changes
                            val time = now()
                            val lifted = mutableListOf<Long>()
                            for (change in changes) {
                                when {
                                    change.changedToDown() -> grips.down(change.id.value, change.position, time)
                                    change.changedToUp() -> lifted += change.id.value
                                    else -> grips.moved(change.id.value, change.position, time)
                                }
                                change.consume()
                            }
                            grips.up(lifted, time)
                            settle()
                        }
                    }
                },
        ) {
            drawMat(spin.mat) { ring, center, radius -> drawCircle(ring, radius * 1.12f, center, style = Stroke(radius * 0.12f)) }
        }
        End(spin, left, Modifier)
    }
}

/** The logo, and what the spinner says: whose spin it is, until its call can be answered, and then the call, with how much of its time is [left]. */
@Composable
private fun End(spin: Spin, left: Float, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(MatEnd).padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        // The call first: the logo takes what room is left
        Image(painterResource(R.drawable.twisterlogo), contentDescription = null, Modifier.weight(1f, fill = false).widthIn(max = 132.dp).padding(end = 8.dp))
        Row(Modifier.height(80.dp).background(Color.White, RoundedCornerShape(14.dp)).padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            SpinnerFace(spin, Modifier.size(56.dp))
            if (spin.isCalled) {
                Box(Modifier.size(44.dp, 53.dp).pictured(hands, spin.mat.call.finger.ordinal))
                Column {
                    Text(spin.whose, color = Color.DarkGray, style = MaterialTheme.typography.labelMedium)
                    Text(spin.mat.call.finger.name, color = Color.Black, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    DyeWord(spin.mat.call.dye, 14.dp, MaterialTheme.typography.titleMedium.copy(color = Color.Black))
                }
                Canvas(Modifier.size(28.dp)) {
                    drawCircle(Color.LightGray, style = Stroke(size.minDimension * 0.14f))
                    drawArc(Color.Black, -90f, 360f * left, useCenter = false, style = Stroke(size.minDimension * 0.14f))
                }
            } else {
                Text(stringResource(R.string.table_spin, spin.whose), color = Color.Black, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** The color called, as a dot of it beside its name. */
@Composable
private fun DyeWord(dye: Dye, dot: Dp, style: TextStyle) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.padding(end = dot / 2).size(dot).background(Paints.getValue(dye), CircleShape))
    Text(dye.name, style = style, fontWeight = FontWeight.Black)
}

/** The spinner with its arrow where the newest spin left it, turning there as any spinner does. */
@Composable
private fun SpinnerFace(spin: Spin, modifier: Modifier) = Box(modifier.pictured(spinners)) {
    Box(Modifier.fillMaxSize().rotate(spin.mat.degrees.toFloat()).then(spin.tumble?.motion ?: Modifier).pictured(arrows))
}

/** The spinner as large as there is room for, whose spin it is and then its call, and the mat small below, for who holds which dot. */
@Composable
private fun Spun(spin: Spin, modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val side = minOf(maxWidth, maxHeight * 0.5f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Nobody's among the rules
        if (spin.whose.isNotEmpty()) Text(stringResource(R.string.table_spin, spin.whose), style = MaterialTheme.typography.titleMedium)
        SpinnerFace(spin, Modifier.size(side))
        Row(Modifier.height(48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            if (spin.isCalled) {
                Text(spin.mat.call.finger.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                DyeWord(spin.mat.call.dye, 28.dp, MaterialTheme.typography.headlineLarge)
            }
        }
        Canvas(Modifier.width(side * 0.45f).aspectRatio(Mat.ACROSS / Mat.ROWS.toFloat()).background(Vinyl, RoundedCornerShape(4.dp))) {
            drawMat(spin.mat) { ring, center, radius -> drawCircle(ring, radius * 0.55f, center) }
        }
    }
}

/** The dots of [mat], with a [ring] of the color of the seat that holds each one held. */
private fun DrawScope.drawMat(mat: Mat, ring: DrawScope.(Color, Offset, Float) -> Unit) {
    val dots = DotsOf { size }
    for (spot in 0 until Mat.DOTS) {
        drawCircle(Paints.getValue(Mat.colorOf(spot)), dots.radius, dots.center(spot))
        mat.held[spot]?.let { ring(Rings[it.seat.index], dots.center(spot), dots.radius) }
    }
}

/** The dots of a mat drawn as large as [size] says, in its rows from the first seat's end at the foot. */
internal class DotsOf(private val size: () -> Size) : Dots {
    private val cell get() = size().let { Size(it.width / Mat.ACROSS, it.height / Mat.ROWS) }
    val radius get() = cell.minDimension * DOT / 2

    fun center(spot: Int) = cell.let { Offset(it.width * (spot % Mat.ACROSS + 0.5f), size().height - it.height * (spot / Mat.ACROSS + 0.5f)) }

    override fun under(at: Offset) = (0 until Mat.DOTS).firstOrNull { (at - center(it)).getDistance() <= radius }

    override fun isOn(at: Offset, spot: Int) = (at - center(spot)).getDistance() <= radius * SLACK
}

private fun now() = System.nanoTime() / 1_000_000
