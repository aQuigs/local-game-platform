package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.pickup.Pickup
import com.sqftware.gamenight.games.scattergories.Scattergories
import com.sqftware.gamenight.games.shutthebox.ShutTheBox
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.transport.lan.thisMachine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** That a night is played as it should be in each kind of [World], which goes for every game alike. */
class WorldsTest {
    /** One of turns, a race, and one where everybody writes at once. */
    private val games = listOf(ShutTheBox, Pickup, Scattergories)

    @Test
    fun aNightPlaysTheSameEveryTime() {
        val (once, again) = List(2) { Night(ShutTheBox, seed = 1, ::Shuffled).play() }

        assertEquals(once, again)
    }

    /** Or a night would show nothing of a game but how it starts. */
    @Test
    fun mostGamesAreFinished() {
        val tally = nights(ShutTheBox, first = 1, count = 10, world = ::Shuffled)

        assertTrue("$tally", tally.finished >= 5)
    }

    @Test
    fun onManyThreads() = games.forEach { nights(it, first = 1, count = 4) { Threads(TestNeighborhood()) } }

    @Test
    fun overANetwork() = games.forEach { nights(it, first = 1, count = 2) { Threads(thisMachine()) } }
}
