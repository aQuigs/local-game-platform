package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A wheel of [wedges], as they come clockwise, that takes up all of its place with the pointer at the top. It has come to rest at the one
 * numbered [stop], and [turned] past so many to get there. One that [isOnEdge] is seen from there instead, with the wedges one under
 * another and the pointer at its middle, and is pulled down.
 */
@Serializable
@SerialName("prizeWheel")
data class PrizeWheel(val wedges: List<Wedge>, val stop: Int = 0, val turned: Int = 0, val isOnEdge: Boolean = false) : Piece {
    init {
        require(wedges.size in SIZES && stop in wedges.indices && turned in 0..MOST_TURNED) { "No wheel of ${wedges.size} stops at $stop after $turned" }
    }

    private companion object {
        val SIZES = 2..60
        const val MOST_TURNED = 600
    }
}

/**
 * Part of a [PrizeWheel]. The last of its [words] is printed down it, a letter at a time, and any before that across it. On the edge of one,
 * they are across it in that [color] on black, or if it is green, in a darker one on that.
 */
@Serializable
data class Wedge(val words: String, val color: WedgeColor)

enum class WedgeColor { RED, ORANGE, YELLOW, GREEN, BLUE, PURPLE, PINK, BLACK, WHITE, SILVER, GOLD }
