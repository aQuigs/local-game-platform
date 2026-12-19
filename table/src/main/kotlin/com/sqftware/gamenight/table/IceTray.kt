package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A square frame on four legs that holds a sheet of ice, seen from its front: the [IceBlock]s that follow it in its pile, pressed in side by side, each always
 * in the same place there. A figure stands on the big one until it falls, and then lies as [figure] says. The block at [target] in the pile has been struck,
 * and is the only one to strike until it has fallen through. A mallet has come down [strikes] times, last at [x] and [y], as a block's place is measured.
 * Each of the [hits] is a block that came down on the table under the frame, so many milliseconds into the tick that brought all here.
 */
@Serializable
@SerialName("iceTray")
data class IceTray(val figure: IcePose? = null, val target: Int? = null, val strikes: Int = 0, val x: Int = 0, val y: Int = 0, val hits: List<Int> = emptyList()) : Piece {
    companion object {
        /** How many small blocks lie along each side, and one of them as a place is measured. */
        const val ACROSS = 6
        const val BLOCK = 1000

        /** How far down the top of a block is that lies on the table, and how far the frame's walls reach. */
        const val FLOOR = 1400
        const val WALL = 700

        /** How long a mallet takes to come down, in milliseconds. */
        const val SWING = 240
    }
}

/**
 * Where something is in an [IceTray], in thousandths of a small block: its middle so far from the left wall and from the near one, and its top, or its feet,
 * so far [down] from the surface of the ice. It leans down to its right and tips down away, in tenths of a degree.
 */
@Serializable
data class IcePose(val x: Int, val y: Int, val down: Int = 0, val lean: Int = 0, val tip: Int = 0)

/** A cube of ice [at] its place in an [IceTray], or one that [isBig]: as large as four side by side. */
@Serializable
@SerialName("iceBlock")
data class IceBlock(val at: IcePose, val isBig: Boolean = false) : Piece
