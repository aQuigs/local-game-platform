package com.sqftware.gamenight.table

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
    fun aChoiceNotEnoughForThePlayersGivesWayToTheFirstThatIs() {
        val decks = RuleOption.Pick("decks", "Decks", choices = listOf(1, 2, 3), default = 1, most = mapOf(1 to 4, 2 to 6))
        fun fitted(players: Int, rules: Rules = Rules.DEFAULT) = rules.fitted(listOf(jokers, decks), players)[decks]

        assertEquals(listOf(1, 2, 2, 3), listOf(4, 5, 6, 7).map { fitted(it) })
        assertEquals(3, fitted(5, Rules.DEFAULT.with(decks, 3)))
        assertEquals(listOf(null, 4), listOf(4, 5).map { decks.limit(1, it) })
    }

    @Test
    fun aSwitchOnlyForFewPlayersIsOffForMore() {
        val buried = RuleOption.Switch("buried", "Buried", default = false, most = 2)
        fun fitted(players: Int) = Rules.DEFAULT.with(buried, true).fitted(listOf(buried), players)[buried]

        assertEquals(listOf(true, false), listOf(2, 3).map(::fitted))
        assertEquals(listOf(null, 2, null), listOf(buried.limit(true, 2), buried.limit(true, 3), buried.limit(false, 3)))
    }

    @Test
    fun rulesAreEqualWhenTheyChoseTheSame() {
        assertEquals(Rules.DEFAULT.with(stake, 1), Rules.DEFAULT.with(stake, 1))
        assertEquals(Rules.DEFAULT, Rules.DEFAULT.with(stake, 1).with(stake, 3))
        assertEquals("${Rules.DEFAULT.with(stake, 1).with(jokers, true)}", "${Rules.DEFAULT.with(jokers, true).with(stake, 1)}")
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
