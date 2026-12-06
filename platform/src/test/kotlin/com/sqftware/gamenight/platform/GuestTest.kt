package com.sqftware.gamenight.platform

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** A guest against a host that says whatever a test has it say. */
class GuestTest {
    private val wire = Wire(version = 1, Int.serializer(), Int.serializer())
    private val lines = connectedLines()
    private val host = lines.first
    private val guest = Guest(lines.second, wire)
    private val seated = FromHost.Seated("Countdown", listOf("Ann", "Bea"), Seat(1), key = "k", match = 1)

    private fun TestScope.visiting(): Job = backgroundScope.launch { guest.join("Bea") }

    @Test
    fun aGoodbyeIsTheLastThingItListensFor() = runTest {
        val visiting = visiting()

        host.send(FromHost.Parted(Parting.FULL).written())
        visiting.join()

        assertEquals(Parting.FULL, guest.visit.value.parted)
    }

    @Test
    fun aTableItCannotReadIsOneItsAppNeedsUpdatingFor() = runTest {
        val visiting = visiting()

        host.send(seated.written())
        host.send(FromHost.Showing(match = 1, version = 0, offeredSince = 0, emptySet(), places = null, JsonPrimitive("a card"), emptyList()).written())
        visiting.join()

        assertEquals(Parting.OTHER_VERSION, guest.visit.value.parted)
    }

    @Test
    fun whatALaterHostSaysThatItHasNotLearnedIsPassedOver() = runTest {
        visiting()

        host.send("""{"type":"dealing soon"}""")
        host.send(seated.written())

        assertEquals(Seat(1), guest.visit.first { it.place != null }.place?.seat)
    }

    @Test
    fun aLineThatGoesDownWithNothingSaidIsLost() = runTest {
        val visiting = visiting()

        host.send(seated.written())
        host.close()
        visiting.join()

        assertEquals(Visit(Place<Int, Int>(listOf("Ann", "Bea"), Seat(1), link = null), key = "k", parted = Parting.LOST), guest.visit.value)
    }
}
