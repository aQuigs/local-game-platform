package com.sqftware.gamenight.games.boobytrap

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackTest {
    /** As the prototype hashes a tray: the bar, then each disc's presence and place. */
    private val Pack.hash get() = (0 until DISCS).fold(bar) { h, i -> ((h * 31 + if (present[i]) 1 else 0) * 31 + xs[i]) * 31 + ys[i] }

    private val Pack.loose get() = inTray.filter(::isLoose)

    private fun Pack.told() = "bar $bar, hash $hash, ${listOf(0, 1, 2, 30, 59).joinToString(" ") { "$it:(${xs[it]},${ys[it]})${if (present[it]) "" else "gone"}" }}, loose $loose"

    private fun Taken.told() = "travel $travel, sprang $sprang, popped $popped: ${pack.told()}"

    @Test
    fun theTrayLiesAsInThePrototype() {
        val setUp = Pack.slammed(1)
        assertEquals("bar 16617, hash 2097921566, 0:(16980,3332) 1:(14218,984) 2:(9828,7405) 30:(8228,15374) 59:(4297,8962), loose [25, 28]", setUp.told())

        val taken = listOf(0, 1, 2).runningFold(Taken(setUp, 0, emptyList())) { last, disc -> last.pack.take(disc) }.drop(1)
        assertEquals(
            listOf(
                "travel 0, sprang false, popped []: bar 16617, hash -1547010798, 0:(16980,3332)gone 1:(14253,990) 2:(9839,7396) 30:(8228,15374) 59:(4297,8962), loose [25, 28]",
                "travel 132, sprang false, popped []: bar 16485, hash 693002206, 0:(16980,3332)gone 1:(14253,990)gone 2:(10539,6985) 30:(8303,15240) 59:(4236,8876), loose [2, 25, 26, 28]",
                "travel 0, sprang false, popped []: bar 16485, hash 1108329023, 0:(16980,3332)gone 1:(14253,990)gone 2:(10539,6985)gone 30:(8303,15240) 59:(4236,8876), loose [25, 26, 28]",
            ),
            taken.map { it.told() },
        )

        // How many pop out, and which, is the app's own, more the farther the bar jumps
        val sprung = generateSequence(taken.last()) { it.pack.take(it.pack.present.indexOf(true)) }.first { it.sprang }
        assertEquals("travel 3487, sprang true, popped [37, 46, 33, 52, 40]: bar 9948, hash 402057613, 0:(16980,3332)gone 1:(14253,990)gone 2:(10539,6985)gone 30:(8780,8719) 59:(1598,2203), loose [29, 43, 54, 59]", sprung.told())
    }

    /** Four play at random as the prototype was tuned, each passing on half the discs found held while they may. */
    @Test
    fun aFewGamesAtRandomKeepToWhatTheTrayWasTunedFor() {
        val players = 4
        val games = (1L..6L).map { seed ->
            val choose = Random(1000003 * seed + 7)
            var pack = Pack.slammed(seed)
            var passes = 0
            val takes = mutableListOf<Pair<Boolean, Taken>>()
            while (pack.left > players) {
                val disc = pack.inTray.random(choose)
                val isLoose = pack.isLoose(disc)
                if (!isLoose && passes < 2 * players && choose.nextInt(2) == 0) {
                    passes++
                    continue
                }
                passes = 0
                takes += isLoose to pack.take(disc).also { pack = it.pack }
            }
            Pack.slammed(seed).loose.size to takes
        }
        val takes = games.flatMap { it.second }
        val springs = games.map { (_, game) -> game.count { it.second.sprang } }
        val thirds = games.flatMap { (_, game) -> game.mapIndexedNotNull { index, (_, taken) -> (3 * index / game.size).takeIf { taken.sprang } } }

        assertEquals("loose at the start", 0.067, games.sumOf { it.first } / (games.size * DISCS.toDouble()), 0.002)
        assertEquals("loose takes that sprang", 0, takes.count { (isLoose, taken) -> isLoose && taken.travel > 0 })
        assertEquals("springs a game", 3.5, springs.average(), 0.01)
        assertTrue("a game with more than a third of its takes springing", games.zip(springs).all { (game, sprung) -> 3 * sprung <= game.second.size })
        assertTrue("springs early $thirds", thirds.count { it == 2 } > thirds.count { it == 0 })
        assertTrue("held ones spring no more often", takes.filterNot { it.first }.run { count { it.second.sprang } / size.toDouble() } > springs.sum() / takes.size.toDouble())
        assertTrue("pops without a spring, or too many", takes.all { (_, taken) -> taken.popped.size <= if (taken.sprang) 8 else 0 })
    }
}
