package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import java.net.InetAddress
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which of the tables sighted on a network are listed, on a clock that only a test moves. */
@OptIn(ExperimentalCoroutinesApi::class)
class TablesFoundTest {
    private val sightings = Channel<Sighting>(Channel.UNLIMITED)
    private val neighborhood = thisMachine(object : TableDirectory {
        override suspend fun <T> announcing(sign: Sign, port: Int, whileAnnounced: suspend () -> T): T = whileAnnounced()

        override val sightings = this@TablesFoundTest.sightings.receiveAsFlow()
    })
    private var listed = emptyList<OpenTable>()
    private val hosts get() = listed.map { it.sign?.host }

    // How many times each table has been asked after
    private val asked = mutableMapOf<String, Int>()

    private fun listing(host: String, vararg addresses: String = arrayOf("192.168.1.23")) = Listing(Sign(host, "War"), addresses.map(InetAddress::getByName), DEFAULT_PORT)

    /** Sights [host]'s table, which answers the [answered]th time it is asked after. */
    private fun sight(host: String, answered: Int = 1) = sight(host) { listing(host).takeIf { asked[host] == answered } }

    private fun sight(host: String, answer: suspend () -> Listing?) {
        sightings.trySend(
            Sighting.Found(host) {
                asked.merge(host, 1, Int::plus)
                answer()
            },
        )
    }

    private fun looking(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch { neighborhood.tables.collect { listed = it } }
        runCurrent()

        test()
    }

    @Test
    fun aTableIsListedUntilItIsLost() = looking {
        sight("Ann")
        sight("Bea")
        runCurrent()
        assertEquals(listOf("Ann", "Bea"), hosts)

        sightings.send(Sighting.Lost("Ann"))
        runCurrent()
        assertEquals(listOf("Bea"), hosts)
    }

    @Test
    fun aTableIsAtTheSamePlaceFoundOrTyped() = looking {
        sight("Ann")
        sight("Bea") { listing("Bea").run { Listing(sign, addresses, port = 4000) } }
        runCurrent()

        assertEquals(listOf("192.168.1.23", "192.168.1.23:4000").map { neighborhood.tableAt(it)?.at }, listed.map { it.at })
    }

    @Test
    fun aSignFromAnotherDeviceIsMadeFitForAScreen() = looking {
        sight("Ann") { listing("\nAnn " + "x".repeat(200)) }
        runCurrent()

        assertEquals(listOf("Ann " + "x".repeat(20)), hosts)
    }

    @Test
    fun aTableThatDoesNotAnswerIsAskedAfterTwiceMoreWithoutKeepingOthersWaiting() = looking {
        sight("Ann", answered = 3)
        sight("Bea", answered = 4)
        sight("Cy")
        runCurrent()
        assertEquals(listOf("Cy"), hosts)

        advanceTimeBy(5.seconds)

        assertEquals(setOf("Ann", "Cy"), hosts.toSet())
        assertEquals(mapOf("Ann" to 3, "Bea" to 3, "Cy" to 1), asked)
    }

    @Test
    fun aTableIsAskedAfterAgainUntilItHasAnAddressOthersCanReach() = looking {
        sight("Ann") { listing("Ann", *if (asked["Ann"] == 1) arrayOf("fe80::1") else arrayOf("fe80::1", "192.168.1.23")) }
        runCurrent()
        assertEquals(emptyList<String>(), hosts)

        advanceTimeBy(1.seconds)
        assertEquals(listOf("Ann"), hosts)
    }

    @Test
    fun aTableLostWhileItIsAskedAfterIsAskedAfterNoMore() = looking {
        sight("Ann", answered = 2)
        sight("Bea") { awaitCancellation() }
        runCurrent()

        sightings.send(Sighting.Lost("Ann"))
        sightings.send(Sighting.Lost("Bea"))
        advanceTimeBy(5.seconds)

        assertEquals(emptyList<String>(), hosts)
        assertEquals(mapOf("Ann" to 1, "Bea" to 1), asked)
    }

    @Test
    fun aTableSightedAgainKeepsTheAnswerToItsFirstSighting() = looking {
        sight("Ann") {
            delay(1.seconds)
            listing("Ann")
        }
        sight("Ann") { null }
        advanceTimeBy(5.seconds)

        assertEquals(listOf("Ann"), hosts)
    }

    @Test
    fun aLaterLookListsOnlyWhatItFindsItself() {
        looking {
            sight("Ann")
            runCurrent()
            assertEquals(listOf("Ann"), hosts)
        }

        looking { assertEquals(emptyList<String>(), hosts) }
    }
}
