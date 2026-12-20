package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Games played to the end by the game's own moves, by players who attack and buy, with every card counted all along. */
class WholeGamesTest {
    @Test
    fun everyGameEndsWithEveryCardStillThere() {
        for (players in FourSouls.players) for (seed in 1L..GAMES) plays(players, seed)
    }

    private fun plays(players: Int, seed: Long) {
        val random = Random(seed)
        var table = FourSouls.start(players, Rules.DEFAULT, seed)
        val cards = table.copies()
        var moves = 0

        while (table.winners.isEmpty()) {
            val told = "$players players, seed $seed, move $moves"
            assertTrue("$told: never ends", moves++ < MOST)
            table = if (table.isShowing) checkNotNull(FourSouls.onward(table)) else table.moved(random, told)

            if (table.opening == null) assertEquals("$told: a card is lost or doubled", cards, table.copies())
            assertTrue("$told: ${table.seats}", table.seats.all { it.cents >= 0 && it.hurt >= 0 })
        }
        println("$players players, seed $seed: $moves moves")
    }

    private fun Table.moved(random: Random, told: String): Table {
        val seat = waitsFor.also { assertTrue("$told: waits for nobody", it.isNotEmpty()) }.random(random)
        val actions = actions(seat)
        val weights = actions.map { it.weight }.runningReduce(Int::plus)
        val at = random.nextInt(weights.last())

        return after(seat, actions[weights.indexOfFirst { at < it }])
    }

    private val Action.weight get() = when (this) {
        is Action.Gives, is Action.LetsGo -> 1
        Action.Waits -> 20
        Action.SaysOkay, Action.GoesOn -> 1_000
        is Action.Declares -> if (what == Declaration.END) 100 else 1_000
        else -> 300
    }

    /** Every card but the characters, which are not all played. */
    private fun Table.copies(): List<String> =
        (things.map { it.copy } + piles.values.flatMap { it.deck + it.discard } + seats(seats.size).flatMap { this[it].hand } + stack.filterIsInstance<Waiting.Loot>().filter { it.thing == null }.map { error("$it is a copy") })
            .filter { it.card.kind != Kind.CHARACTER && it.card.kind != Kind.STARTING }.map { "${it.card} ${it.number}" }.sorted()

    private companion object {
        const val GAMES = 20
        const val MOST = 20_000
    }
}
