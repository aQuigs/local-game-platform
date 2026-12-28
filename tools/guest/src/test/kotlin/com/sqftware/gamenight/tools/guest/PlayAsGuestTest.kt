package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.connectedLines
import com.sqftware.gamenight.platform.join
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.notDone
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayAsGuestTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestPlaysOnWhenAnotherDropsOut() = runTest {
        val room = Room(War, host = "Ann", seeds = { 4 })
        val (hostEnd, guestEnd) = connectedLines()
        val said = mutableListOf<String>()
        backgroundScope.launch { room.serve(hostEnd) }
        backgroundScope.launch { playAsGuest(guestEnd, "Bea", Duration.ZERO, said::add) }
        val cy = backgroundScope.join(room, "Cy")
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestTypesAgainWhenWhatItTypedIsRefused() = runTest {
        val asked = Snapshot(1, TableView(emptyList()), listOf(Move.Write("Offer", 1, 3, signs = "123", letters = false)), offeredSince = 1, toAct = setOf(Seat(0)), outcome = null)
        val link = object : SeatLink {
            override val seat = Seat(0)
            override val snapshots = MutableStateFlow(asked)
            val typed = mutableListOf<Move>()

            override fun play(move: Move, seen: Int) {
                typed += move
                if (seen < 3) snapshots.value = asked.copy(version = seen + 1)
            }
        }

        backgroundScope.launch { link.playEachOffer(listOf("Bea"), Duration.ZERO, Random(1)) {} }
        runCurrent()

        assertEquals(3, link.typed.size)

        advanceTimeBy(3.seconds)

        assertEquals("also where it hears nothing of that", 4, link.typed.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestAnswersWhatItLetBeOnceItsTurnComes() = runTest {
        val waiting = Snapshot(1, TableView(emptyList()), listOf(notDone), offeredSince = 1, toAct = setOf(Seat(1)), outcome = null)
        val link = object : SeatLink {
            override val seat = Seat(0)
            override val snapshots = MutableStateFlow(waiting)
            val played = mutableListOf<Move>()

            override fun play(move: Move, seen: Int) {
                played += move
            }
        }

        backgroundScope.launch { link.playEachOffer(listOf("Ann", "Bea"), Duration.ZERO, Random(1)) {} }
        runCurrent()
        val before = link.played.toList()
        link.snapshots.value = waiting.copy(version = 2, toAct = setOf(Seat(0)))
        runCurrent()

        assertEquals(emptyList<Move>(), before)
        assertEquals(waiting.moves, link.played)

        val offered = link.snapshots.value
        link.snapshots.value = offered.copy(moves = emptyList(), hold = Hold(setOf(Seat(1))))
        runCurrent()
        link.snapshots.value = offered
        runCurrent()

        assertEquals("again, as a move made while the game held was refused", waiting.moves + waiting.moves, link.played)
    }
}
