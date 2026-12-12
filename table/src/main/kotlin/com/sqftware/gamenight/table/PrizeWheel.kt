package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A wheel of [wedges], as they come clockwise, that takes up all of its place with the pointer at the top. It has come to rest at the one
 * numbered [stop], and [turned] past so many to get there.
 */
@Serializable
@SerialName("prizeWheel")
data class PrizeWheel(val wedges: List<Wedge>, val stop: Int = 0, val turned: Int = 0) : Piece {
    init {
        require(wedges.size in SIZES && stop in wedges.indices && turned in 0..MOST_TURNED) { "No wheel of ${wedges.size} stops at $stop after $turned" }
    }

    private companion object {
        val SIZES = 2..60
        const val MOST_TURNED = 600
    }
}

/** Part of a [PrizeWheel]. The last of its [words] is printed down it, a letter at a time, and any before that across it. */
@Serializable
data class Wedge(val words: String, val color: WedgeColor)

enum class WedgeColor { RED, ORANGE, YELLOW, GREEN, BLUE, PURPLE, PINK, BLACK, WHITE, SILVER, GOLD }
