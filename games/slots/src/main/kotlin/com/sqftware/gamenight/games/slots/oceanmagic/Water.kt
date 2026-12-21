package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.Hidden
import kotlin.random.Random

/** How likely a bubble is to come up into a reel as the next spin sets off, and Neptune's horn to be blown, which blows so many in the [mean]. As counted over some 1,000 spins, and a little more, for what is paid back to be within what IGT says. */
internal enum class Tide(val comes: Double, val blows: Double = 0.0, val mean: Double = 1.0) {
    PLAIN(0.028),
    BOOSTED(0.0245, blows = 0.17, mean = 1.75),
    FREE(0.0726),
    FREE_BOOSTED(0.0726, blows = 0.233, mean = 1.5),
}

/** This cell and all around it. */
internal fun around(cell: Int): List<Int> = (0 until REELS * ROWS).filter { it / REELS - cell / REELS in -1..1 && it % REELS - cell % REELS in -1..1 }

/** The cells with a bubble, and the reels that one is about to rise into. */
internal data class Water(val bubbles: List<Int> = emptyList(), val next: List<Int> = emptyList()) {
    /** As the next spin has it, and what is seen of how that comes. */
    fun risen(tide: Tide, random: Random): Pair<Water, Bubbles> {
        val risen = bubbles.filter { it >= REELS }.map { it - REELS } + next.map { (ROWS - 1) * REELS + it }
        val blown = (blown(tide, random) - risen.toSet()).toList()
        val after = Water(risen + blown, (0 until REELS).filter { random.nextDouble() < tide.comes })

        return after to Bubbles(before = bubbles, rose = next, blown = blown, next = after.next)
    }

    private fun blown(tide: Tide, random: Random): Set<Int> {
        if (random.nextDouble() >= tide.blows) return emptySet()

        val more = generateSequence { random.nextDouble() }.take(MOST_BLOWN - 1).takeWhile { it < 1 - 1 / tide.mean }.count()

        return List(1 + more) { random.nextInt(REELS * ROWS) }.toSet()
    }

    companion object {
        val STILL = Water()

        private const val MOST_BLOWN = 7
    }
}

private val games = Weights("4 8 15 15 4")
private val extra = Weights("4 1")

/** One in so many bubbles has more picks, as 7 did of the 51 seen. */
private const val EXTRA = 7.0 / 51

/** What a bubble of the bonus has in it. */
internal fun hidden(random: Random) = Hidden(games = 1 + games.draw(random), picks = if (random.nextDouble() < EXTRA) 2 + extra.draw(random) else 0)
