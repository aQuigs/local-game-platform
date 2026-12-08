package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RulesTest {
    private val stake = RuleOption.Pick("stake", "Stake", choices = listOf(1, 2, 3), default = 3)
    private val jokers = RuleOption.Switch("jokers", "Jokers", default = false)

    @Test
    fun anOptionNobodySetKeepsItsDefault() {
        assertEquals(3, Rules.DEFAULT[stake])
        assertEquals(false, Rules.DEFAULT[jokers])
    }

    @Test
    fun settingAnOptionChangesOnlyThatOptionAndOnlyInTheNewRules() {
        val rules = Rules.DEFAULT.with(stake, 1)

        assertEquals(1, rules[stake])
        assertEquals(false, rules[jokers])
        assertEquals(3, Rules.DEFAULT[stake])
    }

    @Test
    fun aChoiceTheOptionDoesNotOfferIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { Rules.DEFAULT.with(stake, 4) }
    }

    @Test
    fun rulesAreEqualWhenTheyChoseTheSame() {
        assertEquals(Rules.DEFAULT.with(stake, 1), Rules.DEFAULT.with(stake, 1))
    }

    @Test
    fun rulesWithoutRacesStayThatWayAndKeepWhatTheyChose() {
        val rules = Rules.DEFAULT.with(stake, 1).withoutRaces().with(jokers, true)

        assertEquals(listOf(true, false), listOf(Rules.DEFAULT, rules).map { it.races })
        assertEquals(1, rules[stake])
    }

    @Test
    fun anOptionNeverAnswersWithAChoiceItDoesNotOffer() {
        val sameKeyOtherType = RuleOption.Switch("stake", "Stake", default = false)
        val sameKeyOtherChoices = RuleOption.Pick("stake", "Stake", choices = listOf(10, 20), default = 10)
        val rules = Rules.DEFAULT.with(stake, 1)

        assertEquals(false, rules[sameKeyOtherType])
        assertEquals(10, rules[sameKeyOtherChoices])
    }

    @Test
    fun anOptionCannotDefaultToAChoiceItDoesNotOffer() {
        assertThrows(IllegalArgumentException::class.java) { RuleOption.Pick("stake", "Stake", choices = listOf(1, 2), default = 3) }
    }
}
