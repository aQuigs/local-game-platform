package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Games played to the end by the game's own moves, by players who attack and buy, with every card counted all along. */
class WholeGamesTest {
    @Test
    fun everyGameEndsWithEveryCardStillThere() {
        leaveToCiWhenQuick()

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
            table = if (table.isShowing) checkNotNull(FourSouls.onward(table)) else table.moved(random, told)

            if (table.opening == null) table.copies().let { now -> assertEquals("$told: lost or doubled", emptyList<Copy>(), (cards.keys + now.keys).filter { cards[it] != now[it] }) }
            assertTrue("$told: ${table.seats}", table.seats.all { it.cents >= 0 } && table.things.all { it.hurt >= 0 })
        }
        println("$players players, seed $seed: $moves moves")
    }

    private fun Table.moved(random: Random, told: String): Table {
        val seat = waitsFor.also { assertTrue("$told: waits for nobody", it.isNotEmpty()) }.random(random)
        val actions = actions(seat)
        val weights = actions.map { weight(it) }.runningReduce(Int::plus)
        val at = random.nextInt(weights.last())

        return after(seat, actions[weights.indexOfFirst { at < it }])
    }

    /** Some cards could answer each other for ever, so the more waits already, the less is said to it. */
    private fun Table.weight(action: Action) = when (action) {
        is Action.Gives, is Action.LetsGo -> 1
        Action.Waits -> 20
        Action.SaysOkay -> 1_000
        is Action.Declares -> if (action.what == Declaration.END) 100 else 1_000
        else -> 300 / (1 + stack.size / 5)
    }

    /** Every card of the decks: what is of none may leave the game. */
    private fun Table.copies(): Map<Copy, Int> =
        (things.map { it.copy } + piles.values.flatMap { it.deck + it.discard } + seats(seats.size).flatMap { this[it].hand })
            .filter { it.card.kind in STACKED && !it.card.isOutside }.groupingBy { it }.eachCount()

    private companion object {
        const val GAMES = 20
        const val MOST = 60_000
        val STACKED = Stock.entries.map { it.kind }
        val EVERYTHING = (Box.entries.mapNotNull { it.rule } + FourSouls.bonusSouls + FourSouls.wipesShop).fold(Rules.DEFAULT) { rules, option -> rules.with(option, true) }
    }
}
