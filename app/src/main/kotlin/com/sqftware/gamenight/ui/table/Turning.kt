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

/** How far a piece goes aside that cannot be turned any further, for how wide it is, and how many swings it makes, either way in turn. */
private const val ASIDE = 0.12f
private const val SWINGS = 6

/** How much larger a piece looks, halfway over, for being picked up to be turned. */
private const val PICKED_UP = 0.25f

/** A piece being turned over where it lies, which showed [was] until now, [after] so many milliseconds, or that only shakes where it [isStuck]. */
class Turning(private val was: Piece, private val after: Int, private val isStuck: Boolean = false) {
    private val part = Animatable(0f)

    /** Whether its other side is up by now. */
    val isOver by derivedStateOf { part.value >= 0.5f }

    val isDone by derivedStateOf { part.value >= 1f }

    /** Which side of a [piece] is up. */
    fun faceOf(piece: Piece?): Piece? = if (isOver) piece else was

    suspend fun turn() = part.animateTo(1f, tween(TURNING_MILLIS, delayMillis = after))

    val motion = if (isStuck) Modifier.graphicsLayer { translationX = shook(part.value, SWINGS) * ASIDE * size.width } else Modifier.graphicsLayer {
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
