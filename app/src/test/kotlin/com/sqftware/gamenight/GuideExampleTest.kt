package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.Examples
import com.sqftware.gamenight.platform.drawingsAfter
import com.sqftware.gamenight.platform.example
import com.sqftware.gamenight.platform.views
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.transport.socket.LARGEST_MESSAGE
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Well under the most a guest takes in one message
private const val LARGEST = 60_000

/** The example of a table that a game's guide opens with. */
class GuideExampleTest {
    @Test
    fun anExampleIsSeenWithoutAPeekAndWithNothingTicking() {
        for (game in Catalog) {
            val example = checkNotNull(game.example(Rules.DEFAULT)) { "${game.name} has none" }

            for (view in example.views) {
                assertEquals(game.name, view.unpeeked, view)
                assertNull(game.name, view.ticks)
                assertNull(game.name, view.draws)
            }
            assertEquals("${game.name}: a name for each seat", (game.inPlay as? Recording)?.seats ?: 4.coerceIn(game.players), example.players.toSet().size)
        }
    }

    /** As it is a recording that would be too large, which comes with the app, it is found here rather than at a table, where a guest would be cut off. */
    @Test
    fun anExampleFitsInOneMessageEvenToAFriendElsewhere() {
        for (game in Catalog) {
            val example = checkNotNull(game.example(Rules.DEFAULT)) { "${game.name} has none" }
            val written = Json.encodeToString(Example.serializer(), example)

            if (example.steps.isEmpty()) {
                assertTrue("${game.name}: ${written.length}", written.length <= LARGEST)
            } else {
                // With room to spare for the few words around it in the answer
                assertTrue("${game.name}: ${sealed(written)}", sealed(written) < LARGEST_MESSAGE * 3 / 4)
            }
        }
    }

    /** As long as [text] comes to sealed for a friend elsewhere: numbered, encrypted with a tag, and in base64. */
    private fun sealed(text: String) = (text.toByteArray().size + 8 + 16 + 2) / 3 * 4

    @Test
    fun aRecordedGameIsReplayedAsTheHostPlaysItThoughOnlyWhatChangesIsSent() {
        for (game in Catalog) {
            val recording = game.inPlay as? Recording ?: continue
            val played = checkNotNull(game.replayed(recording)).map { (match, _) -> match.snapshot(Seat(0)).view.unpeeked.copy(ticks = null, draws = null) }

            assertEquals(game.name, played, checkNotNull(game.example(Rules.DEFAULT)).views)
        }
    }

    @Test
    fun aRecordedGameIsReplayedWithWhatIsSaidOfEachMoveUntilTheNext() {
        for (game in Catalog) {
            val recording = game.inPlay as? Recording ?: continue
            val example = checkNotNull(game.example(Rules.DEFAULT))
            val said = listOf(example.said) + example.steps.map { it.said }

            assertEquals(game.name, (listOf(recording.said) + recording.moves.map { it.said }).filter { it.isNotEmpty() }, said.filterIndexed { index, line -> index == 0 || line != said[index - 1] })
        }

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

        assertEquals(emptySet<Int>(), example.drawingsAfter(0).keys)
        assertEquals(setOf(0), example.drawingsAfter(example.still).keys)
    }

    @Test
    fun aRecordedGameShowsOnlyWhatTheFirstSeatSees() {
        val hands = checkNotNull(Hearts.example(Rules.DEFAULT)).views.flatMap { view -> view.piles.filter { it.id.name == "hand" } }

        assertTrue(hands.filter { it.id.seat == Seat(0) }.all { hand -> hand.pieces.all { it != null } })
        assertTrue(hands.filter { it.id.seat != Seat(0) }.all { hand -> hand.pieces.all { it == null } })
        assertTrue(hands.any { it.id.seat != Seat(0) && it.pieces.isNotEmpty() })
    }
}
