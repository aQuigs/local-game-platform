package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Sleeper
import com.sqftware.gamenight.table.Sleeper.Rest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// All of this is in `props.js` too. Places are in shares of the bed as he sleeps in it
private val Whole = Rect(0f, 0f, 1f, 1f)
private val Button = Rect(0.0127f, 0.307f, 0.0745f, 0.4037f)

/** With him up, the bed is seen from nearer by. */
private val Up = Rect(-0.139f, -0.332f, 1.148f, 1.017f)

/** How much lower he starts than he sits, how much of the button goes down, and how far the bed shakes with it, in degrees. */
private const val CROUCH = 0.4f
private const val DIP = 0.55f
private const val SHAKE = 0.7f

/** Around the bed and the clock, clockwise from the post at its head, with the clock's button before the last. */
internal val BedOutline = GenericShape { size, _ ->
    val corners = listOf(
        0.39f to 0f, 0.43f to 0f, 0.44f to 0.16f, 0.76f to 0.41f, 0.94f to 0.53f, 0.96f to 0.5f, 1f to 0.5f, 1f to 0.56f, 0.94f to 0.68f, 0.77f to 0.83f, 0.73f to 0.94f, 0.69f to 1f, 0.65f to 1f,
        0.62f to 0.94f, 0.27f to 0.6f, 0.16f to 0.59f, 0.1f to 0.63f, 0.04f to 0.61f, 0f to 0.57f, 0f to 0.39f, 0.02f to 0.32f, 0.05f to 0.32f, 0.09f to 0.35f, 0.09f to 0.23f, 0.14f to 0.23f, 0.25f to 0.1f, 0.38f to 0.07f,
    )

    corners.forEachIndexed { index, (across, down) -> if (index == 0) moveTo(across * size.width, down * size.height) else lineTo(across * size.width, down * size.height) }
    close()
}

private val Asleep = PictureSheet(R.drawable.sleeper)
private val Awake = PictureSheet(R.drawable.sleeperup)
private val Pressed = PictureSheet(R.drawable.sleeperbutton)

/** A [sleeper] with so much of the time [left], from 1 to 0, that he takes to come to rest. */
@Composable
internal fun SleeperFace(sleeper: Sleeper, left: () -> Float, modifier: Modifier) {
    val (asleep, awake, button) = listOf(Asleep, Awake, Pressed).map { it.read(LocalResources.current) }

    Canvas(modifier) {
        val done = 1 - left()
        val isPressed = sleeper.rest == Rest.STIRRED

        when {
            // Past where he sits, and back
            sleeper.rest == Rest.AWAKE -> draw(awake, Up, tall = 1 - CROUCH * exp(-4 * done) * cos(10 * done))
            sleeper.rest == Rest.ASLEEP && done < 1 -> draw(awake, Up, tall = 1 - CROUCH * done * done)
            else -> rotate(if (isPressed) SHAKE * sin(2 * PI * done).toFloat() else 0f) {
                draw(asleep, Whole)
                draw(button, Button, tall = if (isPressed) 1 - DIP * sin(PI * done).toFloat() else 1f)
            }
        }
    }
}

/** With its foot where that is, however [tall] it is for how tall it should be. */
private fun DrawScope.draw(picture: ImageBitmap, at: Rect, tall: Float = 1f) {
    val corner = Offset(at.left * size.width, (at.bottom - at.height * tall) * size.height)

    drawImage(picture, dstOffset = corner.round(), dstSize = Size(at.width * size.width, at.height * tall * size.height).roundToIntSize(), filterQuality = FilterQuality.Medium)
}
