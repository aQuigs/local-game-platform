package com.sqftware.gamenight.games.foursouls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FightTest {
    @Test
    fun aRollThatHitsHurtsTheMonsterAndOneThatMissesItsAttacker() = played(monsters = "fatty dip").run {
        attacks("fatty")
        strikes(thing("fatty").card.dice)
        assertEquals(listOf(2, thing("fatty").card.health - 1), listOf(Me.health, health("fatty")))

        strikes(1)
        assertEquals(1, Me.health)
    }

    @Test
    fun theHardestBossKillsWithOneMiss() = played(monsters = "the_lamb dip").run {
        attacks("the_lamb")
        strikes(1)

        assertEquals(You, table.active)
        assertEquals("their loot card and 1¢ lost", 2, Me.cents)
    }

    @Test
    fun aKilledMonsterPaysAndItsSlotIsFilled() = played(monsters = "dip fatty", cents = 0).run {
        attacks("dip")
        strikes(6)

        assertNull(table.turn.fight)
        assertEquals("fly", table.monsters.first().card.id)
        assertEquals(listOf("dip"), discarded(Stock.MONSTERS))
        assertEquals(card("dip").rewards.first { it.of == Prize.CENTS }.many, Me.cents)
        assertFalse(Action.Declares(Declaration.ATTACK) in table.actions(Me))
    }

    @Test
    fun aBossIsTheSoulOfWhoeverTurnItIs() = played(monsters = "monstro dip", hands = listOf("", "gold_bomb")).run {
        table = table.with(thing("monstro").number) { copy(hurt = 3) }
        Me.does(Action.Declares(Declaration.END))
        You.plays("gold_bomb", "monstro")
        goesOn()

        assertEquals(1, table.score(Me))
        assertEquals(9, Me.cents)
    }

    @Test
    fun aRewardThatIsRolledComesWithTheRoll() = played(monsters = "dinga dip", cents = 0).run {
        assertNull(card("dinga").rewards.single().many)
        table = table.with(thing("dinga").number) { copy(hurt = 2) }

        attacks("dinga")
        strikes(5)
        nextRolls(4)
        answers("Roll")
        goesOn()
        assertEquals(4, Me.cents)
    }

    @Test
    fun aRewardIsDoubledWhereItsCardSaysSo() = played(monsters = "dinga dip", cents = 0).run {
        table = table.with(thing("dinga").number) { copy(hurt = 2) }

        attacks("dinga")
        strikes(6)
        nextRolls(4)
        answers("Roll")
        goesOn()
        assertEquals(8, Me.cents)
    }

    /** The monster first, so that it still pays, and then its attacker. */
    @Test
    fun bothMayDie() = played(monsters = "dip fatty", hands = listOf("", "bomb bomb"), items = listOf("golden_razor_blade meat"), cents = 5).run {
        table = table.with(Me.target) { copy(hurt = 1) }
        attacks("dip")
        attackRoll(6)
        sees()
        table = Doing(table, Cause(Me)).apply { kill(Me.target); kill(thing("dip").target) }.table.settled()

        assertEquals(listOf(Me.target, thing("dip").target), waiting.filterIsInstance<Waiting.Dying>().map { it.who })
        okay()
        assertEquals("paid before the other death", 5 + 1, Me.cents)
        assertTrue(waiting.none { it is Waiting.Roll })
        goesOn()
        answers("meat")
        goesOn()

        assertEquals(You, table.active)
        assertEquals(5, Me.cents)
    }

    @Test
    fun whatStillWaitsOfAFightGoesWithIt() = played(monsters = "dip fatty", hands = listOf("", "bomb")).run {
        attacks("dip")
        attackRoll(1)
        You.plays("bomb", "dip")
        goesOn()

        assertEquals(2, Me.health)
        assertNull(table.turn.fight)
    }

    @Test
    fun aMonsterFromTheDeckCoversOneUntilItIsGone() = played(monsters = "gurdy dip", deck = "clotty").run {
        attacks(Stock.MONSTERS, "gurdy")
        assertEquals(listOf("clotty", "dip"), table.monsters.map { it.card.id })
        assertEquals(thing("clotty").number, table.turn.foe)

        repeat(card("clotty").health) { strikes(6) }
        assertEquals(listOf("gurdy", "dip"), table.monsters.map { it.card.id })
    }

    @Test
    fun anEventFromTheDeckUsesUpTheAttackAndCoversNothing() = played(monsters = "gurdy dip", deck = "chest", cents = 0).run {
        table.active.does(Action.Declares(Declaration.ATTACK))
        goesOn()
        answers(Stock.MONSTERS)
        answers("gurdy")
        goesOn()
        nextRolls(6)
        answers("Roll")
        goesOn()

        assertEquals(6, Me.cents)
        assertEquals(listOf("gurdy", "dip"), table.monsters.map { it.card.id })
        assertEquals(listOf("chest"), discarded(Stock.MONSTERS))
        assertFalse(Action.Declares(Declaration.ATTACK) in table.actions(Me))
    }

    @Test
    fun anEventThatFillsASlotHappensAndTheNextCardFillsIt() = played(monsters = "dip fatty", deck = "troll_bombs", hands = listOf("bomb")).run {
        Me.plays("bomb", "dip")
        goesOn()

        assertEquals("dead of the Troll Bombs", You, table.active)
        assertEquals(listOf("fly", "fatty"), table.monsters.map { it.card.id })
    }

    @Test
    fun aCurseIsGivenToAPlayerWhoHasItUntilTheyDie() = played(monsters = "dip fatty", deck = "curse_of_pain", hands = listOf("bomb")).run {
        Me.plays("bomb", "dip")
        goesOn()
        answers(You)
        goesOn()
        assertEquals(listOf("maggy", "curse_of_pain"), table.things(You).map { it.card.id })

        endsTurn()
        assertEquals(1, You.health)
        table = Doing(table, Cause(You)).apply { kill(You.target) }.table.settled()
        goesOn()
        assertEquals(listOf("maggy"), table.things(You).map { it.card.id })
        assertTrue("curse_of_pain" in discarded(Stock.MONSTERS))
    }

    /** Which its player does before the first roll. */
    @Test
    fun whatIsSaidOfAnAttackHappensBeforeItsFirstRoll() = played(monsters = "pride dip", hands = listOf("", "a_penny a_nickel a_dime")).run {
        Me.does(Action.Declares(Declaration.ATTACK))
        goesOn()
        answers("pride")
        answers(You)
        goesOn()
        answers("a_penny")
        answers("a_dime")
        goesOn()

        assertEquals(listOf("a_nickel"), You.hand())
        assertTrue(Action.RollsAttack in table.actions(Me))
    }

    /** As to heal or to throw a bomb. */
    @Test
    fun whoeverAttacksMayPlayBeforeEachRoll() = played(monsters = "fatty dip", hands = listOf("bomb")).run {
        attacks("fatty")
        Me.plays("bomb", "fatty")
        goesOn()

        assertEquals(card("fatty").health - 1, health("fatty"))
        assertTrue(Action.RollsAttack in table.actions(Me))
        assertFalse(Action.Declares(Declaration.END) in table.actions(Me))
    }

    @Test
    fun onlyTheFirstRollHasTheFirstRollsBonus() = played(monsters = "gurdy dip", items = listOf("champion_belt")).run {
        val most = card("gurdy").health
        attacks("gurdy")
        strikes(6)
        assertEquals(most - 2, health("gurdy"))
        strikes(6)
        assertEquals(most - 3, health("gurdy"))
    }
}
