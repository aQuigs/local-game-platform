package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.DefaultCameraDistance
import androidx.compose.ui.graphics.graphicsLayer
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TURNING_MILLIS = 400

/** How far a piece goes aside that cannot be turned any further, for how wide it is, and how many swings it makes, either way in turn. */
private const val ASIDE = 0.12f
private const val SWINGS = 6

/** How much larger a piece looks, halfway over, for being picked up to be turned. */
private const val PICKED_UP = 0.25f

/** How far off a piece is seen from as it turns, in widths of it, unless it is smaller than most: any nearer, a large one would stretch off the screen. */
private const val SEEN_FROM = 5

/** What the distance of a camera is counted in, in pixels. */
private const val CAMERA_UNIT = 72

/** What a ball is between two of its sides. */
private val Between = Color(0xFF1F1F22)

/** A piece being turned over where it lies, which showed [was] until now, [after] so many milliseconds, or that only shakes where it [isStuck]. One that [comesLit] is lit once its other side is up. */
class Turning(val was: Piece, private val after: Int, private val isStuck: Boolean = false, private val comesLit: Boolean = false) {
    private val part = Animatable(0f)

    /** Whether its other side is up by now. */
    val isOver by derivedStateOf { part.value >= 0.5f }

    val isDone by derivedStateOf { part.value >= 1f }

    /** Which side of a [piece] is up. */
    fun faceOf(piece: Piece?): Piece? = if (isOver) piece else was

    /** Of a ball: what was up rolls to one edge of it and out of sight, and what is up now comes after it from the other. The rest of it is seen between the two. */
    fun rolling(isComing: Boolean): Modifier = Modifier.clip(CircleShape).drawBehind { if (isComing) drawCircle(Between, size.minDimension * 0.45f) }.graphicsLayer {
        val angle = (part.value - if (isComing) 1 else 0) * PI.toFloat() / 2

        translationX = sin(angle) * size.width / 2
        scaleX = cos(angle)
    }

    /** Why to look at it so far, if it is to be looked at for [now]. */
    fun glowOf(now: Glow?): Glow? = now.takeIf { !comesLit || isOver }

    suspend fun turn() = part.animateTo(1f, tween(TURNING_MILLIS, delayMillis = after))

    val motion = if (isStuck) Modifier.graphicsLayer { translationX = shook(part.value, SWINGS) * ASIDE * size.width } else Modifier.graphicsLayer {
        // From halfway it comes up from the other edge, so that its face is never seen mirrored
        rotationY = (if (part.value < 0.5f) part.value else part.value - 1) * 180
        scaleX = 1 + PICKED_UP * sin(PI.toFloat() * part.value)
        scaleY = scaleX
        cameraDistance = maxOf(DefaultCameraDistance, size.width * SEEN_FROM / CAMERA_UNIT)
    }
}

@Composable
fun rememberTurning(pile: PileView, position: Int): Turning? {
    // Kept with the flight, since a phone that is turned draws the same pieces anew
    val flight = LocalFlight.current
    val place = PiecePlace(pile.id, position)
    val turning = flight.turnings[place] ?: flight.lit[place] ?: return null
    LaunchedEffect(turning) { turning.turn() }

    return turning
}
