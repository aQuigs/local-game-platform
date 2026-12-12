package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.NeighborhoodContract
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.transport.socket.UnreachableException
import com.sqftware.gamenight.transport.socket.freePort
import java.io.IOException
import java.net.InetAddress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tables on this machine's own network, over real sockets. */
class LanNeighborhoodTest : NeighborhoodContract() {
    private val directory = TestDirectory()
    private val reached = mutableListOf<String>()
    override val neighborhood = thisMachine(
        directory,
        object : TestNetwork() {
            override suspend fun reaching(address: String, connect: suspend () -> Unit) {
                connect()
                reached += address
            }
        },
    )

    @Test
    fun aLineIsMadeOverItsTablesNetworkWhichIsHeldNoLonger() = nearby {
        openTable()

        neighborhood.visit(found()) { assertEquals(listOf("127.0.0.1"), reached) }
    }

    @Test
    fun aTableNoVisitCanReachLeavesTheListAndIsStillThereToComeBackTo() = nearby {
        val tables = neighborhood.tables.stateIn(this)

        // What a host that has gone out of range leaves behind: its sign goes on being found, and nothing answers there
        launch { directory.announce(sign, freePort()) }
        val table = tables.first { it.isNotEmpty() }.single()

        assertUnreachable(table)
        tables.first { it.isEmpty() }

        val again = runCatching { neighborhood.visit(table) { } }
        assertTrue("it is tried again, not given up as never found: $again", again.exceptionOrNull() is UnreachableException)

        assertEquals("a table found afresh is listed again", table, found())
    }

    @Test
    fun aTableFoundBeforeTheAppWasLastClosedIsReachedAtItsAddress() = nearby {
        val asked = mutableListOf<String>()
        val reopened = thisMachine(
            network = object : TestNetwork() {
                override suspend fun reaching(address: String, connect: suspend () -> Unit) {
                    asked += address
                    throw IOException("there is nothing there")
                }
            },
        )

        runCatching { reopened.visit(OpenTable("found:ann", sign, at = "10.0.2.2")) { } }

        assertEquals(listOf("10.0.2.2"), asked)
    }

    @Test
    fun aTableOpenedAgainAsSoonAsItClosedIsTypedTheSame() = nearby {
        suspend fun typed() = neighborhood.open(hung, room::serve) { typed ->
            neighborhood.visit(found()) { line -> line.send("hello") }
            typed.value
        }

        assertEquals(typed(), typed())
    }

    /** As on mobile data, where a table is for friends elsewhere. */
    @Test
    fun aTableThatCannotBeAnnouncedIsOpenAllTheSameAndIsFoundOnceItCanBe() = nearby {
        var refusals = 2
        val late = thisMachine(object : TableDirectory by directory {
            override suspend fun announce(sign: Sign, port: Int): Nothing = if (refusals-- > 0) throw SecurityException("not allowed") else directory.announce(sign, port)
        })

        late.open(hung, room::serve) {
            late.visit(late.tables.first { it.isNotEmpty() }.single()) { line -> line.send("hello") }
        }
    }

    @Test
    fun aHostWhoseTableWasOpenBeforeItsWifiIsToldWhatToTypeThere() = nearby {
        val links = MutableStateFlow(emptyList<Link>())
        val moving = thisMachine(directory, object : TestNetwork() {
            override fun links() = links.value
        })

        moving.open(hung, room::serve) { typed ->
            assertEquals(emptyList<String>(), typed.value)

            links.value = listOf(Link(Link.Kind.SHARED, listOf(InetAddress.getByName("192.168.1.23"))))
            assertEquals("192.168.1.23", LanAddress.read(typed.first { it.isNotEmpty() }.single())?.host)
        }
    }

    @Test
    fun tablesThatCannotBeLookedForFailAsEveryNeighborhoodDoes() = nearby {
        val refused = thisMachine(object : TableDirectory by directory {
            override val sightings: Flow<Sighting> = flow { throw SecurityException("not allowed") }
        })

        assertTrue(runCatching { refused.tables.toList() }.exceptionOrNull() is IOException)
    }
}
