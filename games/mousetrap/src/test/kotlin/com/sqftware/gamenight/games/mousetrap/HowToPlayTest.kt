package com.sqftware.gamenight.games.mousetrap

import org.junit.Assert.assertEquals
import org.junit.Test

class HowToPlayTest {
    @Test
    fun aBucketTippedBackIsTooFirmAndALevelOneIsNot() {
        val shown = howToPlay.single { it.title == "Setting the trap" }.shows

        assertEquals(listOf(false, true), shown?.scenes?.map { it.isAllowed })
    }
}
