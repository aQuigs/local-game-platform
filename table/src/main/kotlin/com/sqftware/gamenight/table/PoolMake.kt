package com.sqftware.gamenight.table

/** How much red, green and blue light something sends back, from 0 to 1, as a shader takes it, and not as a screen has it. */
private class Dye(val red: Double, val green: Double, val blue: Double) {
    val written get() = "vec3($red, $green, $blue)"
}

private val Pearl = Dye(0.72, 0.71, 0.66)
private val Ebony = Dye(0.020, 0.018, 0.016)

/** What rails are made of, by the [dark] and the [light] of its grain. */
private enum class Rails(val dark: Dye, val light: Dye) {
    MAHOGANY(Dye(0.060, 0.014, 0.006), Dye(0.165, 0.050, 0.018)),
    WALNUT(Dye(0.050, 0.024, 0.011), Dye(0.140, 0.075, 0.035)),
    DRIFTWOOD(Dye(0.260, 0.170, 0.095), Dye(0.480, 0.360, 0.230)),
    BLACK(Dye(0.012, 0.011, 0.011), Dye(0.032, 0.030, 0.030)),
    WHITE(Dye(0.560, 0.550, 0.530), Dye(0.640, 0.630, 0.610)),
    SNOWY(Dye(0.480, 0.560, 0.610), Dye(0.760, 0.820, 0.860)),
}

/** How a pool table is made: what its bed and its cushions are dyed, of what its [rails] are, and the [sights] let into them, which have to stand out, after real ones. */
enum class PoolMake(private val felt: Dye, private val rails: Rails, private val sights: Dye = Pearl, private val bed: List<String> = listOf("poolplain", "poolcloth")) {
    CLASSIC(Dye(0.006, 0.155, 0.070), Rails.MAHOGANY),
    BLUE(Dye(0.010, 0.130, 0.330), Rails.BLACK),
    BURGUNDY(Dye(0.105, 0.006, 0.016), Rails.WALNUT),
    TEAL(Dye(0.004, 0.120, 0.145), Rails.WHITE, Ebony),
    LAGOON(Dye(0.004, 0.100, 0.160), Rails.DRIFTWOOD, bed = listOf("poolwater", "poolcloth")),
    LIGHTS(Dye(0.006, 0.013, 0.048), Rails.BLACK, Dye(0.30, 0.90, 0.60), bed = listOf("poollights", "poolcloth")),
    ICE(Dye(0.260, 0.460, 0.550), Rails.SNOWY, Ebony, bed = listOf("poolice", "poolcloth")),
    GLASS(Dye(0.012, 0.012, 0.013), Rails.WHITE, Ebony, bed = listOf("poolglass")),
    ;

    /** What draws a table made so on either screen, in what the shaders of a browser and of Android have in common. Each has its own, as Android takes none that is too long. */
    val shader: String by lazy {
        val colors = mapOf("FELT" to felt, "RAIL_DARK" to rails.dark, "RAIL_LIGHT" to rails.light, "SIGHTS" to sights)

        PoolTable.sizes + colors.entries.joinToString("") { (name, dye) -> "const vec3 $name = ${dye.written};\n" } +
            (listOf("traced", "pool") + bed + "pooltable").joinToString("\n") { resource("board/$it.glsl").readText() }
    }
}
