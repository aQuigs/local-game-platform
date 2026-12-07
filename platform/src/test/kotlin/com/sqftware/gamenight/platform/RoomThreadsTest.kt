package com.sqftware.gamenight.platform

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Test

/** A room on real threads, as an adapter runs it: every guest's line is served at once, while the host's screen deals. */
class RoomThreadsTest {
    private val wire = Wire(version = 1, Int.serializer(), Int.serializer())

    /** Runs [attempt] over and over, since a race shows only now and then. Each gets a scope of its own for its lines. */
    private fun manyTimesOnThreads(attempt: suspend (lines: CoroutineScope) -> Unit) = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) {
            repeat(300) {
                val lines = CoroutineScope(Dispatchers.Default + Job())

                try {
                    attempt(lines)
                } finally {
                    lines.cancel()
                }
            }
        }
    }

    @Test
    fun guestsArrivingAtTheSameMomentEachGetASeatOfTheirOwnOrAreToldTheTableIsFull() = manyTimesOnThreads { lines ->
        val room = Room(Countdown, wire, host = "Ann")
        val guests = List(6) { lines.join(room, wire, "Guest $it") }

        val table = room.place.first { it.players.size == 3 }.players
        val answers = guests.map { guest -> guest.guest.visit.first { it.parted != null || it.place?.players == table } }

        assertEquals(4, answers.count { it.parted == Parting.FULL })
        assertEquals(setOf(Seat(1), Seat(2)), answers.mapNotNull { it.place?.seat }.toSet())
        for ((guest, answer) in answers.withIndex()) {
            answer.place?.let { assertEquals("Guest $guest", table[it.seat.index]) }
        }
    }

    @Test
    fun aGuestComingBackJustAsItsOldLineDropsAlwaysEndsUpInItsSeat() = manyTimesOnThreads { lines ->
        val room = Room(Countdown, wire, host = "Ann", seeds = { 0 })
        val bea = lines.join(room, wire, "Bea")
        val key = bea.guest.visit.first { it.key != null }.key
        room.deal(Rules.DEFAULT)
        bea.link()

        lines.launch { bea.guestEnd.close() }
        val back = lines.join(room, wire, "Bea", key)
        room.hostLink().play(2, seen = 0)

        assertEquals(listOf(1, 2), back.link().snapshots.first { it.view == 8 }.moves)
        assertEquals(Seat(1), back.place().seat)
    }

    @Test
    fun guestsArrivingJustAsTheHostDealsAreEachDealtInOrToldAGameIsUnderWay() = manyTimesOnThreads { lines ->
        val wire = Wire(version = 1, Unit.serializer(), Int.serializer())
        val room = Room(AllReady, wire, host = "Ann")
        val guests = List(7) { lines.join(room, wire, "Guest $it") }

        // The host deals as soon as it may, so that the deal lands among the guests still arriving
        room.place.first { it.players.size >= 2 }
        room.deal(Rules.DEFAULT)

        val answers = guests.map { guest -> guest.guest.visit.first { it.parted != null || it.place?.link != null } }
        val dealtIn = room.place.first { it.link != null }.players.size - 1

        assertEquals(dealtIn, answers.count { it.place?.link != null })
        assertEquals(guests.size - dealtIn, answers.count { it.parted == Parting.UNDER_WAY })
    }
}
