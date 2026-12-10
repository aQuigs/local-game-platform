package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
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
    fun rulesAreReadBackAsPhonesHaveAlwaysSavedThem() {
        val jokers = RuleOption.Switch("jokers", "Jokers", default = false)
        val game = object : Game<Countdown.State> by Countdown {
            override val options = listOf(jokers, start)
        }

        val saved = HouseRules(TestStore(jokers.key to "true", start.key to "21"))[game]

        assertEquals(Rules.DEFAULT.with(jokers, true).with(start, 21), saved)
    }

    @Test
    fun aChoiceItsGameNoLongerOffersIsTheDefaultAgain() = assertEquals(start.default, startSaved(TestStore(start.key to "9")))
}
