package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.platform.example
import com.sqftware.gamenight.platform.faults
import com.sqftware.gamenight.platform.glimpsed
import com.sqftware.gamenight.platform.seen
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.gamesHere
import com.sqftware.gamenight.table.nearestTo
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.table.sizes
import com.sqftware.gamenight.transport.socket.MOST_PACKED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The example of a table that a game's guide opens with, as every phone makes it of the game. */
class ExampleTest {
    @Test
    fun anExampleIsSeenWithoutAPeekAndWithNothingTicking() {
        for (game in gamesHere) {
            val example = checkNotNull(game.example(Rules.DEFAULT)) { "${game.name} has none" }

            for (view in example.views) {
                assertEquals(game.name, view.unpeeked, view)
                assertNull(game.name, view.ticks)
                assertNull(game.name, view.draws)
            }

            // The usual rules may be for fewer than the game is
            val usual = game.sizes.filter { Rules.DEFAULT.playedBy(game, it) == Rules.DEFAULT }.nearestTo(4)
            val seats = game.inPlay.let { (it as? Recording)?.seats ?: (it as? MidGame)?.seats } ?: usual
            assertEquals("${game.name}: a name for each seat", seats, example.players.toSet().size)
        }
    }

    /** So that what plays beside a game's overview is never a table where nothing happens. */
    @Test
    fun aGlimpseOfEveryGameGoesOnForAWhile() {
        for (game in gamesHere) {
            val glimpse = checkNotNull(game.glimpsed()) { "${game.name} has none" }
            val steps = glimpse.steps.drop(glimpse.still)

            assertTrue("${game.name}: ${steps.map { it.after }}", steps.size > 1 && steps.sumOf { it.after } in 5_000..20_000)
        }
    }

    /** One too large comes with the app, so it is found here rather than at a table, where a guest would be cut off. */
    @Test
    fun anExampleFitsInOneMessageEvenToAFriendElsewhereAndEachLineOfItCanBeRead() {
        for (game in gamesHere) {
            val example = checkNotNull(game.example(Rules.DEFAULT)) { "${game.name} has none" }

            assertEquals(game.name, emptyList<String>(), example.faults(MOST_PACKED))
        }
    }

    @Test
    fun aRecordedGameIsReplayedAsTheHostPlaysItThoughOnlyWhatChangesIsSent() {
        for (game in gamesHere) {
            val recording = game.inPlay as? Recording ?: continue
            val played = checkNotNull(game.replayed(recording)).map { (came, _) -> came.match.seen }

            assertEquals(game.name, played, checkNotNull(game.example(Rules.DEFAULT)).views)
        }
    }

    @Test
    fun aRecordedGameIsReplayedWithWhatIsSaidOfEachMoveUntilTheNext() {
        for (game in gamesHere) {
            val recording = game.inPlay as? Recording ?: continue
            val example = checkNotNull(game.example(Rules.DEFAULT))
            val said = listOf(example.said) + example.steps.map { it.said }

            assertEquals(game.name, (listOf(recording.said) + recording.moves.map { it.said }).filter { it.isNotEmpty() }, said.filterIndexed { index, line -> index == 0 || line != said[index - 1] })
        }
    }
}
