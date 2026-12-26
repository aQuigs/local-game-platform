package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.shutthebox.ShutTheBox
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.next
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Test

class DealTest {
    private val game = Watched(ShutTheBox)

    @Test
    fun aVersionNoSeatIsShownIsKnownForThoseWatching() {
        val next = checkNotNull(Match.start(game, players = 1, Rules.DEFAULT, seed = 1).next(Random(1)))

        assertNotNull(game.deal!!.watching(next.version))
    }

    @Test
    fun aDealLetsGoOfWhatWatchersWereToldOnceTheNextIsDealt() {
        Match.start(game, players = 2, Rules.DEFAULT, seed = 1)
        val first = game.deal!!
        val told = first.toWatchers(0) { it }

        Match.start(game, players = 2, Rules.DEFAULT, seed = 2)
        val again = first.toWatchers(0) { it }

        assertNotSame(told, again)
        assertEquals(told, again)
    }

    @Test
    fun aGameIsWatchedAsItIsButForWhatOnlyTheContractPlaysFor() {
        val said = Game::class.java.methods.filter { it.parameterCount == 0 && it.name !in setOf("getStats", "getResigning", "getSerializer") }

        for (game in Catalog) {
            val watched = Watched(game)
            for (property in said) assertEquals("${game.name}: ${property.name}", property.invoke(game), property.invoke(watched))
        }
    }
}
