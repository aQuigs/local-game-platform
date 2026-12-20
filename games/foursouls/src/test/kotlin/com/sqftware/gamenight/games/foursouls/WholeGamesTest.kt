package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** Games played to the end by the game's own moves, by players who attack and buy, with every card counted all along. */
class WholeGamesTest {
    @Test
    fun everyGameEndsWithEveryCardStillThere() {
        for (rules in listOf(Rules.DEFAULT, EVERYTHING)) for (players in FourSouls.players) for (seed in 1L..GAMES) plays(players, rules, seed)
    }

    private fun plays(players: Int, rules: Rules, seed: Long) {
        val random = Random(seed)
        var table = FourSouls.start(players, rules, seed)
        val cards = table.copies()
        var moves = 0

        while (table.winners.isEmpty()) {
            val told = "$players players, seed $seed, move $moves"
            assertTrue("$told: never ends", moves++ < MOST)
            val before = table.run { "${asked?.act} ${stack.lastOrNull()}" }
            table = if (table.isShowing) checkNotNull(FourSouls.onward(table)) else table.moved(random, told)

            if (table.opening == null) table.copies().let { now -> assertTrue("$told: lost ${cards - now.toSet()}, doubled ${now.groupBy { it }.filterValues { it.size > 1 }.keys}, by $before", now == cards) }
            assertTrue("$told: ${table.seats}", table.seats.all { it.cents >= 0 } && table.things.all { it.hurt >= 0 })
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
        Action.SaysOkay -> 1_000
        is Action.Declares -> if (what == Declaration.END) 100 else 1_000
        else -> 300
    }

    /** Every card but the characters, which are not all played, and the bonus souls, which leave the game as they are destroyed. */
    private fun Table.copies(): List<String> =
        (things.map { it.copy } + piles.values.flatMap { it.deck + it.discard } + seats(seats.size).flatMap { this[it].hand })
            .filter { it.card.kind in STACKED }.map { "${it.card} ${it.number}" }.sorted()

    private companion object {
        const val GAMES = 20
        const val MOST = 20_000
        val STACKED = Stock.entries.map { it.kind }
        val EVERYTHING = (FourSouls.added.values + FourSouls.bonusSouls).fold(Rules.DEFAULT) { rules, option -> rules.with(option, true) }
    }
}
