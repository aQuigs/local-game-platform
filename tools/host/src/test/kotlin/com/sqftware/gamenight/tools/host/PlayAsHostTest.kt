package com.sqftware.gamenight.tools.host

import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.tools.guest.playAsGuest
import com.sqftware.gamenight.transport.lan.freePort
import com.sqftware.gamenight.transport.lan.hostOverLan
import com.sqftware.gamenight.transport.lan.visitOverLan
import kotlin.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayAsHostTest {
    private val room = Room(War, CardWire, host = "Ann", seeds = { 4 })

    /** What one player said, in the order it was said. */
    private class Said {
        val lines = MutableStateFlow(emptyList<String>())

        fun say(line: String) = lines.update { it + line }

        fun count(start: String) = lines.value.count { it.startsWith(start) }
    }

    @Test
    fun aNightIsTwoGamesDealtToAFullTableAndThenTheTableCloses() = runBlocking(Dispatchers.Default) {
        val host = Said()
        val guests = listOf("Bea", "Cy").associateWith { Said() }

        val partings = withTimeout(60_000) {
            hostOverLan(room::serve, port = freePort()) { port ->
                coroutineScope {
                    fun visit(name: String) = async { visitOverLan("127.0.0.1", port) { line -> playAsGuest(line, name, Duration.ZERO, guests.getValue(name)::say) } }

                    // With no rest a result can be gone from the table before a guest is sent it, so only the host's are counted
                    val night = launch { playAsHost(room, players = 3, pause = Duration.ZERO, rest = Duration.ZERO, host::say) }

                    // Cy comes only once the host has seen a table of two, which is the moment not to deal
                    val bea = visit("Bea")
                    host.lines.first { "At the table: Ann, Bea" in it }
                    val cy = visit("Cy")

                    night.join()
                    listOf(bea.await(), cy.await())
                }
            }
        }

        val said = host.lines.value
        assertEquals("no game is dealt before the table is full", "At the table: Ann, Bea, Cy", said[said.indexOf("Dealt a game") - 1])
        assertEquals(2, host.count("Dealt a game"))
        assertEquals(2, host.count("Result: "))
        assertEquals("Closed the table", said.last())

        assertEquals(listOf(Parting.ENDED, Parting.ENDED), partings)
        guests.values.forEach {
            assertEquals(2, it.count("Dealt a game"))
            assertEquals("Left: ENDED", it.lines.value.last())
        }
    }

    @Test
    fun aGuestWhoLeavesOnAResultIsWaitedForInTheLobbyBeforeTheNextDeal() = runBlocking(Dispatchers.Default) {
        val host = Said()
        val linesDown = MutableStateFlow(0)
        val counted: suspend (Connection) -> Unit = { line ->
            try {
                room.serve(line)
            } finally {
                linesDown.update { it + 1 }
            }
        }

        withTimeout(60_000) {
            hostOverLan(counted, port = freePort()) { port ->
                coroutineScope {
                    fun visit(name: String) = async { visitOverLan("127.0.0.1", port) { line -> playAsGuest(line, name, Duration.ZERO) {} } }

                    val bea = visit("Bea")
                    val night = launch {
                        playAsHost(room, players = 2, pause = Duration.ZERO, rest = Duration.ZERO) { line ->
                            // Bea leaves on the first result, and the host is held there until it has lost her line
                            if (line.startsWith("Result: ") && host.count("Result: ") == 0) {
                                bea.cancel()
                                runBlocking { linesDown.first { it == 1 } }
                            }

                            host.say(line)
                        }
                    }

                    host.lines.first { it.lastOrNull() == "At the table: Ann" && host.count("Result: ") == 1 }
                    val cy = visit("Cy")

                    night.join()
                    assertEquals(Parting.ENDED, cy.await())
                }
            }
        }

        assertEquals(listOf("At the table: Ann", "At the table: Ann, Cy", "Dealt a game"), host.lines.value.dropWhile { !it.startsWith("Result: ") }.drop(1).take(3))
        assertEquals(2, host.count("Result: "))
    }
}
