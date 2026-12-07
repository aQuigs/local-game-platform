package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class HouseRulesTest {
    private val start = Countdown.startOption

    private fun startSaved(store: KeyValueStore) = HouseRules(store)[Countdown][start]

    @Test
    fun aGameNeverStartedHasItsDefaults() = assertEquals(start.default, startSaved(TestStore()))

    @Test
    fun aGamesRulesAreStillThereTheNextTimeTheAppRuns() {
        val store = TestStore()

        HouseRules(store)[Countdown] = Rules.DEFAULT.with(start, 21)

        assertEquals(21, startSaved(store))
    }

    @Test
    fun aChoiceItsGameNoLongerOffersIsTheDefaultAgain() = assertEquals(start.default, startSaved(TestStore(start.key to "9")))
}
