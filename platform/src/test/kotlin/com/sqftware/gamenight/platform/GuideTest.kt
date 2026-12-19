package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import org.junit.Assert.assertEquals
import org.junit.Test

class GuideTest {
    private val jokers = RuleOption.Switch("jokers", "Jokers", default = false)
    private val game = object : Game<Countdown.State> by Countdown {
        override val options = listOf(jokers, Countdown.startOption)
    }

    @Test
    fun aGuideHoldsHowTheGameIsPlayedAndEveryHouseRuleAsTheTableChoseIt() {
        val chosen = Rules.DEFAULT.with(jokers, true).with(Countdown.startOption, 5)

        assertEquals(
            Guide(Countdown.howToPlay(Rules.DEFAULT), listOf(HouseRule.Switch("Jokers", on = false), HouseRule.Pick("Count to start from", "10")), hasExample = true),
            game.guide(Rules.DEFAULT),
        )
        assertEquals(
            Guide(Countdown.howToPlay(chosen), listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Pick("Count to start from", "5")), hasExample = true),
            game.guide(chosen),
        )
    }

    @Test
    fun aHouseRuleThatMakesNoDifferenceWithTheOthersIsLeftOut() {
        val wild = RuleOption.Switch("wild", "Wild jokers", default = false, onlyWith = Chosen(jokers) { it })
        val game = object : Game<Countdown.State> by Countdown {
            override val options = listOf(jokers, wild)
        }

        assertEquals(listOf(HouseRule.Switch("Jokers", on = false)), game.guide(Rules.DEFAULT).rules)
        assertEquals(listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Switch("Wild jokers", on = false)), game.guide(Rules.DEFAULT.with(jokers, true)).rules)
    }
}
