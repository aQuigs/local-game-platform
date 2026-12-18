package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A maze that its player tilts with a [Move.Tilt] to roll a steel ball along a line printed on it, past holes it may fall into. The ball's middle
 * is so far to the right and up from the bottom left inside corner, in tenths of a millimeter, or it has fallen into the [hole] of that number, in the
 * middle of it. [knocks] counts how often it has hit a wall hard enough to be heard. Its ball is set at the start afresh for each [round], counted
 * from 0, so one that is back there in the next did not roll there.
 */
@Serializable
@SerialName("maze")
data class Maze(val x: Int, val y: Int, val hole: Int? = null, val knocks: Int = 0, val round: Int = 0) : Piece {
    companion object {
        /** Of the playing area inside its frame, in millimeters. */
        const val WIDE = 276
        const val HIGH = 231
    }
}
