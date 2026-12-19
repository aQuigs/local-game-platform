package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.pow

/** How long a board takes to go from one look at it to another. */
internal const val ZOOM_MILLIS = 400

/** How much of a board is in sight: all of it so many times as large, from a [corner] so far into it, in parts of all of it. */
internal data class Look(val scale: Float, val corner: Offset) {
    /** Where a [point] that is seen so on a [board] is once all of that is seen. */
    fun whole(point: Offset, board: Rect) = board.topLeft + (point - board.topLeft) / scale + Offset(corner.x * board.width, corner.y * board.height)

    /** As it is once fingers about [middle] have moved so far [by], and as many times farther [apart], in parts of what is in sight, as near as [most] at the most. */
    fun moved(middle: Offset, by: Offset, apart: Float, most: Float, filled: Size): Look {
        val near = (scale * apart).coerceIn(1f, most)

        return Look(near, corner + middle / scale - (middle + by) / near).within(filled)
    }

    /** With nothing in sight past a board that fills so much of what is in sight, [filled], in the middle of it, or all of it in the middle where it is narrower than what is in sight. */
    fun within(filled: Size): Look {
        fun Float.within(board: Float): Float {
            val (first, last) = (1 - board) / 2 to (1 + board) / 2 - 1 / scale

            return if (last < first) (first + last) / 2 else coerceIn(first, last)
        }

        return copy(corner = Offset(corner.x.within(filled.width), corner.y.within(filled.height)))
    }

    companion object {
        val Whole = Look(1f, Offset.Zero)
    }
}

/**
 * How a board is seen on its way from one [Look] to another, as a camera zooms: about the one point that stays where it is, as many times larger or smaller with each step,
 * or sliding if it stays as large. It is laid out as it is to be, and only drawn so.
 */
internal class Zoom(look: Look) {
    private var from = look
    private var to = look
    private var way by mutableFloatStateOf(1f)
    var isOn by mutableStateOf(false)
        private set

    /** What a hand holds in sight while it moves the board about. */
    var held: Look? by mutableStateOf(null)

    /** How many times as large as it is laid out it is seen, and how far that is moved, in parts of what is in sight. */
    private fun seen(): Pair<Float, Offset> {
        held?.let { return it.scale / to.scale to (to.corner - it.corner) * it.scale }
        val grown = from.scale / to.scale
        val by = (to.corner - from.corner) * from.scale
        if (abs(grown - 1) < 0.001f) return 1f to by * (1 - way)
        val now = grown.pow(1 - way)

        return now to by / (1 - grown) * (1 - now)
    }

    /** What is in sight now. */
    val now: Look get() {
        val (scale, by) = seen()

        return Look(scale * to.scale, to.corner - by / (scale * to.scale))
    }

    /** Sets off for [look] from where it is seen now, unless a hand left it there. */
    fun aim(look: Look) = apply {
        if (look == to) return@apply

        Snapshot.withoutReadObservation {
            from = now
            to = look
            isOn = look != held
            way = if (isOn) 0f else 1f
            held = null
        }
    }

    suspend fun run() {
        if (!isOn) return

        animate(way, 1f, animationSpec = tween(ZOOM_MILLIS, easing = InAndOut)) { value, _ -> way = value }
        isOn = false
    }

    val layer = Modifier.graphicsLayer {
        val (scale, by) = seen()

        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = scale
        scaleY = scale
        translationX = by.x * size.width
        translationY = by.y * size.height
    }
}

@Composable
internal fun rememberZoom(look: Look): Zoom {
    val zoom = remember { Zoom(look) }

    remember(look) { zoom.aim(look) }
    LaunchedEffect(look) { zoom.run() }

    return zoom
}

/**
 * Lets a finger move a board about what is in sight of it, and two [zoom] in and out about where they are, as near as [most] at the most and
 * within a board that fills so much of what is in sight, [filled], which holds what they see until they [letGo] of it. A piece that one finger drags is not moved so.
 */
@Composable
internal fun Modifier.movedByHand(zoom: Zoom, most: Float, filled: Size, letGo: (Look) -> Unit): Modifier {
    val closest by rememberUpdatedState(most)
    val board by rememberUpdatedState(filled)
    val ending by rememberUpdatedState(letGo)

    return pointerInput(Unit) {
        fun Offset.inSight() = Offset(x / size.width, y / size.height)

        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var look: Look? = null
            var slid = Offset.Zero

            do {
                // Taken before what is under the fingers sees it, once they move the board or a second lands, so that nothing there is touched or dragged meanwhile
                var event = awaitPointerEvent(PointerEventPass.Initial)
                if (look == null && event.changes.count { it.pressed } > 1) look = zoom.now
                if (look == null) {
                    event = awaitPointerEvent()
                    if (event.changes.any { it.isConsumed }) break
                    slid += event.calculatePan()
                    if (slid.getDistance() > viewConfiguration.touchSlop) look = zoom.now
                }

                if (look != null) {
                    val middle = event.calculateCentroid(useCurrent = false)
                    if (middle.isSpecified) look = look.moved(middle.inSight(), event.calculatePan().inSight(), event.calculateZoom(), closest, board).also { zoom.held = it }
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
            look?.let(ending)
        }
    }
}
