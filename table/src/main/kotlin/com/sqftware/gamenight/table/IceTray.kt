package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A square frame on four legs that holds a sheet of ice, seen from its front: the [IceBlock]s that follow it in its pile, pressed in side by side, each always
 * in the same place there. A bear stands in a slot of the big one, and goes where it goes. The block at [target] in the pile has been struck, and is the
 * only one to strike until a block falls through. A mallet has come down [strikes] times, last at [x] and [y], as a block's place is measured, for a finger
 * that went so [fast], as a [Move.Strike] has it. Each of the [hits] is a small block that came down on the table under the frame, so many milliseconds into
 * the tick that brought all here, and the [crash] is when the big one did, with the bear. So many blocks have [landed] in all, which tells the hits of one
 * tick from the same ones of the next.
 */
@Serializable
@SerialName("iceTray")
data class IceTray(val target: Int? = null, val strikes: Int = 0, val x: Int = 0, val y: Int = 0, val fast: Int = 0, val hits: List<Int> = emptyList(), val crash: Int? = null, val landed: Int = 0) : Piece {
    companion object {
        /** How many small blocks lie along each side, and one of them as a place is measured. */
        const val ACROSS = 6
        const val BLOCK = 1000

        /** How far down the table is, and how far the tabs of the frame reach that hold the ice. */
        const val TABLE = 3400
        const val WALL = 700

        /** How long a mallet takes to come down, in milliseconds. */
        const val SWING = 90

        /** What draws the whole on either screen, in what the shaders of a browser and of Android have in common. */
        val shader: String by lazy {
            """
            const vec3 EYE = vec3(${IceView.EYE.joinToString()});
            const float SIN = ${IceView.SIN};
            const float COS = ${IceView.COS};
            const float FOCAL = ${IceView.FOCAL};
            const vec2 MIDDLE = vec2(${IceView.MIDDLE_X}, ${IceView.MIDDLE_Y});
            const float TABLE = ${-TABLE / BLOCK.toFloat()};
            """.trimIndent() + "\n" + resource("board/icetray.glsl").readText()
        }
    }
}

/**
 * How an [IceTray] is seen, wherever it is drawn or a finger is on it: in sides of a small block from the inner near-left corner at the top of the ice, to the
 * right, away and up, from the [EYE], which looks down as steeply as [SIN] and [COS] have it, in a picture so [WIDE] and so [HIGH], with what it looks at
 * at [MIDDLE_X] and [MIDDLE_Y] there, and what is one side off so many times farther from it as [FOCAL] has it, over how far away it is. There is room above
 * the frame for a finger to start its swing.
 */
object IceView {
    const val WIDE = 1000f
    const val HIGH = 1280f
    const val MIDDLE_X = 500f
    const val MIDDLE_Y = 760f
    const val FOCAL = 1800f
    const val SIN = 0.8192f
    const val COS = 0.5736f
    val EYE = listOf(3f, -7.2f, 13f)
}

/**
 * A cube of ice in an [IceTray], or one that [isBig]: as large as four side by side. Its middle is at [x] and [y], in thousandths of a small block from the
 * left wall and from the near one, and its top so far [down] from the surface of the ice. It leans down to its right and tips down away, in tenths of a degree.
 * One that [isOut] has fallen out of the ice, and lies on the table any way up: before it leaned and tipped, it made a [turn] counterclockwise.
 */
@Serializable
@SerialName("iceBlock")
data class IceBlock(val x: Int, val y: Int, val down: Int = 0, val lean: Int = 0, val tip: Int = 0, val turn: Int = 0, val isBig: Boolean = false, val isOut: Boolean = false) : Piece
