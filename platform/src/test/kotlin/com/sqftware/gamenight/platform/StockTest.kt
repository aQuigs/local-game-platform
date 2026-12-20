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
    private val questions = ('a'..'g').map { "$it" }
    private val pairs = questions.flatMap { one -> (questions - one).map { listOf(one, it) } }

    /** Draws two of the questions for each game, which its state tells by where they are among the [pairs]. */
    private val quiz = object : Stocked<Countdown.State>, Game<Countdown.State> by Countdown {
        override fun start(players: Int, rules: Rules, seed: Long) = start(players, rules, seed, had = emptyList())

        override fun start(players: Int, rules: Rules, seed: Long, had: List<String>) =
            Countdown.start(players, rules, seed).copy(left = pairs.indexOf(questions.drawn(2, Random(seed), had) { it }))

        override fun drew(dealt: Countdown.State) = pairs[dealt.left]
    }

    private fun Stock.dealt() = quiz.drew(deal(quiz, players = 2, Rules.DEFAULT, seed = 0).match.state)

    @Test
    fun nothingComesUpAgainUntilAllOfItHasAndWhatHowToPlayShowsNotEvenThen() {
        val store = TestStore()

        // As when the app is opened anew for each
        val drawn = List(5) { Stock(store).dealt() }

        assertEquals(questions.toSet() - quiz.drewForExample().toSet(), drawn.flatten().toSet())
        assertEquals(5, drawn.flatten().take(5).distinct().size)
        // Then what was had the longest ago
        assertEquals(drawn[0].toSet(), (drawn[2].drop(1) + drawn[3]).take(2).toSet())
    }

    @Test
    fun withNowhereToKeepItEachGameIsDealtAsIfItWereTheFirst() {
        val stock = Stock()

        assertEquals(stock.dealt(), stock.dealt())
    }
}
