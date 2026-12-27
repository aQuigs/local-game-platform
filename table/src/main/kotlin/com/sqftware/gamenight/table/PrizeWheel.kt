package com.sqftware.gamenight.table

import kotlin.math.sqrt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A wheel of [wedges], as they come clockwise, that takes up all of its place with the pointer at the top. It has come to rest at the one
 * numbered [stop], and [turned] past so many to get there. One that [isOnEdge] is seen from there instead, with the wedges one under
 * another and the pointer at its middle, and is pulled down.
 */
@Serializable
@SerialName("prizeWheel")
data class PrizeWheel(val wedges: List<Wedge>, val stop: Int = 0, val turned: Int = 0, val isOnEdge: Boolean = false) : Prop {
    init {
        require(wedges.size in SIZES && stop in wedges.indices && turned in 0..MOST_TURNED) { "No wheel of ${wedges.size} stops at $stop after $turned" }
    }

    override val millis get() = if (turned == 0) 0 else MILLIS

    /** As each pin passes the pointer. It slows down evenly, so what is left of its way is the square of what is left of its time. Pins too close to be told apart are heard as fewer, as close as can be told. */
    override val hits: List<Int> get() {
        val pins = turned * if (isOnEdge) 1 else PINS
        val lastFirst = List(pins) { (MILLIS * (1 - sqrt((it + 0.5) / pins))).toInt() }

        return lastFirst.runningReduce { next, at -> minOf(at, next - APART) }.takeWhile { it >= 0 }.reversed()
    }

    companion object {
        /** On the rim, for each wedge. Seen from its edge, a wheel has one between every two wedges. */
        const val PINS = 3

        private const val MILLIS = 3_500
        private const val APART = 45
        private val SIZES = 2..60
        private const val MOST_TURNED = 600
    }
}

/**
 * Part of a [PrizeWheel]. The last of its [words] is printed down it, a letter at a time, and any before that across it. On the edge of one,
 * they are across it in that [color] on black, or if it is green, in a darker one on that. One that [isGlittering] has specks all over
 * it. Where a round green [token] lies on it, this is what that says: its last word large, and any before it small, both over that and under it.
 */
@Serializable
data class Wedge(val words: String, val color: WedgeColor, val isGlittering: Boolean = false, val token: String = "")

enum class WedgeColor { RED, ORANGE, YELLOW, GREEN, BLUE, PURPLE, PINK, BLACK, WHITE, SILVER, GOLD, AMBER, ROSE, ROYAL_BLUE }
