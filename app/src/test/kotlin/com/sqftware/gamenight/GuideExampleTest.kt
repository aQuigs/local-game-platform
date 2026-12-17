package com.sqftware.gamenight

import com.sqftware.gamenight.cards.Turnover
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.example
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Well under the most a guest takes in one message
private const val LARGEST = 40_000

/** The example of a table that a game's guide opens with. */
class GuideExampleTest {
    @Test
    fun anExampleIsSeenWithoutAPeekAndWithNothingTicking() {
        for (game in Catalog) {
            val example = game.example(Rules.DEFAULT) ?: continue

            assertEquals(game.name, example.view.unpeeked, example.view)
            assertNull(game.name, example.view.ticks)
            assertNull(game.name, example.view.draws)
            assertEquals("${game.name}: a name for each seat", 4.coerceIn(game.players), example.players.toSet().size)
            assertTrue(game.name, Json.encodeToString(Example.serializer(), example).length <= LARGEST)
        }
    }

    @Test
    fun aGameThatUsesUpWhatComesWithItHasNoExample() {
        val stocked = Catalog.filterIsInstance<Stocked<*>>()

        assertTrue(stocked.isNotEmpty())
        assertEquals(emptyList<Game<*>>(), stocked.filter { it.example(Rules.DEFAULT) != null })
    }

    @Test
    fun aTableWithNothingOnItYetHasNoExample() {
        val bare = object : Game<Turnover.State> by Turnover {
            override fun view(state: Turnover.State, seat: Seat) = TableView(emptyList())
        }

        assertNull(bare.example(Rules.DEFAULT))
        assertNotNull(Turnover.example(Rules.DEFAULT))
    }
}
