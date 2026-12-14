package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** What holds of every [TwentyOne]. */
abstract class TwentyOneContract(private val twentyOne: TwentyOne) : CardGameContract<TwentyOneState>(twentyOne) {
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.goingHome(random) ?: snapshot.mostlyStaying(random)

    override fun checks(playthrough: Playthrough<TwentyOneState>): List<MatchCheck<TwentyOneState>> =
        super.checks(playthrough) + ::chipsAreNeverOwedAndOnlySeatsThatHaveBetAreDealtCards + ::theChipsOnTheTableAreWhatEachSeatHasUp + noMoreThanOneCardIsDealtAtATimeAndNoneAsABetIsSettled()

    private fun chipsAreNeverOwedAndOnlySeatsThatHaveBetAreDealtCards(match: Match<TwentyOneState>, told: String) {
        val state = match.state

        assertTrue(told, state.stakes.chips.values.all { it >= 0 })
        assertTrue(told, match.seats.all { it in state.brought || state.table[twentyOne.hand(it)].isEmpty() })
    }

    private fun theChipsOnTheTableAreWhatEachSeatHasUp(match: Match<TwentyOneState>, told: String) {
        for (seat in match.seats) {
            val lying = twentyOne.stakes(match.state).filterKeys { it.seat == seat }.values.sumOf { it.sum() }

            assertEquals("$told, $seat", match.state.stakes.on(seat).values.sum(), lying)
        }
    }

    private fun noMoreThanOneCardIsDealtAtATimeAndNoneAsABetIsSettled(): MatchCheck<TwentyOneState> {
        var before: TwentyOneState? = null

        return { match, told ->
            val now = match.state

            before?.run {
                val dealt = table[twentyOne.deck].size - now.table[twentyOne.deck].size

                assertTrue(told, dealt <= if ((undecided - now.undecided).isEmpty()) 1 else 0)
            }
            before = now
        }
    }
}
