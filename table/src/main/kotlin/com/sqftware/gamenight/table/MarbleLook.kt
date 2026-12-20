package com.sqftware.gamenight.table

/**
 * How a marble of glass looks, however it is turned: swirls of its [inks] on opaque [glass], or in clear glass of that tint, the vanes of a cat's eye, of the
 * first with a streak of the second. Colors are given as 0xRRGGBB, and kept as [shader] takes them: red, green and blue, each from 0 to 1.
 */
class MarbleLook(glass: Int, first: Int, second: Int, third: Int = first, val isClear: Boolean = false) {
    val glass: List<Float> = rgb(glass)
    val inks: List<Float> = listOf(first, second, third).flatMap(::rgb)

    companion object {
        /** What draws one on either screen, in what the shaders of a browser and of Android have in common. */
        val shader: String by lazy { resource("board/marble.glsl").readText() }

        private fun rgb(color: Int) = listOf(16, 8, 0).map { (color shr it and 0xFF) / 255f }
    }
}
