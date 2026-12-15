package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.PopDie
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// All of this is in `props.js` too, and `tools/popparade.html` draws the pictures. Lengths are for the width of the bubble

/** How much of its time the die takes to come to lie still, and how often it hops until then. */
private const val LANDS = 0.8f
private const val HOPS = 3

/** How far from the middle the die sets off, how many degrees around it the die goes, how high it hops and how much larger it then looks. */
private const val OUT = 0.2f
private const val AROUND = 516f
private const val HIGH = 0.08f
private const val NEARER = 0.35f

/** How much smaller the bubble is as it is pressed, before it springs back. */
private const val PRESSED = 0.08f

/** How wide a picture of the die is, and how many there are across, of each face as it can lie and then of it in the air. */
private const val WIDE = 28 / 52f
private const val ACROSS = 6
private const val IN_AIR = 12

private val Dice = PictureSheet(R.drawable.popdie, columns = ACROSS, rows = ACROSS)
private val Dome = PictureSheet(R.drawable.popdome)

/** A [die] with so much of the time [left], from 1 to 0, that it takes to come to rest. */
@Composable
internal fun PopDieFace(die: PopDie, left: () -> Float, modifier: Modifier) {
    val (dice, dome) = listOf(Dice, Dome).map { it.read(LocalResources.current) }

    // A layer of its own, or the whole board would be drawn again with each frame
    Canvas(modifier.graphicsLayer {}) {
        val done = 1 - left()
        val ahead = (1 - done / LANDS).coerceAtLeast(0f)
        val hop = abs(sin(HOPS * PI * ahead)).toFloat() * ahead
        val at = Offset(die.x / 100f, die.y / 100f) * (1 - ahead * ahead) + around(Offset.Zero, OUT * ahead * ahead, AROUND * ahead) - Offset(0f, HIGH * hop)

        val picture = if (ahead > 0) Die.faces.count() * PopDie.WAYS + ((1 - ahead) * IN_AIR).toInt() else (die.face - 1) * PopDie.WAYS + die.turn

        put(Dice, dice, Rect(center + at * size.width, size.width * WIDE / 2 * (1 + NEARER * hop)), picture % ACROSS, picture / ACROSS)
        scale(1 - PRESSED * exp(-7 * done) * cos(16 * done)) { with(Dome) { draw(dome, 0) } }
    }
}
