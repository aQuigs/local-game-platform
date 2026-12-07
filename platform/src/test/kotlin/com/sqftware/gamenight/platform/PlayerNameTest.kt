package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerNameTest {
    private val store = TestStore()
    private val saved get() = SavedPlayerName(store, device = "Pixel 8")

    @Test
    fun aPlayerGoesByTheDevicesNameUntilTheyChooseOne() {
        assertEquals(PlayerName("Pixel 8", isChosen = false), saved.current)

        saved.choose("  Ann  ")

        assertEquals(PlayerName("Ann", isChosen = true), saved.current)
    }

    @Test
    fun aPlayerWhoClearsTheirNameGoesByTheDevicesAgain() {
        saved.choose("Ann")
        saved.choose("   ")

        assertEquals(PlayerName("Pixel 8", isChosen = false), saved.current)
    }
}
