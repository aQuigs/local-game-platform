package com.sqftware.gamenight

import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Examples
import com.sqftware.gamenight.platform.example
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The example of a table that a game's guide opens with. */
class GuideExampleTest {
    @Test
    fun whatIsSaidOfAMoveStaysAsWhatCameOfItByItselfIsSeen() {
        // A burned pile is swept away by itself, as long after the burn as the game waits, while the burn is still told
        val burned = checkNotNull(Shithead.example(Rules.DEFAULT)).steps.takeLast(2)
        assertEquals(1, burned.map { it.said }.distinct().size)
        assertEquals(listOf(2_000, 1_000), burned.map { it.after })
    }

    @Test
    fun aRecordedGameIsShownWithTheRulesOfTheTableThatAsks() = runTest {
        for (rules in listOf(Rules.DEFAULT, Rules.DEFAULT.with(Shithead.tenBurns, false))) {
            assertEquals(Shithead.howToPlay(rules), checkNotNull(Examples.of(Shithead, rules)).lessons)
        }
    }

    @Test
    fun aSheetIsBlankInARecordedGameUntilItIsDrawnOn() {
        val example = checkNotNull(DoodleBluff.example(Rules.DEFAULT))

        assertEquals(emptySet<Int>(), example.drawn.first().keys)
        assertEquals(setOf(0), example.drawn[example.still].keys)
    }

    @Test
    fun aRecordedGameShowsOnlyWhatTheFirstSeatSees() {
        val hands = checkNotNull(Hearts.example(Rules.DEFAULT)).views.flatMap { view -> view.piles.filter { it.id.name == "hand" } }

        assertTrue(hands.filter { it.id.seat == Seat(0) }.all { hand -> hand.pieces.all { it != null } })
        assertTrue(hands.filter { it.id.seat != Seat(0) }.all { hand -> hand.pieces.all { it == null } })
        assertTrue(hands.any { it.id.seat != Seat(0) && it.pieces.isNotEmpty() })
    }
}
