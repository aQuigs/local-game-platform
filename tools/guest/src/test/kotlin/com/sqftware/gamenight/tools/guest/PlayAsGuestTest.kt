package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.connectedLines
import com.sqftware.gamenight.platform.hostLink
import com.sqftware.gamenight.platform.join
import com.sqftware.gamenight.transport.lan.freePort
import com.sqftware.gamenight.transport.lan.hostOverLan
import com.sqftware.gamenight.transport.lan.visitOverLan
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayAsGuestTest {
    private val room = Room(War, CardWire, host = "Ann", seeds = { 4 })

    private class Visitor(scope: CoroutineScope, port: Int, name: String) {
        val said = MutableStateFlow(emptyList<String>())
        val visiting = scope.async {
            visitOverLan("127.0.0.1", port) { line -> playAsGuest(line, name, Duration.ZERO) { said.update { before -> before + it } } }
        }

        suspend fun results(count: Int) = said.first { lines -> lines.results().size == count }.results()

        private fun List<String>.results() = filter { it.startsWith("Result: ") }
    }

    /** The host's own seat, played as the guests play theirs. */
    private suspend fun SeatLink<CardMove, TableView>.playToTheEnd(random: Random = Random(0)): Outcome = snapshots.first { now ->
        now.chosen(random)?.let { play(it, now.version) }
        now.outcome != null
    }.outcome!!

    @Test
    fun guestsPlayEveryGameDealtUntilTheHostClosesTheTable() = runBlocking(Dispatchers.Default) {
        withTimeout(60_000) {
            hostOverLan(room::serve, port = freePort()) { port ->
                coroutineScope {
                    val guests = listOf("Bea", "Cy").map { Visitor(this, port, it) }
                    val players = room.place.first { it.players.size == 3 }.players

                    assertTrue(room.deal())
                    val first = room.hostLink()
                    val results = mutableListOf(first.playToTheEnd().resultFor(players))
                    guests.forEach { assertEquals(results, it.results(1)) }

                    // Back to the lobby and dealt again there, as a host does between games
                    room.gather()
                    assertTrue(room.deal())
                    results += room.hostLink { it !== first }.playToTheEnd().resultFor(players)
                    guests.forEach { assertEquals(results, it.results(2)) }

                    room.close()
                    guests.forEach {
                        assertEquals(Parting.ENDED, it.visiting.await())
                        assertEquals("Left: ENDED", it.said.value.last())
                    }
                }
            }
        }
    }

    @Test
    fun guestsPlayAGameOfSheddingCardsToItsEndWhateverTheShuffle() = runBlocking(Dispatchers.Default) {
        withTimeout(60_000) {
            for (shuffle in 1L..8L) {
                val room = Room(Shithead, CardWire, host = "Ann", seeds = { shuffle })

                hostOverLan(room::serve, port = 0) { port ->
                    coroutineScope {
                        val guests = listOf("Bea", "Cy").map { Visitor(this, port, it) }
                        val players = room.place.first { it.players.size == 3 }.players

                        assertTrue(room.deal())
                        val result = room.hostLink().playToTheEnd(Random(shuffle)).resultFor(players)
                        guests.forEach { assertEquals("shuffle $shuffle", listOf(result), it.results(1)) }

                        room.close()
                        guests.forEach { assertEquals(Parting.ENDED, it.visiting.await()) }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestPlaysOnWhenAnotherDropsOut() = runTest {
        val (hostEnd, guestEnd) = connectedLines()
        val said = mutableListOf<String>()
        backgroundScope.launch { room.serve(hostEnd) }
        backgroundScope.launch { playAsGuest(guestEnd, "Bea", Duration.ZERO, said::add) }
        val cy = backgroundScope.join(room, CardWire, "Cy")
        room.place.first { it.players.size == 3 }
        room.deal()
        cy.link()
        runCurrent()
        val before = said.toList()

        cy.guestEnd.close()
        room.place.first { it.away.isNotEmpty() }
        runCurrent()

        assertEquals(1, before.count { it == "Dealt a game" })
        assertEquals(before, said)
    }

    @Test
    fun aGuestTurnedAwaySaysWhy() = runBlocking(Dispatchers.Default) {
        withTimeout(60_000) {
            hostOverLan(room::serve, port = freePort()) { port ->
                coroutineScope {
                    repeat(War.players.last - 1) { Visitor(this, port, "Guest $it") }
                    room.place.first { it.players.size == War.players.last }

                    val late = Visitor(this, port, "Late")

                    assertEquals(Parting.FULL, late.visiting.await())
                    assertEquals(listOf("Left: FULL"), late.said.value)
                    room.close()
                }
            }
        }
    }

    private fun Outcome.resultFor(players: List<String>) =
        places.mapIndexed { place, seats -> "${place + 1}. " + seats.joinToString(" and ") { players[it.index] } }.joinToString(prefix = "Result: ")
}
