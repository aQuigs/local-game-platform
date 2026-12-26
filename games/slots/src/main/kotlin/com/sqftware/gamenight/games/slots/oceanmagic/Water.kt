package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.Weights
import com.sqftware.gamenight.table.SlotScreen.Big
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.Hidden
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** How likely a bubble is to come up into a reel as the next spin sets off, Neptune's horn to be blown, which blows so many in the [mean], and each of two [big] ones. */
@Serializable
internal data class Tide(val comes: Double, val blows: Double = 0.0, val mean: Double = 1.0, val big: Double = 0.0)

/** The tide of a make in a paid spin and in a free one, each without and with Bubble Boost. */
internal class Tides(val plain: Tide, val boosted: Tide, val free: Tide, val freeBoosted: Tide) {
    val blowsBig get() = boosted.big > 0 || freeBoosted.big > 0

    fun of(wager: Wager, isFree: Boolean): Tide = if (isFree) if (wager.isBoosted) freeBoosted else free else if (wager.isBoosted) boosted else plain
}

/** The cells with a bubble, the reels that one is about to rise into, and the [big] bubbles by the cell of the lower left quarter of each. */
@Serializable
internal data class Water(val bubbles: List<Int> = emptyList(), val next: List<Int> = emptyList(), val big: List<Int> = emptyList()) {
    /** As the next spin on a [grid] has it, and what is seen of how that comes. Big bubbles rise as a block, and are gone once they rise from half off the top. */
    fun risen(tide: Tide, grid: Grid, random: Random): Pair<Water, Bubbles> {
        val (reels, rows) = grid
        val risen = bubbles.filter { it >= reels }.map { it - reels } + next.map { (rows - 1) * reels + it }
        val rising = big.filter { it >= reels }.map { it - reels }
        val taken = risen + rising.flatMap(grid::big)
        val blown = (blown(tide, reels * rows, random) - taken.toSet()).toList()
        val blownBig = blownBig(tide, grid, taken + blown, random)
        val after = Water(risen + blown, (0 until reels).filter { random.nextDouble() < tide.comes }, rising + blownBig)

        return after to Bubbles(before = bubbles, rose = next, blown = blown, next = after.next, big = Big(before = big, blown = blownBig))
    }

    private fun blown(tide: Tide, cells: Int, random: Random): Set<Int> {
        if (random.nextDouble() >= tide.blows) return emptySet()

        val more = random.inARow(MOST_BLOWN - 1, 1 - 1 / tide.mean)

        return List(1 + more) { random.nextInt(cells) }.toSet()
    }

    /** Big bubbles that the horn blows, each into a place of the [grid] where none of it is on a bubble, [taken] or big. */
    private fun blownBig(tide: Tide, grid: Grid, taken: List<Int>, random: Random): List<Int> {
        // A make without them draws nothing for them, for its games to be as they were
        if (tide.big == 0.0) return emptyList()

        val count = random.inARow(MOST_BIG, tide.big)

        return (1..count).fold(emptyList()) { blown, _ ->
            val full = taken + blown.flatMap(grid::big)

            blown + listOfNotNull(grid.landings.filter { place -> grid.big(place).none { it in full } }.randomOrNull(random))
        }
    }

    companion object {
        val STILL = Water()

        private const val MOST_BLOWN = 7
        private const val MOST_BIG = 2
    }
}

/** How many in a row, of at most so many [most], each come with this [chance], drawn until one does not. */
private fun Random.inARow(most: Int, chance: Double): Int = generateSequence { nextDouble() }.take(most).takeWhile { it < chance }.count()

private val games = Weights("4 8 15 15 4")
private val extra = Weights("4 1")

/** One in so many bubbles has more picks, as 7 did of the 51 seen. */
private const val EXTRA = 7.0 / 51

/** What a bubble of the bonus has in it. */
internal fun hidden(random: Random) = Hidden(games = 1 + games.draw(random), picks = if (random.nextDouble() < EXTRA) 2 + extra.draw(random) else 0)
