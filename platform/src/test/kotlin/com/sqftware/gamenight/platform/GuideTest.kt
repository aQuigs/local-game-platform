package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid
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
            Guide(Countdown.howToPlay(Rules.DEFAULT).map { it.says }, listOf(HouseRule.Switch("Jokers", on = false), HouseRule.Pick("Count to start from", "10")), hasExample = true),
            game.guide(Rules.DEFAULT),
        )
        assertEquals(
            Guide(Countdown.howToPlay(chosen).map { it.says }, listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Pick("Count to start from", "5")), hasExample = true),
            game.guide(chosen),
        )
    }

    @Test
    fun aGuideSaysInWordsWhatThePicturesShowButForItsGoalWhichIsAlsoReadByItself() {
        val lesson = Lesson("Count down.", title = "Your turn", Illustration(listOf(Scene(laid(emptyList()))), "From 5 to 4."))
        val game = object : Game<Countdown.State> by Countdown {
            override fun howToPlay(rules: Rules) = listOf(lesson, lesson)
        }

        assertEquals(listOf("Count down.", "Your turn: Count down. From 5 to 4."), game.guide(Rules.DEFAULT).howToPlay)
    }

    @Test
    fun aGuideHasTheNotesOfItsCardsByTheirNames() {
        val print = Print.entries.first()
        val game = object : Game<Countdown.State> by Countdown {
            override fun notes(rules: Rules) = mapOf(print to listOf("Aces don't count."))
        }

        assertEquals(mapOf(print.name to listOf("Aces don't count.")), game.guide(Rules.DEFAULT).notes)
    }

    @Test
    fun aHouseRuleThatMakesNoDifferenceWithTheOthersIsLeftOut() {
        val wild = RuleOption.Switch("wild", "Wild jokers", default = false, onlyWith = { it[jokers] })
        val game = object : Game<Countdown.State> by Countdown {
            override val options = listOf(jokers, wild)
        }

        assertEquals(listOf(HouseRule.Switch("Jokers", on = false)), game.guide(Rules.DEFAULT).rules)
        assertEquals(listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Switch("Wild jokers", on = false)), game.guide(Rules.DEFAULT.with(jokers, true)).rules)
    }
}
