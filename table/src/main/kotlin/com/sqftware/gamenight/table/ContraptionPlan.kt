package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * How a [Contraption] is drawn, alike in the app and on the page: from pictures of it from a few sides, without perspective, with each part that moves cut
 * out by itself. A place is so many centimeters to the right, up and near, as in a [Way], and with it goes how a part is turned there, in radians.
 * `tools/mousetrap.html` makes its file, with the pictures.
 */
@Serializable
class ContraptionPlan(
    val looks: Map<String, Look>,
    val framings: Map<String, Framing>,
    val loose: Map<LoosePiece, Loose>,
    /** Where a part that a hand never moves is while it waits. */
    val rests: Map<MovingPart, List<Float>>,
    val turns: Turns,
    /** Where up to so many mice stand under the cage. */
    val under: List<List<Float>>,
    val above: Above,
) {
    /**
     * A picture from one side, so many pixels to a centimeter: where the far left corner of the board is in it, how far a centimeter to the right, up and near
     * go from there, and which way is away from whoever looks. The [sprites] of what moves in it lie on it.
     */
    @Serializable
    class Look(val size: List<Int>, val fine: Float, val right: List<Float>, val up: List<Float>, val near: List<Float>, val at: List<Float>, val away: List<Float>, val sprites: Map<String, Sprite>)

    /** A part cut out as it is turned by a few angles, and what stands in front of it, by the first of the [hides] that is for where it is. It turns flat in its [plane], and looks the same turned [every] so far. */
    @Serializable
    class Sprite(val plane: Plane, val every: Float = 2 * PI.toFloat(), val keys: List<Key>, val hides: List<Hide> = emptyList())

    enum class Plane { LEAN, TIP, TURN, NONE }

    /** Where it is on the sheet of all sprites, and the point of it that its place is told by. */
    @Serializable
    class Key(val angle: Float, val hold: List<Float>, val cut: List<Int>)

    /**
     * For a part while it is [over] so much along an [axis], or anywhere: what is taken from it, which is so on the sheet of masks and there in the picture, and how
     * much further [back] it counts as being among what else moves.
     */
    @Serializable
    class Hide(val axis: Axis? = null, val over: Float = 0f, val back: Float = 0f, val at: List<Int> = emptyList(), val cut: List<Int> = emptyList())

    @Suppress("EnumEntryName")
    enum class Axis { right, up, near }

    /** What is in sight of a [look]: so many centimeters across, around the [middle]. */
    @Serializable
    class Framing(val look: String, val middle: List<Float>, val wide: Float)

    /**
     * How a loose piece lies by its [Placement]: [at] where with neither of its numbers, and what each of its numbers does to that; how far a finger [drags] it for one of either, and how
     * far it can be before it comes off. One that [swings] goes only as far as that, and one that [waits], tipped so far, never comes off.
     */
    @Serializable
    class Loose(val part: MovingPart, val number: Int, val at: List<Float>, val along: List<Float>, val aside: List<Float>? = null, val drags: List<List<Float>>, val reach: List<List<Float>>, val swings: Boolean = false, val waits: Float? = null) {
        /** Where its part is as it lies so, by the two numbers of a [Placement] in whole ones. */
        fun lying(first: Float, second: Float): List<Float> = at.indices.map { at[it] + along[it] * first + (aside?.get(it) ?: 0f) * second }
    }

    /**
     * What the crank turns, and about where. It has an [arm] so long, and each gear so many [pegs] that [reach] so far from its middle. The flat one has a [lug] so
     * far from its, which starts so far [behind] the near side in radians, and at last [pulls] the stop sign back so far by a [lever] so long.
     */
    @Serializable
    class Turns(
        val CRANK: List<Float>, val GEAR: List<Float>, val FLAT: List<Float>, val BAR: List<Float>,
        val arm: Float, val pegs: Int, val reach: Float, val lug: Float, val behind: Float, val pulls: Float, val lever: Float,
    )

    /** The [parts] from straight above, by their numbers from 1, so many pixels to a centimeter, and those that lie loose where they have [fallen]. */
    @Serializable
    class Above(val fine: Float, val parts: List<Cut>, val fallen: Map<Int, Cut>) {
        /** Where the middle of the part of that [number] is, so far from the left and the far edge. */
        fun middle(number: Int): List<Float> = parts[number - 1].let { part -> part.at.zip(part.cut.takeLast(2)) { corner, long -> corner + long / fine / 2 } }
    }

    /** So [high] over the board, with its corner so far from the left and the far edge. */
    @Serializable
    class Cut(val at: List<Float>, val high: Float, val cut: List<Int>)

    companion object {
        /** For the page. */
        val written: String by lazy { resource("board/contraption.json").readText() }

        val drawn: ContraptionPlan by lazy { Json.decodeFromString(written) }
    }
}
