package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A long [bed] that disks are slid down, seen from the end they are slid from. All the [disks] of a round are there from its start, in the order they are slid in,
 * and those yet to be wait at its near end, beside it or on it short of where a push starts, but for the [next], if one is to be slid now, which lies where it
 * starts from. While one slides, everyone looks after it, so far [along] the bed, in tenths of a millimeter. Each side has so many points in [scores]. [strikes]
 * counts how often two disks have been heard to hit each other, and [falls] how often one has been heard to land beside the bed.
 */
@Serializable
@SerialName("lane")
data class Lane(val bed: Bed, val disks: List<Disk>, val next: Int? = null, val along: Int = 0, val scores: List<Int> = emptyList(), val strikes: Int = 0, val falls: Int = 0) : Piece {
    /** A disk of a [side], counted from 0, with the middle of its underside so far to the right of the middle of the bed, along it, and up from it, in tenths of a millimeter. */
    @Serializable
    @SerialName("LaneDisk")
    data class Disk(val side: Int, val x: Int, val y: Int, val z: Int = 0, override val turned: List<Int> = Spun.MADE, override val spin: List<Int> = Spun.STILL) : Spun

    /**
     * What disks are slid on, in meters: so [long], and [half] as wide, with a [gutter] around it so [deep], for disks that reach so far from their middle, their
     * [radius], and are so [tall]. A push starts anywhere from so far along it from its near end, its [start], up to its [limit], but no farther than so far [aside]
     * from its middle until it is so far along it as to be [clear] of the disks that wait there. Past either end, it goes on flat for so far [beyond] it, out of
     * play, before the gutter. [under] is the color of it that they mirror.
     */
    @Serializable
    @SerialName("LaneBed")
    enum class Bed(
        val long: Double,
        val half: Double,
        val gutter: Double,
        val deep: Double,
        val radius: Double,
        val tall: Double,
        val limit: Double,
        val start: Double,
        val aside: Double,
        val clear: Double,
        val beyond: Double,
        private val under: List<Double>,
        private val picture: String,
        val sight: Sight,
    ) {
        /** A shuffleboard table 22 feet long, waxed, with a weight of steel, after the Table Shuffleboard Association's rules. */
        TABLE(
            long = 6.299, half = 0.254, gutter = 0.0914, deep = 0.0762, radius = 0.0294, tall = 0.0252, limit = 1.8288, start = 0.0294, aside = 0.2246, clear = 0.0294, beyond = 0.0,
            under = listOf(0.30, 0.22, 0.13), picture = "lanetable",
            sight = Sight(
                aiming = Vantage(-0.42, 0.62, 0.72, 50.0), after = Vantage(-0.9, 0.5, 0.35, 52.0), last = Vantage(-2.2, 2.3, -0.9, 44.0), over = Over(back = 1.86, wide = 0.76),
                follows = Span(1.0, 2.5), nears = Span(2.2, 0.8),
            ),
        ),

        /**
         * A court of painted concrete 39 feet long between its baselines, after the National Shuffleboard Association's rules, with a shooting area past each,
         * a sunken alley beside it, and discs of plastic.
         */
        COURT(
            long = 11.8872, half = 0.9144, gutter = 0.6096, deep = 0.1016, radius = 0.0762, tall = 0.0254, limit = 1.524, start = -0.33, aside = 0.34, clear = 0.42, beyond = 1.9812,
            under = listOf(0.11, 0.22, 0.17), picture = "lanecourt",
            sight = Sight(
                aiming = Vantage(-1.75, 1.62, 1.6, 50.0), after = Vantage(-2.3, 1.5, 0.9, 50.0), last = Vantage(-6.0, 2.5, -1.75, 44.0), over = Over(back = 4.27, wide = 2.13),
                follows = Span(1.6, 3.5), nears = Span(7.2, 4.0),
            ),
        ),
        ;

        /** What draws the whole on either screen, in what the shaders of a browser and of Android have in common. */
        val shader: String by lazy {
            val sizes = mapOf("LONG" to long, "HALF" to half, "GUTTER" to gutter, "DEEP" to deep, "R" to radius, "TALL" to tall, "LIMIT" to limit, "BEYOND" to beyond)

            "const int DISKS = $DISKS;\n" + sizes.entries.joinToString("\n", postfix = "\nconst vec3 UNDER = vec3(${under.joinToString()});\n") { (name, size) -> "const float $name = $size;" } +
                listOf("traced", "lane", picture, "lanetraced").joinToString("\n") { resource("board/$it.glsl").decodeToString() }
        }

        /**
         * Where a push let go [from] so far across the bed and [behind] so far short of its limit starts: so many thousandths of the way from its left side to its
         * right, as far as a disk may lie, and of the way back from the limit to the start.
         */
        fun letGo(from: Int, behind: Int): Vector =
            holding(Vector((half - radius) * (2.0 * from / (Move.Shoot.ALONG - 1) - 1), limit - (limit - start) * behind / (Move.Shoot.ALONG - 1)))

        /** The place nearest [at] that a push may start from, farther aside the farther along it is once it is clear of the disks that wait. */
        fun holding(at: Vector): Vector {
            val along = at.y.coerceIn(start, limit)
            val widest = minOf(half - radius, aside + 2 * maxOf(along - clear, 0.0))

            return Vector(at.x.coerceIn(-widest, widest), along)
        }
    }

    /** A camera over the middle of a bed: so far [back] along it and so far [up], looking [toward] so far along it, with so many degrees seen from top to bottom. */
    @Serializable
    data class Vantage(val back: Double, val up: Double, val toward: Double, val degrees: Double)

    /**
     * How a bed is seen: while someone is [aiming], [after] a disk that slides, from where that is, and at the [last], from the far end of the bed, where it is
     * going. Until then, the far end is also seen from straight [over] it. The camera goes after a disk from where it [follows] it, and to the far end as it
     * [nears] that, counted back from the end.
     */
    @Serializable
    data class Sight(val aiming: Vantage, val after: Vantage, val last: Vantage, val over: Over, val follows: Span, val nears: Span)

    /** The far end of a bed from above, so far [back] from its end, and so [wide]. */
    @Serializable
    data class Over(val back: Double, val wide: Double)

    /** Where along a bed the camera [starts] to go to what it looks at next, and where it [ends] there. */
    @Serializable
    data class Span(val starts: Double, val ends: Double)

    companion object {
        /** The most disks a bed has, as many as its shaders draw. */
        const val DISKS = 16

        /** As many as there are of a meter where a disk lies. */
        const val FINE = 10_000
    }
}
