package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.gamesHere
import java.util.stream.LongStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** How much every phone together shows in the night that every push plays: a few seconds of most games, where a crowd at a long one would take minutes. */
private const val ENOUGH = 2_000

/**
 * Whole nights of a game between a host and its guests, with everything that can go wrong going wrong by chance. After each
 * thing that happens every phone must come to show what is so, to be told nothing its player may not know, and to have
 * made only the moves it asked for.
 *
 * Every game plays the same night each time, and new ones each night in `thorough.yaml`. To play many of each, giving way to everything else:
 * `NIGHTS=20 FIRST_NIGHT=1000 nice -n 19 ./gradlew --no-daemon testAcrossDevices --continue`. To play one that failed again:
 * `FIRST_NIGHT=<its number> NIGHTS=1 ./gradlew :games:<its module>:testAcrossDevices --tests '*NightsTest'`.
 */
class NightsTest {
    private val first = System.getenv("FIRST_NIGHT")?.toLong() ?: 1L
    private val asked = System.getenv("NIGHTS")?.toInt()

    @Test
    fun everyPhoneShowsWhatIsSo() = gamesHere.forEach { nights(it, first, asked ?: 1, enough = if (asked == null) ENOUGH else Int.MAX_VALUE, ::Shuffled) }

    @Test
    fun aGameIsWatchedAsItIsButForWhatOnlyTheContractPlaysFor() {
        val said = Game::class.java.methods.filter { it.parameterCount == 0 && it.name !in setOf("getStats", "getResigning", "getSerializer") }

        for (game in gamesHere) {
            val watched = Watched(game)
            for (property in said) assertEquals("${game.name}: ${property.name}", property.invoke(game), property.invoke(watched))
        }
    }
}

/** Plays [count] nights of [game] from the [first] on, each in a [world] of its own and until it has shown [enough]. */
internal fun nights(game: Game<*>, first: Long, count: Int, enough: Int = Int.MAX_VALUE, world: (Random) -> World): Tally {
    val started = System.nanoTime()
    val nights = LongStream.range(first, first + count).parallel().mapToObj { runCatching { Night(game, it, world, enough).play() } }.toList()
    val tally = nights.mapNotNull { it.getOrNull() }.fold(Tally(), Tally::plus)
    val failed = nights.mapNotNull { it.exceptionOrNull() }

    println("${game.name}: $tally in ${(System.nanoTime() - started) / 1_000_000_000} s, ${failed.size} failed")
    failed.forEach { println(it.message!!.lineSequence().first().take(300)) }
    // The one with least to read through
    failed.minByOrNull { it.message!!.length }?.let { throw it }

    return tally
}
