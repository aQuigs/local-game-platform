package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** How long the first die of a roll takes to come to rest. */
private const val TUMBLE_MILLIS = 500

/** How far it turns, in degrees, how high it bounces, for its height, how often, and in how many steps. */
private const val TURN = 540f
private const val BOUNCE = 0.6f
private const val BOUNCES = 2.5
private const val STEPS = 10

/** The way of a rolled die to rest, of which so much is [left], from 1 to 0. */
class Tumble(turn: Float) {
    val left = Animatable(1f)

    /** Which step of it the die is at, down to none once it is at rest. */
    val step by derivedStateOf { (left.value * STEPS).toInt() }

    val motion = Modifier.graphicsLayer {
        rotationZ = turn * left.value
        translationY = -size.height * BOUNCE * left.value * abs(cos((1 - left.value) * BOUNCES * PI)).toFloat()
    }
}

/** How a die seen once it has been rolled tumbles, every other one the other way and each a little after the last. A pig turns in its pictures. */
@Composable
fun rememberTumble(pile: PileView, position: Int): Tumble? {
    val flight = LocalFlight.current
    val place = PiecePlace(pile.id, position)
    if (place !in flight.rolled || pile.pieces[position] == null) return null

    // Kept with the roll, since a phone that is turned draws the same dice anew
    val tumble = flight.tumbles.getOrPut(place) { Tumble(if (pile.kind == PieceKind.PIG) 0f else if (position % 2 == 0) TURN else -TURN) }
    LaunchedEffect(tumble) { tumble.left.animateTo(0f, tween(TUMBLE_MILLIS + TUMBLE_MILLIS / 5 * position, easing = LinearOutSlowInEasing)) }

    return tumble
}
