package com.sqftware.gamenight.games.netrunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WholeGamesTest {
    @Test
    fun everyPairOfDecksIsPlayedToAnEndInEveryWay() {
        val ends = games { it.last().second.end?.how?.replace(Regex("\\d+"), "7") }

        assertEquals("a game that never ended", 0, ends.count { it == null })
        assertEquals(setOf("The Corp has no cards left to draw", "The Runner is flatlined", "The Corp has 7 points", "The Runner has 7 points"), ends.toSet())
    }

    @Test
    fun noCardIsLostOrMadeUp() {
        games { game -> game.forEach { (_, table) -> assertItAddsUp(table) } }
    }

    @Test
    fun everyCardComesUp() {
        val met = mutableSetOf<Any>()
        games { game ->
            game.forEach { (what, table) ->
                table.active.mapTo(met) { it.card }
                (what as? Action.Plays)?.let { met += it.card }
                table.run?.access?.let { met += it.card }
                table.run?.encounter?.let { met -> met.firing?.let { line -> table[met.ice]?.card?.subroutines?.get(line) } }?.let { met += it }
            }
        }

        assertEquals("never in play", emptyList<Card>(), allCards - met)
        assertEquals("never fired", emptySet<String>(), lines.keys - met)
    }

    private fun <T> games(what: (Sequence<Pair<Any?, Table>>) -> T): List<T> = pairs.flatMap { (corp, runner) -> Style.entries.flatMap { style -> (0L until GAMES).map { what(played(corp, runner, it, style)) } } }

    private fun assertItAddsUp(table: Table) {
        for (side in Side.entries) {
            val player = table[side]
            val own = table.things.filter { it.card.side == side }
            val all = (player.hand + player.deck + player.trash.map { it.card } + own.filter { it.at != Spot.Before }.map { it.card } + listOfNotNull(table.playing?.takeIf { it.side == side })).counted()
            val deck = deckOf(table.identity.getValue(side)).counted()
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
