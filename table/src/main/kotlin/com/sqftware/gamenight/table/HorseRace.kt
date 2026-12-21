package com.sqftware.gamenight.table

import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A screen that shows a race as its [horses] run it, the first in the lane at the far rail, coming out over all of its board, and otherwise who won it, or before the first, the gate.
 * Each of the [ways] is how far behind the pace of the race one is at each of [MARKS] from the gate to the wire, in hundredths of a horse's length, so whoever is the least
 * behind at the last has won. Each of the [calls] is what is said of it from then on. Its seat has bet on those [backed], which is null for whoever is not to know.
 */
@Serializable
@SerialName("horseRace")
data class HorseRace(
    val number: Int,
    val title: String,
    val horses: List<String>,
    val ways: List<List<Int>> = emptyList(),
    val calls: List<RaceCall> = emptyList(),
    val backed: Set<Int>? = null,
) : Prop {
    init {
        require(horses.size == LANES && (ways.isEmpty() || ways.size == LANES && ways.all { it.size == MARKS })) { "No race is run by $horses as $ways" }
    }

    /** What is said of a race so many milliseconds after it starts. */
    @Serializable
    data class RaceCall(val at: Int, val words: String)

    override val millis get() = if (ways.isEmpty()) 0 else MILLIS
    override val hits get() = emptyList<Int>()

    /** All of the board is under it while they run. */
    override val isOut get() = true

    override fun seenAlsoAs(other: Piece?): Piece? = (other as? HorseRace)?.let { copy(backed = backed.takeIf { mine -> mine == it.backed }) }

    /** Those that have run, from the first to the last. */
    val order: List<Int> get() = if (ways.isEmpty()) emptyList() else horses.indices.sortedBy { ways[it].last() }

    /** Whether the first two come in too close together to tell but from a picture, which the race stands still for. */
    val isPhoto: Boolean get() = order.let { it.isNotEmpty() && ways[it[1]].last() - ways[it[0]].last() < PHOTO }

    /** How long the horses have run after so many [millis] as they have it, which is less than has gone by once that is slowed down. */
    fun ranFor(millis: Float): Float {
        if (millis < SLOWS) return (millis - GATE).coerceAtLeast(0f)

        val slow = (if (isPhoto) minOf(millis, WIRE.toFloat()) else millis) - SLOWS
        val easing = slow.coerceAtMost(EASES.toFloat())
        val again = slow - (WIRE - SLOWS) - SLOW_AFTER
        val picking = again.coerceIn(0f, PICKS_UP.toFloat())

        return SLOWS - GATE + SLOWED * slow + (1 - SLOWED) * (easing - easing * easing / EASES / 2 + picking * picking / PICKS_UP / 2 + (again - PICKS_UP).coerceAtLeast(0f))
    }

    /** How far from the gate each of them has come after so many [millis], in lengths. */
    fun lengths(millis: Float): List<Float> {
        val pace = pace(ranFor(millis))

        return ways.map { pace - it.at((pace / LENGTHS).coerceIn(0f, 1f) * (MARKS - 1)) / 100 }
    }

    companion object {
        const val LANES = 8

        /** How many places along the way it is told how far behind one is, the gate and the wire among them, and how many lengths of a horse it is from the one to the other. */
        const val MARKS = 33
        const val LENGTHS = 130

        /** How long they stand at the gate, and then take to come up to their pace, in milliseconds, and how many lengths they go in one at that. */
        const val GATE = 2_900
        private const val SPEEDS_UP = 1_300
        private const val SPEED = 0.0072f

        /** How much slower it is shown from a few lengths before the wire on, how long it takes to come to that and later to go back, and how long after the wire it does. */
        const val SLOWED = 0.35f
        private const val NEAR = 3
        private const val EASES = 700
        private const val PICKS_UP = 800
        private const val SLOW_AFTER = 1_100

        /** How long it goes on after the wire. */
        private const val HOLDS = 3_700

        /** How near two are that only a picture tells apart, in hundredths of a length, and how long everyone looks at that before it is told. */
        private const val PHOTO = 20
        const val LOOKS = 1_900

        /** Up to where what is between two of them is said in parts of a horse, and from there on in quarters of a length. Like where those parts end, it is no whole hundredth, as they come in at, or two ways to work that out could say two things. */
        const val NECK = 0.375f

        /** When it is slowed down, when the winner is at the wire, and how long it lasts. */
        val SLOWS = (GATE + SPEEDS_UP / 2f - EASES * (1 + SLOWED) / 2 + (LENGTHS - NEAR) / SPEED).toInt()
        val WIRE = (SLOWS + EASES + NEAR / SPEED / SLOWED).toInt()
        val MILLIS = WIRE + HOLDS

        /** How far apart two horses are, in lengths, as a caller says it. */
        fun margin(apart: Float): String {
            val quarters = (apart * 4).roundToInt()

            return when {
                apart < 0.095f -> "nose"
                apart < 0.215f -> "head"
                apart < NECK -> "neck"
                else -> "${(quarters / 4).takeIf { it > 0 } ?: ""}${listOf("", "¼", "½", "¾")[quarters % 4]}"
            }
        }

        /** How far one that keeps to the pace has come once it has [run] so long. */
        private fun pace(run: Float) = SPEED * if (run < SPEEDS_UP) run * run / SPEEDS_UP / 2 else run - SPEEDS_UP / 2f

        /** What these come to at a place between two of them, on a smooth curve through them all. */
        private fun List<Int>.at(place: Float): Float {
            val from = place.toInt().coerceAtMost(lastIndex - 1)
            val by = place - from
            val (a, b, c, d) = List(4) { this[(from + it - 1).coerceIn(indices)].toFloat() }

            return b + by * (c - a + by * (2 * a - 5 * b + 4 * c - d + by * (3 * (b - c) + d - a))) / 2
        }
    }
}
