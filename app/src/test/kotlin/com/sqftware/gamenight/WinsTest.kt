package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.ui.table.wins
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val GAMES = 4L
private const val STEPS = 150

/** Nobody wins unseen in any gambling game, be it one that is yet to come, or by a bet that pays less than their others lose. That the page tells of the same wins is for [HeardAlikeTest], and that they are drawn for `PayoutTest`. */
class WinsTest {
    @Test
    fun whoeverHasMoreOrIsPaidIsSeenToWinItInEveryGamblingGame() {
        for (game in Catalog.filter { it.category == GameCategory.GAMBLING }) {
            val won = setOf(game.players.first, game.players.last).sumOf { players -> (1..GAMES).sumOf { seed -> play(game, players, seed) } }

            assertTrue("${game.name}: nobody has won, so nothing is checked", won > 0)
        }
    }

    /** How many times any seat has won. */
    private fun <S> play(game: Game<S>, players: Int, seed: Long): Int {
        val random = Random(seed)
        val matches = generateSequence(Match.start(game, players, Rules.DEFAULT, seed)) { it.next(random) }

        return matches.take(STEPS).zipWithNext().sumOf { (before, now) ->
            val told = "${game.name}, $players players, seed $seed, version ${now.version}"
            val (had, has) = listOf(before, now).map { checkNotNull(game.takings(it.state)).each }
            val more = now.seats.associateWith { has[it.index] - had[it.index] }.filterValues { it > 0 }

            // What is bet is still its seat's, so that all a move can win is what it takes out of a pot, but at a slot machine, which pays from none
            if (before.onward == null && !before.isAtMachines) assertEquals("$told: a seat has more by a move", maxOf(before.pot - now.pot, 0), more.values.sum())

            for (own in setOf(Seat(0), now.seats.last())) {
                val (was, shown) = listOf(before, now).map { it.snapshot(own).view }
                val won = wins(was, shown, own)
                val (wasPaid, paid) = listOf(was, shown).map { view -> now.seats.associateWith { seat -> view.piles.filter { (it.id.seat ?: own) == seat }.sumOf { it.paid } } }
                val winners = now.seats.filter { it in more || paid.getValue(it) > wasPaid.getValue(it) }

                assertTrue("$told, as $own sees it: only $won, not all of $winners", won.map { it.seat }.containsAll(winners))
                for (win in won) assertEquals("$told, as $own sees it: $win", maxOf(more[win.seat] ?: 0, paid.getValue(win.seat)), win.sum)
                // Where a seat's bets can be told from the others', they are seen to be paid
                for (win in won.filter { win -> win.seat == own || was.piles.any { it.id.seat == win.seat && it.chips.isNotEmpty() } }) {
                    assertTrue("$told, as $own sees it: $win is by no bet", win.bets.values.sum() == win.sum || shown.piles.any { it.isForChips })
                }
            }

            more.size
        }
    }

    private val Match<*>.pot get() = snapshot(Seat(0)).view.piles.filter { it.isForChips && it.id.seat == null }.sumOf { it.chips.sum() }

    private val Match<*>.isAtMachines get() = snapshot(Seat(0)).view.piles.any { pile -> pile.pieces.any { it is SlotScreen } }
}
