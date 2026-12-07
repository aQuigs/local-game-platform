package com.sqftware.gamenight.platform

import java.io.IOException
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stand-in for a network has to behave as one, or what is tested against it is tested against nothing. */
class TestNeighborhoodTest : NeighborhoodContract() {
    override val neighborhood = TestNeighborhood()

    @Test
    fun aLineThatIsCutLeavesTheTableOpenToComeBackTo() = nearby {
        openTable()
        val (bea, visit) = visiting(found())
        bea.place()

        neighborhood.cutLines()
        visit.join()
        assertEquals(Parting.LOST, bea.parted())

        // The host learns of the cut on a thread of its own, and until it has, Bea still holds her seat
        room.place.first { it.players == listOf("Ann") }

        val (again) = visiting(found(), "Bea again")
        assertEquals(listOf("Ann", "Bea again"), again.place().players)
    }

    @Test
    fun aTableCanBeMadeImpossibleToOpen() = nearby {
        neighborhood.cannotOpen = true

        val opening = runCatching { neighborhood.open(sign, room::serve) {} }

        assertTrue("$opening", opening.exceptionOrNull() is IOException)
        assertEquals(emptyList<OpenTable>(), neighborhood.tables.first())
    }

    @Test
    fun aTableCanBeMadeImpossibleToReach() = nearby {
        openTable()
        neighborhood.cannotReach = true

        assertUnreachable(found())
        assertUnreachable(neighborhood.tableAt("10.0.0.1")!!)
    }
}
