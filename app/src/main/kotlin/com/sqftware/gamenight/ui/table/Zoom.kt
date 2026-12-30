package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.pow

/** Slower as it sets off and as it gets there. */
private val InAndOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/** How long a board takes to go from one look at it to another. */
internal const val ZOOM_MILLIS = 400

/** How much of a board is in sight: all of it so many times as large, from a [corner] so far into it, in parts of all of it. */
internal data class Look(val scale: Float, val corner: Offset) {
    /** Where a [point] that is seen so on a [board] is once all of that is seen. */
    fun whole(point: Offset, board: Rect) = board.topLeft + (point - board.topLeft) / scale + Offset(corner.x * board.width, corner.y * board.height)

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

    /** How many times as large as it is laid out it is seen, and how far that is moved, in parts of what is in sight. */
    private fun seen(): Pair<Float, Offset> {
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

    /** Sets off for [look] from where it is seen now. */
    fun aim(look: Look) = apply {
        if (look == to) return@apply

        Snapshot.withoutReadObservation {
            from = now
            to = look
            isOn = true
            way = 0f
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
