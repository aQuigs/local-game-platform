package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull

/** How long the first die of a roll takes to come to rest. */
private const val TUMBLE_MILLIS = 500

/** So many dice land one after another, and any more along with the last of them, or dozens would keep their player waiting. */
private const val MOST_IN_TURN = 8

/** How far it turns, in degrees, how high it bounces, for its height, how often, and in how many steps. */
private const val TURN = 540f
private const val BOUNCE = 0.6f
private const val BOUNCES = 2.5
private const val STEPS = 10

/** The way of a rolled die to rest in so many [millis], of which so much is [left], from 1 to 0. */
class Tumble(val millis: Int, turn: Float = 0f, bounce: Float = BOUNCE) {
    val left = Animatable(1f)

    /** Which step of it the die is at, down to none once it is at rest. */
    val step by derivedStateOf { (left.value * STEPS).toInt() }

    val motion = Modifier.graphicsLayer {
        rotationZ = turn * left.value
        translationY = -size.height * bounce * left.value * abs(cos((1 - left.value) * BOUNCES * PI)).toFloat()
    }
}

/** Waits for what has just been shown to set off: it is drawn once as it lies, however long that takes, and moves from the frame after. Out of sight nothing is drawn, so only for so long. */
internal suspend fun awaitMotion() {
    withTimeoutOrNull(3.seconds) { repeat(2) { withFrameNanos {} } }
}

/** How a die seen once it has been rolled tumbles, every other one the other way and each a little after the last. */
@Composable
fun rememberTumble(pile: PileView, position: Int): Tumble? {
    val flight = LocalFlight.current
    val place = PiecePlace(pile.id, position)
    val piece = pile.pieces[position]
    if (place !in flight.rolled || piece == null) return null

    // Kept with the roll, since a phone that is turned draws the same dice anew, and by the piece, since a cell may once more draw what lay there before
    val tumble = flight.tumbles.getOrPut(place to piece) {
        val millis = TUMBLE_MILLIS + TUMBLE_MILLIS / 5 * minOf(position, MOST_IN_TURN - 1)

        Tumble(millis, if (position % 2 == 0) TURN else -TURN)
    }
    LaunchedEffect(tumble) {
        tumble.left.animateTo(0f, tween((tumble.millis * tumble.left.value).toInt(), easing = LinearOutSlowInEasing))
    }

    return tumble
}
