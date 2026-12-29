package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dartboard
import com.sqftware.gamenight.table.FingerSpot
import com.sqftware.gamenight.table.FingerSpots
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.now
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.paint
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.hypot

private const val WIDE = FingerSpots.WIDE.toFloat()
private const val HIGH = FingerSpots.HIGH.toFloat()

/** How large a dart and a finger are, how far from the top of a picture its fingertip is, and how much larger a dart is as it is thrown, as in fingerspots.js. */
private val DartSize = Size(130f, 260f)
private val FingerSize = Size(230f, 460f)
private const val TIP = 100f
private const val CLOSER = 2.6f

/** For how many milliseconds a screen has the spots go on without hearing of it from the host, as in fingerspots.js. */
private const val RUNS_ON = 2_000L

private val dartboards = PictureSheet(R.drawable.dartboard)
private val darts = PictureSheet(R.drawable.dartandfinger, columns = 2)

internal val FingerSpotsBoard = Whole(aspect = HIGH / WIDE) { pile, ui, touches, modifier -> Spotted(pile.latest(ui.newest), ui, touches, modifier) }

/**
 * Spots to keep a finger on, and a dartboard under them if that is what they are on. The one of whoever plays here is the nearer of two. What moves is moved by this screen alone:
 * the spots by how long they have been held, which is never less than the host has said, and a dart from when it is seen thrown.
 */
@Composable
private fun Spotted(pile: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val spots = pile.pieces.firstNotNullOfOrNull { it as? FingerSpots } ?: return
    val board = pile.pieces.firstNotNullOfOrNull { it as? Dartboard }
    val own = spots.spots.indexOfFirst { spot -> ui.seats.any { it.here && it.seat == spot.seat } }
    val seat = spots.spots.getOrNull(own)?.seat
    val isHolding = ui.newest?.value?.hold != null

    val told = (spots.seconds ?: 0) * 1000L
    var held by remember { mutableLongStateOf(told) }
    var frame by remember { mutableStateOf<Long?>(null) }
    var flown by remember(board?.flies) { mutableFloatStateOf(0f) }
    /** Where a spot is on this screen, whose own is at the foot. */
    fun at(index: Int) = spots.at(index, held).let { (x, y, radius) -> if (own == 1) Triple(WIDE - x.toFloat(), WIDE - y.toFloat(), radius.toFloat()) else Triple(x.toFloat(), y.toFloat(), radius.toFloat()) }

    val kept = remember(pile.id, own) { FingerKept(pile.id, own) }
    var finger by remember(kept) { mutableStateOf(Offset.Zero) }
    var due by remember(kept) { mutableStateOf<Long?>(null) }
    fun isOn(finger: Offset, slack: Float) = at(own).let { (x, y, radius) -> hypot(finger.x - x, finger.y - y) <= radius + slack }
    val settle by rememberUpdatedState {
        if (seat != null) {
            if (kept.pointer != null && !isOn(finger, FingerSpots.SLACK.toFloat())) kept.letGo()
            kept.move(spots.spots[own].isDown, ui.live[seat].orEmpty(), now(), isHolding)?.let { touches.onMove(seat, it) }
            due = kept.due
        }
    }
    LaunchedEffect(spots, ui.live, isHolding) { settle() }
    OnceDue(due, settle)
    LaunchedEffect(spots.seconds, isHolding) {
        if (spots.seconds == null) held = 0
        if (spots.seconds != null && !isHolding && !ui.isExample) {
            // From the last frame before the host's word came, or it would lose one each time
            while (held < told + RUNS_ON) {
                withFrameMillis {
                    held = (held + it - (frame ?: it)).coerceIn(told, told + RUNS_ON)
                    frame = it
                }
                settle()
            }
        }
        frame = null
    }
    LaunchedEffect(board?.flies, isHolding) {
        val flight = board?.flies?.takeUnless { isHolding || ui.isExample } ?: return@LaunchedEffect
        val from = withFrameMillis { it }

        while (flown < 1) withFrameMillis { flown = ((it - from).toFloat() / flight.millis).coerceAtMost(1f) }
    }

    val resources = LocalResources.current
    val boardPicture = board?.let { dartboards.read(resources) }
    val dartPicture = darts.read(resources)

    Box(modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }) {
        if (board == null) {
            spots.seconds?.let { Text("$it", Modifier.align(Alignment.Center).alpha(0.35f), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black) }
            spots.spots.forEachIndexed { index, spot ->
                val isNear = if (own == 1) index == 1 else index == 0

                Text(ui.seats.firstOrNull { it.seat == spot.seat }?.name.orEmpty().shown(), Modifier.align(if (isNear) Alignment.BottomCenter else Alignment.TopCenter).padding(4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            }
        }
        Canvas(
            Modifier.fillMaxSize().systemGestureExclusion().pointerInput(kept) {
                awaitPointerEventScope {
                    while (true) {
                        for (change in awaitPointerEvent().changes) {
                            val place = change.position * (WIDE / size.width)
                            val id = change.id.value

                            when {
                                change.changedToDown() -> {
                                    if (kept.pointer == null) finger = place
                                    if (seat != null) kept.down(id, isOn(place, 0f))
                                }
                                // The system takes it with that already heard
                                !change.pressed -> kept.letGo(id, isTaken = change.isConsumed)
                                id == kept.pointer -> finger = place
                            }
                            change.consume()
                        }
                        settle()
                    }
                }
            },
        ) {
            inPicture(Rect(0f, 0f, WIDE, HIGH)) {
                if (boardPicture != null) put(dartboards, boardPicture, Rect(0f, 0f, WIDE, WIDE))
                board?.stuck?.forEach { dart -> dart(dartPicture, Offset(dart.x.toFloat(), dart.y.toFloat()), dart.turn.toFloat()) }
                spots.spots.forEachIndexed { index, spot ->
                    val (x, y, radius) = at(index)

                    spot(spot, Offset(x, y), radius)
                    if (spot.isDown || index == own && kept.pointer != null) put(darts, dartPicture, Rect(Offset(x - FingerSize.width / 2, y - TIP), FingerSize), column = 1)
                }
                board?.flies?.let { flight ->
                    val from = Offset(flight.from.toFloat(), HIGH + DartSize.height)
                    val middle = Offset(WIDE / 2, WIDE / 2)
                    val way = middle - from

                    dart(dartPicture, from + way * flown, way.clockwise, CLOSER + (1 - CLOSER) * flown)
                }
            }
        }
    }
}

/** A dart with its point at [tip], leaning so far clockwise. */
private fun DrawScope.dart(picture: ImageBitmap, tip: Offset, turn: Float, larger: Float = 1f) =
    rotate(turn, tip) { put(darts, picture, Rect(Offset(tip.x - DartSize.width * larger / 2, tip.y), DartSize * larger)) }

/** A disc of its color, with room around it to roll off, or on something printed only a ring around where the finger goes. */
private fun DrawScope.spot(spot: FingerSpot, middle: Offset, radius: Float) {
    val color = spot.dye?.paint

    if (color == null) {
        if (!spot.isDown) drawCircle(Color.White.copy(alpha = 0.8f), radius, middle, style = Stroke(9f))
        return
    }

    drawCircle(color.copy(alpha = 0.3f), radius + FingerSpots.SLACK.toFloat(), middle)
    drawCircle(Brush.radialGradient(0f to Color.White, 0.4f to color, 1f to color, center = middle - Offset(radius, radius) * 0.3f, radius = radius * 1.5f), radius, middle)
    drawCircle(Color.Black.copy(alpha = 0.35f), radius, middle, style = Stroke(6f))
}
