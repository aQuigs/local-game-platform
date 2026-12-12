package com.sqftware.gamenight

import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.platform.Pace
import org.junit.Assert.assertEquals
import org.junit.Test

class LeftGameTest {
    private val ticks = ArrayDeque<() -> Unit>()
    private val model = testModel(pace = Pace { _, next -> ticks += next })

    private fun tick() = ticks.removeFirst()()

    @Test
    fun theClockOfAGameOnThisPhoneStopsOnceItIsLeft() {
        model.setUp(Solitaire, players = 1)
        model.deal(model.screen as Screen.Setup)
        tick()
        assertEquals("it goes on", 1, ticks.size)

        model.home()
        tick()
        assertEquals(0, ticks.size)
    }
}
