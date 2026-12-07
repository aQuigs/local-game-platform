package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.connectedLines
import com.sqftware.gamenight.platform.join
import kotlin.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayAsGuestTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestPlaysOnWhenAnotherDropsOut() = runTest {
        val room = Room(War, CardWire, host = "Ann", seeds = { 4 })
        val (hostEnd, guestEnd) = connectedLines()
        val said = mutableListOf<String>()
        backgroundScope.launch { room.serve(hostEnd) }
        backgroundScope.launch { playAsGuest(guestEnd, "Bea", Duration.ZERO, said::add) }
        val cy = backgroundScope.join(room, CardWire, "Cy")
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
}
