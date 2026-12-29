package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.pow
import kotlin.math.roundToInt

/** How much red, green and blue light something sends back, from 0 to 1, as a shader takes it, and not as a screen has it, and whether it shines as metal does. */
internal class Pigment(private val red: Double, private val green: Double, private val blue: Double, private val isMetal: Boolean = false) {
    val written get() = "vec3($red, $green, $blue)"

    /** With 1 last for metal. */
    val painted get() = "vec4($red, $green, $blue, ${if (isMetal) 1.0 else 0.0})"

    /** As a screen has it, 0xRRGGBB. */
    val shown get() = listOf(red, green, blue).fold(0) { all, light -> all * 256 + (pow(light, 1 / 2.2) * 255).roundToInt() }
}
