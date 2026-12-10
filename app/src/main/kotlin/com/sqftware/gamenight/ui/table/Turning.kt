package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileView
import kotlin.math.PI
import kotlin.math.sin

private const val TURNING_MILLIS = 400

/** How much later each in a line is turned than the one before. */
private const val NEXT_MILLIS = 90

/** How much larger a piece looks, halfway over, for being picked up to be turned. */
private const val PICKED_UP = 0.25f

/** A piece being turned over where it lies, which showed [was] until now, once as many as are [ahead] of it have started. */
class Turning(private val was: Piece, private val ahead: Int) {
    private val part = Animatable(0f)

    private val isOver by derivedStateOf { part.value >= 0.5f }

    val isDone by derivedStateOf { part.value >= 1f }

    /** Which side of a [piece] is up. */
    fun faceOf(piece: Piece?): Piece? = if (isOver) piece else was

    suspend fun turn() = part.animateTo(1f, tween(TURNING_MILLIS, delayMillis = ahead * NEXT_MILLIS))

    val motion = Modifier.graphicsLayer {
        // From halfway it comes up from the other edge, so that its face is never seen mirrored
        rotationY = (if (part.value < 0.5f) part.value else part.value - 1) * 180
        scaleX = 1 + PICKED_UP * sin(PI.toFloat() * part.value)
        scaleY = scaleX
    }
}

@Composable
fun rememberTurning(pile: PileView, position: Int): Turning? {
    // Kept with the flight, since a phone that is turned draws the same pieces anew
    val turning = LocalFlight.current.turnings[PiecePlace(pile.id, position)] ?: return null
    LaunchedEffect(turning) { turning.turn() }

    return turning
}
