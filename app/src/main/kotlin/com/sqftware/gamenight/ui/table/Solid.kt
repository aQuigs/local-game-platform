package com.sqftware.gamenight.ui.table

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private val WHITE = floatArrayOf(1f, 1f, 1f)
private val CLEAR = FloatArray(4)

/** A floor that only shows the shadows on it. */
internal const val FELT = "FELT"

/** A color as light has it, not a screen. */
internal fun linear(color: Int) = FloatArray(3) { ((color shr (16 - 8 * it) and 255) / 255f).pow(2.2f) }

/** Where a part is that is told by a point of it, is leaned to the left there, tipped away and then turned [yaw] counterclockwise as seen from above, and is so [large]: column by column, to the right, up and near. */
internal fun Pose.placed(yaw: Float = 0f, large: Float = 1f): FloatArray {
    val (ct, st) = cos(tip) to -sin(tip)
    val (cl, sl) = cos(lean) to sin(lean)
    val (cy, sy) = cos(yaw) to sin(yaw)
    fun way(a: Float, b: Float, c: Float) = floatArrayOf((cy * a + sy * c) * large, b * large, (cy * c - sy * a) * large, 0f)

    return way(cl, ct * sl, st * sl) + way(-sl, ct * cl, st * cl) + way(0f, -st, ct) + floatArrayOf(at.x, at.z, -at.y, 1f)
}

/** A [part] with where it is [placed][place], what [tint] it has if its color is not its own, and what it is all drawn [over] in, as red, green, blue and how much of it, if nothing of its own is to be seen. */
internal class Thing(val part: String, val place: FloatArray, val tint: FloatArray = WHITE, val over: FloatArray = CLEAR)

/** What a [camera] sees of some [things]. Those [before] everything else are in front of that wherever they are, and in no shadow. */
internal class SolidSight(val camera: CourtCamera, val things: List<Thing>, val before: List<Thing>)
