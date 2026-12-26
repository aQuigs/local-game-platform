package com.sqftware.gamenight.table

/** What the rings slide on. */
private enum class Surface { HARD_BOARD, WOOD, MARBLE, PAINT }

/**
 * How a [PocketBoard] is made: what its rings slide on, [from] one color to another, with its lines in an [ink], the grain of its [frame] from dark to light, the bottom of its
 * pockets, [cup], and what the [cue] ring and those of each team are painted, which have to be told apart and stand out.
 */
enum class PocketMake(
    private val surface: Surface, private val from: Pigment, private val to: Pigment, private val ink: Pigment, private val frame: Pair<Pigment, Pigment>, private val cup: Pigment, private val cue: Pigment, private val first: Pigment, private val second: Pigment,
) {
    CLASSIC(
        Surface.HARD_BOARD, Pigment(0.62, 0.300, 0.040), Pigment(0.74, 0.410, 0.072), Pigment(0.0, 0.100, 0.085), Pigment(0.36, 0.180, 0.050) to Pigment(0.52, 0.290, 0.100), Pigment(0.21, 0.102, 0.031),
        Pigment(1.0, 0.70, 0.020), Pigment(0.80, 0.020, 0.016), Pigment(0.006, 0.270, 0.190),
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
