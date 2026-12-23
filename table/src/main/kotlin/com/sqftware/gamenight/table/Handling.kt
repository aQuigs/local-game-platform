package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlinx.serialization.Serializable

/**
 * How a hand that [PileView.isHandled] lies: its cards from left to right in [order], those that are [up], and whether the fan [isClosed].
 * Each card goes by a number that is its own for as long as it is in the pile, whatever else comes and goes, and they lie in the pile by those.
 * The page has it the same in `handling.js`.
 */
@Serializable
data class Handling(val order: List<Int>, val up: Set<Int> = emptySet(), val isClosed: Boolean = false) {
    /** The number of the card at each position in the pile. */
    val numbers: List<Int> get() = order.sorted()

    /** Where in the pile each lies, from left to right. */
    val positions: List<Int> get() = numbers.let { order.map(it::indexOf) }

    /** Put in this [order] with these [up], but for any cards that it no longer has. */
    fun put(order: List<Int> = this.order, up: Set<Int> = this.up): Handling = Handling(order, up, isClosed).over(this)

    /** Whether it is of the same cards as [other], as one that another device sends may not be. */
    fun isOf(other: Handling): Boolean = order.size == other.order.size && order.toSet() == other.order.toSet() && order.containsAll(up)

    fun isOf(pile: PileView?): Boolean = pile?.pieces?.size == order.size && order.distinct() == order

    /** The cards of [other], held like this as far as that goes: what this has no word of lies as in [other], after the rest. */
    fun over(other: Handling): Handling {
        val stay = order.filter { it in other.order }
        val came = other.order - stay.toSet()

        return if (stay.isEmpty()) other else Handling(stay + came, stay.intersect(up) + came.intersect(other.up), isClosed)
    }

    /** As it goes on once the pile that held [before] holds [now], with cards gone from anywhere in it and others put on its end. */
    fun after(before: List<Piece?>, now: List<Piece?>): Handling {
        val numbers = numbers
        val stay = buildList {
            before.forEachIndexed { at, piece -> if (size < now.size && now[size] == piece) add(numbers[at]) }
        }

        return over(Handling(stay + numbered(now.size - stay.size, from = (numbers.lastOrNull() ?: 0) + 1).order))
    }

    /** The cards that were moved past others since they lay as in [before]: those that went the farthest, or both of two that changed places. */
    fun movedSince(before: Handling): Set<Int> {
        val (was, now) = before.order.filter { it in order } to order.filter { it in before.order }
        val far = now.associateWith { abs(now.indexOf(it) - was.indexOf(it)) }
        val farthest = far.values.maxOrNull() ?: 0

        return far.filterValues { it > 0 && it == farthest }.keys
    }
}

/** A hand of [count] cards that nobody has touched yet, numbered [from] there. */
fun numbered(count: Int, from: Int) = Handling(List(count) { from + it })
