package com.sqftware.gamenight.table

/** How much red, green and blue light something sends back, from 0 to 1, as a shader takes it, and not as a screen has it. */
private class Pigment(val red: Double, val green: Double, val blue: Double) {
    val written get() = "vec3($red, $green, $blue)"
}

private val Pearl = Pigment(0.72, 0.71, 0.66)
private val Ebony = Pigment(0.020, 0.018, 0.016)

/** What rails are made of, by the [dark] and the [light] of its grain. */
private enum class Rails(val dark: Pigment, val light: Pigment) {
    MAHOGANY(Pigment(0.060, 0.014, 0.006), Pigment(0.165, 0.050, 0.018)),
    WALNUT(Pigment(0.050, 0.024, 0.011), Pigment(0.140, 0.075, 0.035)),
    DRIFTWOOD(Pigment(0.260, 0.170, 0.095), Pigment(0.480, 0.360, 0.230)),
    BLACK(Pigment(0.012, 0.011, 0.011), Pigment(0.032, 0.030, 0.030)),
    WHITE(Pigment(0.560, 0.550, 0.530), Pigment(0.640, 0.630, 0.610)),
    SNOWY(Pigment(0.480, 0.560, 0.610), Pigment(0.760, 0.820, 0.860)),
}

/**
 * How a pool table is made, after real ones: of what color its [cloth] is and what is printed on it, of what its [rails] are, the [sights] let into them, which have
 * to stand out, and its [bed]. Its [print] and its [bed] are each a file that pooltable.glsl leaves something to.
 */
enum class PoolMake(
    private val cloth: Pigment,
    private val rails: Rails,
    private val sights: Pigment = Pearl,
    private val print: String = "poolplain",
    private val bed: String = "poolcloth",
) {
    CLASSIC(Pigment(0.006, 0.155, 0.070), Rails.MAHOGANY),
    BLUE(Pigment(0.010, 0.130, 0.330), Rails.BLACK),
    BURGUNDY(Pigment(0.105, 0.006, 0.016), Rails.WALNUT),
    TEAL(Pigment(0.004, 0.120, 0.145), Rails.WHITE, Ebony),
    LAGOON(Pigment(0.004, 0.100, 0.160), Rails.DRIFTWOOD, print = "poolwater"),
    LIGHTS(Pigment(0.006, 0.013, 0.048), Rails.BLACK, Pigment(0.30, 0.90, 0.60), print = "poollights"),
    ICE(Pigment(0.260, 0.460, 0.550), Rails.SNOWY, Ebony, print = "poolice"),
    GLASS(Pigment(0.012, 0.012, 0.013), Rails.WHITE, Ebony, bed = "poolglass"),
    ;

    /** What draws a table made so on either screen, in what the shaders of a browser and of Android have in common. Each has its own, as Android takes none that is too long. */
    val shader: String by lazy {
        val colors = mapOf("CLOTH" to cloth, "RAIL_DARK" to rails.dark, "RAIL_LIGHT" to rails.light, "SIGHTS" to sights)

        PoolTable.sizes + colors.entries.joinToString("") { (name, dye) -> "const vec3 $name = ${dye.written};\n" } +
            listOf("traced", "pooltable", print, bed).joinToString("\n") { resource("board/$it.glsl").readText() }
    }
}
