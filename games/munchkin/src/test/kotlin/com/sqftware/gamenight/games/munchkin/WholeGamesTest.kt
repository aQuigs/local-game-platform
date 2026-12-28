package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whole games of players who do anything that they may, and now and then what they need not. */
class WholeGamesTest {
    private val all = (Card.deck(areDoors = true) + Card.deck(areDoors = false)).toSet()

    @Test
    fun `every game is won, and no card is lost or doubled on the way`() {
        leaveToCiWhenQuick()

        for (game in 0 until GAMES) assertEquals("game $game", Table.WINNING, play(players = 3 + game % 4, seed = game.toLong()).run { players.maxOf { it.level } })
    }

    private fun play(players: Int, seed: Long): Table {
        val random = Random(seed)
        var table = dealt(players, seed, listens = seed % 5 == 0L, sharesWins = seed % 7 == 0L)
        val done = ArrayDeque<String>()

        for (step in 1..MOST_STEPS) {
            val at = "game $seed, step $step, after ${done.takeLast(4)}"
            check(table, at)
            if (table.winners.isNotEmpty()) return table

            table = try {
                table.next(random, done)
            } catch (e: Exception) {
                throw AssertionError("$at: $e", e)
            }
        }
        throw AssertionError("game $seed is not over: levels ${table.players.map { it.level }}, ${table.turn}, after ${done.takeLast(6)}")
    }

    private fun check(table: Table, at: String) {
        if (table.asked == null) {
            assertEquals(at, all.size, table.cards.size)
            assertEquals(at, all, table.cards.toSet())
            for (player in table.players) {
                assertTrue("$at: too many Big items", !player.hasTooManyBigItems)
                assertTrue("$at: two races", player.races.size < 2 || player.has(Card.HALF_BREED))
                assertTrue("$at: two classes", player.classes.size < 2 || player.has(Card.SUPER_MUNCHKIN))
                assertTrue("$at: too many hands", player.used.filter { it.by == null }.sumOf { it.card.item?.hands ?: 0 } <= 2)
                assertTrue("$at: a dead player holds cards", !player.isDead || player.hand.isEmpty())
            }
        }
        assertTrue(at, table.players.all { it.level in 1..Table.WINNING })
        assertTrue("$at: nobody can move", table.winners.isNotEmpty() || table.waitsFor.all { table.asked?.question?.asks?.get(it)?.options?.isNotEmpty() ?: table.deeds(it).isNotEmpty() })
    }

    private fun Table.next(random: Random, done: ArrayDeque<String>): Table {
        asked?.question?.let { question ->
            val seat = question.asks.keys.filter { it in question.waitsFor || random.nextInt(8) == 0 }.ifEmpty { if (question.waitsFor.isEmpty()) return after(null) else question.waitsFor }.random(random)
            return after(Answer(seat, question.asks.getValue(seat).options.random(random)).also { done.addLast("$it") })
        }

        val seat = if (random.nextInt(5) == 0) seats(players.size).random(random) else waitsFor.random(random)
        val deed = sensible(deeds(seat), random) ?: return this
        done.addLast("$deed".take(160))

        return does(deed).also { assertNotEquals("$deed does nothing", this, it) }
    }

    /** Mostly what brings them on, and otherwise anything, where each kind of deed is as likely as any other however many ways there are to do it. */
    private fun sensible(deeds: List<Deed>, random: Random): Deed? {
        val good = deeds.filter { it.bringsOn }
        if (good.isNotEmpty() && random.nextInt(4) > 0) return good.random(random)
        val kinds = deeds.groupBy { it::class }.filterKeys { it !in IDLE || random.nextInt(IDLE_ODDS) == 0 }.values.ifEmpty { return deeds.randomOrNull(random) }

        return kinds.random(random).random(random)
    }

    /** Whether it brings its player nearer to winning, or lets the others go on. */
    private val Deed.bringsOn: Boolean get() = when (this) {
        is Deed.Claims, is Deed.Lays, is Deed.Sells, is Deed.SaysOkay, is Deed.TakesHelp, is Deed.Dismisses -> true
        is Deed.Plays -> copy.card.kind is Kind.LevelUp && at == Aim.OfPlayer(by) || (at as? Aim.OfSide)?.isAgainst == false
        else -> false
    }

    private companion object {
        const val GAMES = 60
        const val MOST_STEPS = 60_000
        const val IDLE_ODDS = 10
        val IDLE = setOf(Deed.SitsDown::class, Deed.Turns::class, Deed.HandsOver::class, Deed.Drops::class, Deed.Uses::class)
    }
}
