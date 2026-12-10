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
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** How long the first die of a roll takes to come to rest. */
private const val TUMBLE_MILLIS = 500

/** How far it turns, in degrees, how high it bounces, for its height, how often, and how many faces it passes. */
private const val TURN = 540f
private const val BOUNCE = 0.6f
private const val BOUNCES = 2.5
private const val FACES_PASSED = 10

/** The way of a rolled die to rest, of which so much is [left], from 1 to 0. */
class Tumble(turn: Float) {
    val left = Animatable(1f)

    private val passing by derivedStateOf { (left.value * FACES_PASSED).toInt() }

    /** Which of its [faces] a [piece] shows for now: never the same one twice in a row, and its own only in the end. */
    fun faceOf(piece: Piece?, faces: List<Piece>): Piece? {
        if (passing == 0 || piece !in faces || faces.size == 1) return piece

        return faces[(faces.indexOf(piece) + 1 + passing * 2 % (faces.size - 1)) % faces.size]
    }

    val motion = Modifier.graphicsLayer {
        rotationZ = turn * left.value
        translationY = -size.height * BOUNCE * left.value * abs(cos((1 - left.value) * BOUNCES * PI)).toFloat()
    }
}

/** How a die seen once it has been rolled tumbles, every other one the other way and each a little after the last. */
@Composable
fun rememberTumble(pile: PileView, position: Int): Tumble? {
    val flight = LocalFlight.current
    val place = PiecePlace(pile.id, position)
    if (place !in flight.rolled || pile.pieces[position] == null) return null

    // Kept with the roll, since a phone that is turned draws the same dice anew
    val tumble = flight.tumbles.getOrPut(place) { Tumble(if (position % 2 == 0) TURN else -TURN) }
    LaunchedEffect(tumble) { tumble.left.animateTo(0f, tween(TUMBLE_MILLIS + TUMBLE_MILLIS / 5 * position, easing = LinearOutSlowInEasing)) }

    return tumble
}
