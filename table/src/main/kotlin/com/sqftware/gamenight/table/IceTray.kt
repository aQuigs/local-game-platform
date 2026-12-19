package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A square frame on four legs that holds a sheet of ice, seen from its front: the [IceBlock]s that follow it in its pile, pressed in side by side, each always
 * in the same place there. A figure stands in a slot of the big one, and goes where it goes. The block at [target] in the pile has been struck, and is the
 * only one to strike until it has fallen through. A mallet has come down [strikes] times, last at [x] and [y], as a block's place is measured. Each of the
 * [hits] is a small block that came down on the table under the frame, so many milliseconds into the tick that brought all here, and the [crash] is when the
 * big one did, with the figure. So many blocks have [landed] in all, which tells the hits of one tick from the same ones of the next.
 */
@Serializable
@SerialName("iceTray")
data class IceTray(val target: Int? = null, val strikes: Int = 0, val x: Int = 0, val y: Int = 0, val hits: List<Int> = emptyList(), val crash: Int? = null, val landed: Int = 0) : Piece {
    companion object {
        /** How many small blocks lie along each side, and one of them as a place is measured. */
        const val ACROSS = 6
        const val BLOCK = 1000

        /** How far down the top of a block is that lies on the table, and how far the tabs of the frame reach that hold the ice. */
        const val FLOOR = 1400
        const val WALL = 700

        /** How long a mallet takes to come down, in milliseconds. */
        const val SWING = 240
    }
}

/**
 * A cube of ice in an [IceTray], or one that [isBig]: as large as four side by side. Its middle is at [x] and [y], in thousandths of a small block from the
 * left wall and from the near one, and its top so far [down] from the surface of the ice. It leans down to its right and tips down away, in tenths of a degree.
 */
@Serializable
@SerialName("iceBlock")
data class IceBlock(val x: Int, val y: Int, val down: Int = 0, val lean: Int = 0, val tip: Int = 0, val isBig: Boolean = false) : Piece
