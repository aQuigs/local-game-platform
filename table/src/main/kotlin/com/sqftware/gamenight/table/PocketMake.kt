package com.sqftware.gamenight.table

import kotlin.math.pow
import kotlin.math.roundToInt

/** How much red, green and blue light something sends back, from 0 to 1, as a shader takes it, and not as a screen has it. */
private class Tint(val red: Double, val green: Double, val blue: Double, val isMetal: Boolean = false) {
    val written get() = "vec3($red, $green, $blue)"
    val painted get() = "vec4($red, $green, $blue, ${if (isMetal) 1.0 else 0.0})"
    val shown get() = listOf(red, green, blue).fold(0) { all, light -> all * 256 + (light.pow(1 / 2.2) * 255).roundToInt() }
}

/** What the rings slide on. */
private enum class Surface { HARD_BOARD, WOOD, MARBLE, PAINT }

/**
 * How a [PocketBoard] is made: what its rings slide on, [from] one color to another, with its lines in an [ink], the grain of its [frame] from dark to light, the bottom of its
 * pockets, [cup], and what the [cue] ring and those of each team are painted, which have to be told apart and stand out.
 */
enum class PocketMake(
    private val surface: Surface, private val from: Tint, private val to: Tint, private val ink: Tint, private val frame: Pair<Tint, Tint>, private val cup: Tint, private val cue: Tint, private val first: Tint, private val second: Tint,
) {
    CLASSIC(
        Surface.HARD_BOARD, Tint(0.62, 0.300, 0.040), Tint(0.74, 0.410, 0.072), Tint(0.0, 0.100, 0.085), Tint(0.36, 0.180, 0.050) to Tint(0.52, 0.290, 0.100), Tint(0.21, 0.102, 0.031),
        Tint(1.0, 0.70, 0.020), Tint(0.80, 0.020, 0.016), Tint(0.006, 0.270, 0.190),
    ),
    ;

    /** What the cue ring and those of a [team] are painted, as a screen has it, 0xRRGGBB. */
    val cueColor: Int get() = cue.shown

    fun colorOf(team: Int): Int = (if (team == 0) first else second).shown

    /** What draws a board made so on either screen, in what the shaders of a browser and of Android have in common. */
    val shader: String by lazy {
        val kinds = Surface.entries.joinToString("") { "const float $it = ${it.ordinal}.0;\n" } + "const float MADE = $surface;\n"
        val colors = mapOf("SURFACE_DARK" to from, "SURFACE_LIGHT" to to, "INK" to ink, "FRAME_DARK" to frame.first, "FRAME_LIGHT" to frame.second, "CUP" to cup)
        val paints = mapOf("CUE_DYE" to cue, "FIRST_DYE" to first, "SECOND_DYE" to second)

        PocketBoard.sizes + kinds + colors.entries.joinToString("") { (name, dye) -> "const vec3 $name = ${dye.written};\n" } + paints.entries.joinToString("") { (name, dye) -> "const vec4 $name = ${dye.painted};\n" } +
            listOf("traced", "pocketboard").joinToString("\n") { resource("board/$it.glsl").readText() }
    }
}
