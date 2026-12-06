package com.sqftware.gamenight.platform

import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The messages as they cross a line. A change here is a change every app already out there has to follow. */
class WireTest {
    private val wire = Wire(version = 3, Int.serializer(), Int.serializer())

    @Test
    fun aGuestIsToldWhereItStandsLikeThis() {
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(1), key = "k", match = 3)

        assertEquals("""{"type":"seated","game":"War","players":["Ann","Bea"],"seat":1,"key":"k","match":3}""", seated.written())
        assertEquals(seated, readFromHost(seated.written()))
    }

    @Test
    fun aSnapshotCrossesWithEverythingItHolds() {
        val playing = Snapshot(version = 4, view = 10, moves = listOf(1, 2), offeredSince = 3, toAct = setOf(Seat(0)), outcome = null)
        val over = playing.copy(moves = emptyList(), toAct = emptySet(), outcome = Outcome(listOf(setOf(Seat(1)), setOf(Seat(0), Seat(2)))))

        assertEquals(
            """{"type":"showing","match":2,"version":4,"offeredSince":3,"toAct":[0],"places":null,"view":10,"moves":[1,2]}""",
            wire.showing(match = 2, playing).written(),
        )
        for (snapshot in listOf(playing, over)) {
            val read = readFromHost(wire.showing(match = 2, snapshot).written()) as FromHost.Showing

            assertEquals(snapshot, wire.readSnapshot(read))
        }
    }

    @Test
    fun aGuestAsksAndPlaysLikeThis() {
        assertEquals("""{"type":"join","protocol":1,"wire":3,"name":"Bea"}""", FromGuest.Join(PROTOCOL, wire.version, "Bea").written())
        assertEquals("""{"type":"play","match":2,"seen":4,"move":1}""", FromGuest.Play(match = 2, seen = 4, wire.written(1)).written())
    }

    @Test
    fun aMessageFromALaterVersionIsReadForWhatThisOneKnows() {
        assertEquals(FromHost.Parted(Parting.ENDED), readFromHost("""{"type":"parted","why":"ENDED","until":"tomorrow"}"""))
    }

    @Test
    fun whatIsNotAMessageIsNothing() {
        assertNull(readFromGuest("hello"))
        assertNull(readFromGuest("""{"type":"shuffle"}"""))
        assertNull(readFromHost("""{"type":"parted","why":"BORED"}"""))
    }
}
