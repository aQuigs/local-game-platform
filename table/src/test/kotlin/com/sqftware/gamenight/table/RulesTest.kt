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
    fun pastGamesCountOnlyAsAChoiceThereIs() {
        assertThrows(IllegalArgumentException::class.java) { stake.copy(before = Before.As(4)) }
    }

    @Test
    fun aChoiceNotForSoManyPlayersGivesWayToTheFirstThatIs() {
        val decks = RuleOption.Pick("decks", "Decks", choices = listOf(1, 2, 3, 4), default = 1, most = mapOf(1 to 4, 2 to 6), least = mapOf(4 to 3))
        fun fitted(players: Int, rules: Rules = Rules.DEFAULT) = rules.fitted(listOf(jokers, decks), players)[decks]

        assertEquals(listOf(1, 2, 2, 3), listOf(4, 5, 6, 7).map { fitted(it) })
        assertEquals(3, fitted(5, Rules.DEFAULT.with(decks, 3)))
        assertEquals(listOf(1, 4), listOf(2, 3).map { fitted(it, Rules.DEFAULT.with(decks, 4)) })
        assertEquals(listOf(null, 4), listOf(4, 5).map { decks.limit(1, it) })
        assertEquals(listOf(3, null), listOf(2, 3).map { decks.limit(4, it) })
    }

    @Test
    fun aSwitchThatIsOffOnlyForAFewIsOnForMore() {
        val wide = RuleOption.Switch("wide", "Wide board", default = false, mostOff = 3)

        assertEquals(listOf(false, true, false), listOf(3, 4, null).map { Rules.DEFAULT.fitted(listOf(wide), it)[wide] })
        assertEquals(true, Rules.DEFAULT.with(wide, true).fitted(listOf(wide), players = 2)[wide])
        assertEquals(listOf(null, 3), listOf(3, 4).map { wide.limit(false, it) })
    }

    @Test
    fun aChoiceForADeviceEachGivesWayAtOneDevice() {
        val way = RuleOption.Pick("way", "Way", choices = listOf(0, 1), default = 0, most = mapOf(0 to 2), apart = setOf(1))
        val rules = Rules.DEFAULT.with(way, 1)

        assertEquals(listOf(1, 0), listOf(false, true).map { rules.fitted(listOf(way), players = 2, sharing = it)[way] })
        assertThrows(IllegalArgumentException::class.java) { way.copy(apart = setOf(0, 1)) }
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
