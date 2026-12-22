package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.leaveToCiWhenQuick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WholeGamesTest {
    @Test
    fun everyPairOfDecksIsPlayedToAnEndInEveryWayAndEveryCardComesUp() {
        leaveToCiWhenQuick()
        val met = mutableSetOf<Any>()
        val ends = pairs.flatMap { (corp, runner) -> Style.entries.flatMap { style -> (0L until GAMES).map { plays(played(corp, runner, it, style), met) } } }

        assertEquals("a game that never ended", 0, ends.count { it == null })
        assertEquals(setOf("The Corp has no cards left to draw", "The Runner is flatlined", "The Corp has 7 points", "The Runner has 7 points"), ends.toSet())
        assertEquals("never in play", emptyList<Card>(), allCards - met)
        assertEquals("never fired", emptySet<String>(), lines.keys - met)
    }

    /** Adds the cards and the lines of ice that come up to those [met], and says how it ends. */
    private fun plays(game: Sequence<Pair<Any?, Table>>, met: MutableSet<Any>): String? {
        var end: End? = null
        for ((what, table) in game) {
            assertItAddsUp(table)
            table.active.mapTo(met) { it.card }
            (what as? Action.Plays)?.let { met += it.card }
            table.run?.access?.let { met += it.card }
            table.run?.encounter?.firing?.let { line -> table.met?.card?.subroutines?.get(line) }?.let { met += it }
            end = table.end
        }

        return end?.how?.replace(Regex("\\d+"), "7")
    }

    private fun assertItAddsUp(table: Table) {
        for (side in Side.entries) {
            val player = table[side]
            val own = table.things.filter { it.card.side == side }
            val all = (player.hand + player.deck + player.trash.map { it.card } + own.filter { it.at != Spot.Before }.map { it.card } + listOfNotNull(table.playing?.takeIf { it.side == side })).counted()
            val deck = deckOf(checkNotNull(table.identity(side)).card).counted()
            // An agenda that is forfeited is gone, whoever had it
            val gone = deck.filter { (card, many) -> many != (all[card] ?: 0) && card.kind != Kind.AGENDA }.keys

            assertTrue("$side has cards it never had", all.all { (card, many) -> many <= (deck[card] ?: 0) })
            // One that was looked for is nowhere for a moment
            if (table.asked == null) assertEquals("$side lost cards", emptySet<Card>(), gone)
            assertTrue("$side owes something", player.credits >= 0 && own.all { it.counters >= 0 && it.credits >= 0 && it.advanced >= 0 })
        }
        if (table.asked == null) assertTrue("programs take more memory than there is", table.memoryUsed <= table.memory)
        assertTrue("a card is hosted on nothing", table.things.all { thing -> (thing.at as? Spot.On)?.let { table[it.number] != null } != false })
        assertTrue("two cards share a server", table.servers.filter { it.isRemote }.all { server -> table.root(server).count { it.card.kind != Kind.UPGRADE } <= 1 })
        assertTrue("nobody can go on", table.end != null || table.ways().isNotEmpty())
    }

    private fun List<Card>.counted() = groupingBy { it }.eachCount()

    private companion object {
        const val GAMES = 10
    }
}
