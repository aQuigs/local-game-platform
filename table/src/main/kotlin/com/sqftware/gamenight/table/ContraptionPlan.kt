package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * How a [Contraption] is drawn and handled, alike in the app and on the page: solid, as its parts are shaped, from wherever it is looked at. A place is so many
 * centimeters to the right, up and near, as in a [Way], and with it goes how a part is turned there, in radians. Parts go by their numbers from 1, and the
 * board is 0. `tools/mousetrap.html` makes its files.
 */
@Serializable
class ContraptionPlan(
    val views: Map<String, View>,
    val loose: Map<LoosePiece, Loose>,
    /** Where a part that a hand never moves is while it waits, of those that a [ChainReaction] tells of. */
    val rests: Map<MovingPart, List<Float>>,
    /** How far a part is always turned, counterclockwise as seen from above. */
    val yaws: Map<Int, Float>,
    val turns: Turns,
    val cage: Cage,
    /** Where up to so many mice stand under the cage, and which way each is turned. */
    val under: List<List<Float>>,
    val above: Above,
    val solid: Solid,
) {
    /**
     * From where something is looked at: which way whoever looks is from the [middle] of what is to be in sight, which is so [wide] and [tall]. One that [follows] a part has its middle
     * so far from that.
     */
    @Serializable
    class View(val middle: List<Float>, val follows: MovingPart? = null, val toward: List<Float>, val wide: Float, val tall: Float)

    /**
     * How a loose piece lies by its [Placement]: [at] where with neither of its numbers, and what each of its numbers does to that; which way it goes for one of either as a finger [drags]
     * it, and how far a finger can take it. In the [hand] it is the part of that number, held by a point that comes to its [home], where it lies as it is [first] put on. By how quickly,
     * how briefly and how far it [sways] once it is let go.
     */
    @Serializable
    class Loose(
        val part: MovingPart, val number: Int, val at: List<Float>, val along: List<Float>, val aside: List<Float>? = null, val drags: List<List<Float>>, val reach: List<List<Float>>,
        val hand: Int, val first: List<Float>, val home: List<Float>, val sways: List<Float>,
    ) {
        /** Where its part is as it lies so, by the two numbers of a [Placement] in whole ones. */
        fun lying(first: Float, second: Float): List<Float> = at.indices.map { at[it] + along[it] * first + (aside?.get(it) ?: 0f) * second }
    }

    /**
     * What the crank turns, and about where. It has an [arm] so long, whose handle goes around so [near], and at last [pulls] the stop sign back so far by a [lever] so long. The rubber band
     * goes from a [hook] so far from what the lever turns about to its [peg].
     */
    @Serializable
    class Turns(
        val CRANK: List<Float>, val GEAR: List<Float>, val FLAT: List<Float>, val BAR: List<Float>,
        val arm: Float, val near: Float, val pulls: Float, val lever: Float, val hook: List<Float>, val peg: List<Float>,
    )

    /** How high the foot of the cage is on its post as it [hangs] and once it is [down], how [tall] it is up to its ring, and how far from one [tooth] of the post to the next. */
    @Serializable
    class Cage(val hangs: Float, val down: Float, val tall: Float, val tooth: Float)

    /** The [parts] from straight above, by their numbers from 1, so many pixels to a centimeter, and those that lie loose where they have [fallen]. */
    @Serializable
    class Above(val fine: Float, val parts: List<Cut>, val fallen: Map<Int, Cut>)

    /** So [high] over the board, with its corner so far from the left and the far edge. */
    @Serializable
    class Cut(val at: List<Float>, val high: Float, val cut: List<Int>)

    /**
     * What there is in the file of [shapes]: so many [corners], with so many [fine] parts to a centimeter, each in one of the [dyes], a color and how what it is on shines, and then the
     * triangles of its [parts]. The [mice] are of these colors.
     */
    @Serializable
    class Solid(val fine: Float, val dyes: List<List<Int>>, val mice: List<Int>, val corners: Int, val parts: Map<String, Part>)

    /** So many of the numbers of the triangles, [from] one of them on, and how large it is around its [middle]. */
    @Serializable
    class Part(val from: Int, val count: Int, val middle: List<Float>, val size: Float)

    companion object {
        /** For the page. */
        val written: String by lazy { resource("board/contraption.json").readText() }

        val drawn: ContraptionPlan by lazy { Json.decodeFromString(written) }

        /** Each corner as four numbers of two bytes, where it is and its dye, and four of one, the way it faces and nothing, and then the triangles, each of three numbers of corners. */
        val shapes: ByteArray get() = resource("board/contraption.bin").readBytes()

        /** What draws them on both screens. */
        val shader: String by lazy { resource("board/solid.glsl").readText() }
    }
}
