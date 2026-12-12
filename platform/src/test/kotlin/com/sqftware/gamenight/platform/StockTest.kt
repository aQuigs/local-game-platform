package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.drawn
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class StockTest {
    private val drawn = mutableListOf<List<String>>()

    /** Draws two of five questions for each game. */
    private val quiz = object : Stocked<Countdown.State>, Game<Countdown.State> by Countdown {
        override fun start(players: Int, rules: Rules, seed: Long) = Countdown.start(players, rules, seed)

        override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): Countdown.State {
            drawn += listOf("a", "b", "c", "d", "e").drawn(2, Random(seed), had) { it }

            return start(players, rules, seed)
        }

        override fun drew(dealt: Countdown.State) = drawn.last()
    }

    private fun Stock.dealing(games: Int) = repeat(games) { deal(quiz, players = 2, Rules.DEFAULT, seed = it.toLong()) }

    @Test
    fun nothingComesUpAgainUntilAllOfItHas() {
        val store = TestStore()

        // As when the app is opened anew for each
        repeat(5) { Stock(store).dealing(1) }

        assertEquals(setOf("a", "b", "c", "d", "e"), drawn.take(3).flatten().toSet())
        assertEquals(5, drawn.flatten().take(5).distinct().size)
        // Then what was had the longest ago
        assertEquals(drawn[0].toSet(), (drawn[2].drop(1) + drawn[3]).take(2).toSet())
    }

    @Test
    fun withNowhereToKeepItEachGameIsDealtAsIfItWereTheFirst() {
        val stock = Stock()
        repeat(2) { stock.dealing(1) }

        assertEquals(drawn[0], drawn[1])
    }
}
