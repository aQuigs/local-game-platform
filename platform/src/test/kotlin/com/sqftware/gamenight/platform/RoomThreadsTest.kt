package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Scramble
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.takes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** A room on real threads, as an adapter runs it: every guest's line is served at once, while the host's screen deals. */
class RoomThreadsTest {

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
    fun guestsArrivingAtTheSameMomentEachGetASeatOfTheirOwnOrAPlaceInLine() = manyTimesOnThreads { lines ->
        val room = Room(Countdown, host = "Ann")
        val guests = List(6) { lines.join(room, "Guest $it") }

        val table = room.place.first { it.players.size == 3 && it.watchers.size == 4 }.players
        val answers = guests.map { guest -> guest.guest.visit.first { it.place?.players == table && it.place?.free == 0 } }

        assertEquals(4, answers.count { it.place?.watching != null })
        assertEquals(setOf(Seat(1), Seat(2)), answers.mapNotNull { it.place?.seat }.toSet())
        for ((guest, answer) in answers.withIndex()) {
            val place = checkNotNull(answer.place)
            assertEquals("Guest $guest", place.me)
        }
    }

    @Test
    fun aGuestComingBackJustAsItsOldLineDropsAlwaysEndsUpInItsSeat() = manyTimesOnThreads { lines ->
        val room = Room(Countdown, host = "Ann", seeds = { 0 })
        val bea = lines.join(room, "Bea")
        val key = bea.guest.visit.first { it.key != null }.key
        room.deal()
        bea.link()

        lines.launch { bea.guestEnd.close() }
        val back = lines.join(room, "Bea", key)
        room.hostLink().take(2, seen = 0)

        assertEquals(listOf(1, 2), back.link().snapshots.first { it.left == 8 }.takes)
        assertEquals(Seat(1), back.place().seat)
    }

    @Test
    fun guestsArrivingJustAsTheHostDealsAreEachDealtInOrWatch() = manyTimesOnThreads { lines ->
        val room = Room(Scramble, host = "Ann")
        val guests = List(7) { lines.join(room, "Guest $it") }

        // The host deals as soon as it may, so that the deal lands among the guests still arriving
        room.place.first { it.players.size >= 2 }
        room.deal()

        val answers = guests.map { guest -> guest.guest.visit.first { it.place?.link != null } }
        val dealtIn = room.place.first { it.link != null }.players.size - 1

        assertEquals(dealtIn, answers.count { it.place?.link?.seat != null })
        assertEquals(guests.size - dealtIn, answers.count { it.place?.link?.seat == null })
    }
}
