package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RulesTest {
    private val stake = RuleOption("stake", "Stake", choices = listOf(1, 2, 3), default = 3)
    private val jokers = RuleOption("jokers", "Jokers", choices = listOf(false, true), default = false)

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
    fun anOptionNeverAnswersWithAChoiceItDoesNotOffer() {
        val sameKeyOtherType = RuleOption("stake", "Stake", choices = listOf(false, true), default = false)
        val sameKeyOtherChoices = RuleOption("stake", "Stake", choices = listOf(10, 20), default = 10)
        val rules = Rules.DEFAULT.with(stake, 1)

        assertEquals(false, rules[sameKeyOtherType])
        assertEquals(10, rules[sameKeyOtherChoices])
    }

    @Test
    fun anOptionCannotDefaultToAChoiceItDoesNotOffer() {
        assertThrows(IllegalArgumentException::class.java) { RuleOption("stake", "Stake", choices = listOf(1, 2), default = 3) }
    }
}
