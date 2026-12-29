package com.sqftware.gamenight.table

/** How the marbles at a table are made: those of each game as it is sold, or of every game alike, each in its own color still. */
enum class MarbleMake { CLASSIC, CATS_EYE, SWIRL, SOLID }

/**
 * How a marble of glass looks, however it is turned: swirls of its [inks] on opaque [glass], or in clear glass of that tint, the vanes of a cat's eye, of the
 * first with a streak of the second. Colors are kept as [shader] takes them: red, green and blue, each from 0 to 1.
 */
class MarbleLook private constructor(val glass: List<Float>, private val colors: List<List<Float>>, val isClear: Boolean) {
    /** With each color given as 0xRRGGBB. */
    constructor(glass: Int, first: Int, second: Int, third: Int = first, isClear: Boolean = false) : this(rgb(glass), listOf(first, second, third).map(::rgb), isClear)

    val inks: List<Float> = colors.flatten()

    /** This marble of another [make], in the color it is told by. An opaque one is a swirl already. */
    fun made(make: MarbleMake): MarbleLook {
        val color = if (isClear) colors.first() else glass

        return when (make) {
            MarbleMake.CLASSIC -> this
            MarbleMake.CATS_EYE -> MarbleLook(color.toward(PALE, 0.15f), listOf(color.toward(BLACK, 0.2f), color.toward(WHITE, 0.15f), color), isClear = true)
            MarbleMake.SWIRL -> if (!isClear) this else MarbleLook(color, listOf(color.toward(WHITE, 0.75f), color.toward(WHITE, 0.75f), color.toward(BLACK, 0.4f)), isClear = false)
            MarbleMake.SOLID -> MarbleLook(color, List(3) { color }, isClear = false)
        }
    }

    companion object {
        /** What draws one on either screen, in what the shaders of a browser and of Android have in common. */
        val shader: String by lazy { resource("board/marble.glsl").decodeToString() }

        private val WHITE = rgb(0xFFFFFF)
        private val BLACK = rgb(0x000000)

        /** Of clear glass itself. */
        private val PALE = rgb(0xB8CCC4)

        private fun rgb(color: Int) = listOf(16, 8, 0).map { (color shr it and 0xFF) / 255f }

        private fun List<Float>.toward(other: List<Float>, part: Float) = zip(other) { from, to -> from + (to - from) * part }
    }
}
