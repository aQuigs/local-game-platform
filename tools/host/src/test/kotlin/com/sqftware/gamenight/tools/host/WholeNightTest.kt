package com.sqftware.gamenight.tools.host

import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.tools.guest.playAsGuest
import com.sqftware.gamenight.transport.socket.freePort
import com.sqftware.gamenight.transport.socket.hostOverSocket
import com.sqftware.gamenight.transport.socket.visitOverSocket
import kotlin.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** A host and its guests, all of them run from the computer. */
class WholeNightTest {
    private val room = Room(War, CardWire, host = "Ann", seeds = { 4 })

    /** What each player said, but for the moves they made. */
    private val said = listOf("Ann", "Bea", "Cy", "Dee").associateWith { MutableStateFlow(emptyList<String>()) }

    private fun say(name: String, line: String) {
        if (!line.startsWith("Played")) said.getValue(name).update { it + line }
    }

    private suspend fun awaitLast(name: String, line: String) = withTimeout(30_000) { said.getValue(name).first { it.lastOrNull().orEmpty().startsWith(line) } }

    private fun results(name: String) = said.getValue(name).value.filter { it.startsWith("Result") }

    @Test
    fun aNightIsTwoGamesEachDealtToAFullTableAndThenTheTableCloses() = runBlocking(Dispatchers.Default) {
        val results = mutableListOf<String>()
        var leaving: Job? = null

        /** Works out a result for itself, and holds the host there until every guest has said one. */
        suspend fun result() {
            val place = room.place.first()
            val places = place.link!!.snapshots.first().outcome!!.places
            results += "Result: " + places.withIndex().joinToString { (at, seats) -> "${at + 1}. " + seats.joinToString(" and ") { place.players[it.index] } }
            place.players.drop(1).forEach { awaitLast(it, "Result") }

            // Cy leaves on the first, and the host is held until that line is down
            if (results.size == 1) {
                leaving!!.cancel()
                room.place.first { it.away.isNotEmpty() }
            }
        }

        val partings = withTimeout(60_000) {
            hostOverSocket(room::serve, port = freePort()) { port ->
                coroutineScope {
                    fun visit(name: String) = async { visitOverSocket("127.0.0.1", port) { line -> playAsGuest(line, name, Duration.ZERO) { say(name, it) } } }

                    launch {
                        playAsHost(room, players = 3, pause = Duration.ZERO, rest = Duration.ZERO) {
                            if (it.startsWith("Result")) runBlocking { result() }
                            say("Ann", it)
                        }
                    }

                    // Each comes only once the host has seen a table without them, which is the moment not to deal
                    awaitLast("Ann", "At the table: Ann")
                    val bea = visit("Bea")
                    awaitLast("Ann", "At the table: Ann, Bea")
                    leaving = visit("Cy")
                    said.getValue("Ann").first { it.last() == "At the table: Ann, Bea" && results("Ann").size == 1 }

                    awaitAll(bea, visit("Dee"))
                }
            }
        }

        assertEquals(
            listOf("At the table: Ann", "At the table: Ann, Bea", "At the table: Ann, Bea, Cy", "Dealt a game", results[0]) +
                listOf("At the table: Ann, Bea", "At the table: Ann, Bea, Dee", "Dealt a game", results[1], "Closed the table"),
            said.getValue("Ann").value,
        )
        assertEquals(listOf(results, results.take(1), results.drop(1)), listOf("Bea", "Cy", "Dee").map(::results))
        assertEquals(listOf(Parting.ENDED, Parting.ENDED), partings)
        for (guest in listOf("Bea", "Dee")) {
            assertEquals("Left: ENDED", said.getValue(guest).value.last())
        }
    }
}
