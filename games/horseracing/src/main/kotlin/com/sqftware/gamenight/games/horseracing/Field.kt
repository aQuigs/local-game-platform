package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.exp
import com.sqftware.gamenight.exact.ln
import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import com.sqftware.gamenight.table.short
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The horses of a race by their lanes, each with its [weight][weights]: how likely it is to win, beside the others. */
@Serializable
data class Field(val title: String, val horses: List<String>, val weights: List<Int>) {
    /** How likely each bet on one horse is to win, from every way to come in first, second and third at once, or it would take a while. */
    private val straight: Map<Bet, Double> by lazy {
        buildMap {
            for (first in finishes(horses.indices.toList(), places = 3)) {
                val chance = chance(first)

                for ((place, horse) in first.withIndex()) for (kind in Kind.straight) if (place < kind.places) Bet(kind, listOf(horse)).let { put(it, (get(it) ?: 0.0) + chance) }
            }
        }
    }

    fun odds(bet: Bet): Odds = Odds.at(chance(bet))

    /** How likely a [bet] is to win. */
    fun chance(bet: Bet): Double = straight[bet] ?: finishes(bet.horses, bet.kind.places).filter(bet::wins).sumOf(::chance)

    /** How likely these are to come in [first], in this order, by Harville's formula: each as likely as if those ahead of it had never run. */
    private fun chance(first: List<Int>): Double {
        var left = weights.sum()

        return first.fold(1.0) { chance, horse -> chance * weights[horse] / left.also { left -= weights[horse] } }
    }

    companion object {
        // How much less likely each horse is to win than the next better, and how much that varies
        private const val STEP = 0.36
        private const val VARIES = 0.15

        /** How much of what is bet on a horse comes back at the most, in the long run. */
        private const val MOST_BACK = 0.95

        /** Horses with these names, drawn again if one were too safe a bet for the house. */
        fun drawn(title: String, horses: List<String>, random: Random): Field = generateSequence {
            Field(title, horses, List(LANES) { rank -> (1000 * exp(-STEP * rank + VARIES * random.nextNormal())).roundToInt() }.shuffled(random))
        }.first { field -> straightBets.all { field.chance(it) * (1 + field.odds(it).ratio) <= MOST_BACK } }

        private fun finishes(among: List<Int>, places: Int): List<List<Int>> =
            if (places == 0) listOf(emptyList()) else among.flatMap { first -> finishes(among - first, places - 1).map { listOf(first) + it } }
    }
}

/** What a bet wins for every so many chips [on] it, as a tote board has it: 5-2 wins five for every two. */
data class Odds(val wins: Int, val on: Int = 1) {
    val ratio: Double get() = wins.toDouble() / on

    /** What [amount] wins besides itself, in whole chips. */
    fun won(amount: Int): Int = minOf(amount.toLong() * wins / on, MOST_WON).toInt()

    override fun toString() = "${if (wins < 10_000) "$wins" else wins.short}-$on"

    companion object {
        /** For no win to be past counting. */
        const val MOST_WON = 100_000_000L

        /** What the house keeps of a bet, but for what is lost as its odds are rounded down. */
        private const val CUT = 0.1

        private val short = listOf(1 to 5, 2 to 5, 1 to 2, 3 to 5, 4 to 5, 1 to 1, 6 to 5, 7 to 5, 3 to 2, 8 to 5, 9 to 5, 2 to 1, 5 to 2, 3 to 1, 7 to 2, 4 to 1, 9 to 2).map { (wins, on) -> Odds(wins, on) }

        /** Those of a bet that wins with this [chance], in round numbers. */
        fun at(chance: Double): Odds {
            val fair = (1 - CUT) / chance - 1
            val whole = fair.toInt()
            if (whole < 5) return short.lastOrNull { it.ratio <= fair } ?: short.first()

            // Two digits of any larger
            val unit = generateSequence(1) { it * 10 }.first { whole / it < 100 }

            return Odds(whole / unit * unit)
        }
    }
}

internal fun Random.nextNormal(): Double = sqrt(-2 * ln(1 - nextDouble())) * cos(2 * PI * nextDouble())
