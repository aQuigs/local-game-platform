package com.sqftware.gamenight.games.foursouls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rooms, where no situation of the other version says it. */
class RoomsTest {
    @Test
    fun aRoomIsLeftOnlyWhereAMonsterDied() = played(monsters = "fly dip", room = "spider_webs", rooms = "maggys_blessing").run {
        endsTurn()
        assertEquals("nothing died", You, table.active)
        assertTrue(isThere("spider_webs"))

        kills("fly")
        endsTurn()
        assertEquals("A monster died: leave this room?", table.asked?.question?.says)
        answers("Stay")
        goesOn()
        assertTrue(isThere("spider_webs"))

        kills("dip")
        endsTurn()
        answers("Leave")
        assertEquals(listOf("spider_webs"), discarded(Stock.ROOMS))
        assertTrue(isThere("maggys_blessing"))
        assertEquals("its health is there at once", 3, You.health)
    }

    @Test
    fun whatARoomDoesIsUpToWhoeverTurnItIs() = played(room = "blood_donation").run {
        assertTrue("blood_donation" in table.uses(Me).map { it.card.id })
        assertFalse("blood_donation" in table.uses(You).map { it.card.id })

        endsTurn()
        assertTrue("blood_donation" in table.uses(You).map { it.card.id })
    }

    @Test
    fun aRoomThatComesAsTheTurnEndsIsNotUsedInIt() = played(room = "beggar").run {
        fun Table.withRoom() = laid(Copy(card("blood_donation")), Spot.Slot(Stock.ROOMS, 0)).second

        assertEquals(listOf("blood_donation"), table.withRoom().uses(Me).map { it.card.id })
        assertEquals(emptyList<Thing>(), table.copy(turn = Turn(Me, Phase.END)).withRoom().uses(Me))
    }

    @Test
    fun blindRageHasTheDeckAttackedOnce() = played(room = "blind_rage", deck = "fly").run {
        assertFalse(Action.Declares(Declaration.END) in table.actions(Me))
        assertEquals(listOf(Target.OfStock(Stock.MONSTERS)), table.attackable())

        Me.does(Action.Declares(Declaration.ATTACK))
        goesOn()
        answers(Stock.MONSTERS)
        answers("dip")
        goesOn()
        strikes(6)
        assertTrue(Action.Declares(Declaration.END) in table.actions(Me))
    }

    /** The one it adds is besides the one that adds it. */
    @Test
    fun bloodLustHasTwoAttacksMade() = played(room = "blood_lust_r", monsters = "fly dip", deck = "clotty").run {
        for (monster in listOf("fly", "dip")) {
            assertFalse(Action.Declares(Declaration.END) in table.actions(Me))
            kills(monster)
        }

        assertEquals(0, table.attacksLeft)
        assertTrue(Action.Declares(Declaration.END) in table.actions(Me))
    }

    /** Turning a character sideways for a loot card is an ability too. */
    @Test
    fun shadowOfFamineAllowsOneOfEach() = played(room = "shadow_of_famine", hands = listOf("a_penny a_nickel", "two_cents three_cents"), items = listOf("mr_boom", "jawbone")).run {
        Me.plays("a_penny")
        goesOn()
        assertFalse("one loot card", table.mayPlayLoot(Me))

        Me.uses("mr_boom", "dip")
        assertEquals("a card or an ability", setOf(true), setOf(table.mayPlayLoot(You), table.uses(You).isNotEmpty()))
        You.plays("two_cents")
        assertFalse(table.mayPlayLoot(You) || table.uses(You).isNotEmpty())
    }

    @Test
    fun socialGoalsStaysUntilFourAreMet() = played(room = "social_goals", rooms = "beggar", hands = listOf("a_penny"), items = listOf("broken_remote mr_boom"), cents = 6).run {
        assertTrue(Action.Gives(You, 6) in table.actions(Me))
        Me.does(Action.Gives(You, 6))
        Me.plays("a_penny")
        goesOn()
        assertEquals(listOf(1, 0, 1, 0, 0), thing("social_goals").tally)
        assertEquals(1, thing("social_goals").goalsMet)

        Me.uses("mr_boom", "dip")
        assertFalse("nothing may put it into discard", thing("social_goals").target in table.asked?.question?.options.orEmpty())
        answers("No")
        goesOn()

        table = table.with(thing("social_goals").number) { copy(tally = listOf(4, 3, 1, 3, 2)) }.with(Me) { copy(played = -1, hand = listOf(Copy(card("two_cents")))) }
        Me.plays("two_cents")
        goesOn()
        assertEquals("2 treasures each", listOf("breakfast", "breakfast"), You.items())
        assertFalse(thing("social_goals").isStuck)
    }

    @Test
    fun everyoneElseMayHelpFightGus() = played(players = 4, room = "gus", rooms = "beggar").run {
        table = table.with(Third) { copy(isDead = true) }
        attacks("gus")
        for (number in listOf(5, 2)) {
            assertFalse("the dead don't", table.waitsFor == setOf(Third))
            nextRolls(number)
            answers("Roll")
            goesOn()
        }

        assertEquals(listOf(You), table.turn.fight?.helpers)
    }

    private fun Played.kills(monster: String) {
        attacks(monster)
        strikes(6)
    }

    @Test
    fun gusPaysEveryoneAndIsDoneWith() = played(players = 3, room = "gus", rooms = "beggar").run {
        table = table.with(thing("gus").number) { copy(hurt = 8) }
        attacks("gus")
        repeat(2) { nextRolls(1); answers("Roll"); goesOn() }
        strikes(6)
        val had = listOf(Me, You, Third).map { it.items() }

        assertEquals(List(3) { listOf("breakfast") }, had)
        assertEquals(1, table.score(Me))
        assertFalse(thing("gus") in table.bodies)
    }

    /** As the rules have it, damage to someone without health sets things off as well. */
    @Test
    fun cardsThatSetEachOtherOffComeToAnEnd() = played(room = "laser_eye", hands = listOf("a_penny a_penny"), items = listOf("fanny_pack bag_o_trash"), cents = 4).run {
        Me.uses("bag_o_trash", "Loot 1")
        goesOn()

        assertTrue(table[Me].isDead)
        assertEquals(2 + 1 + Table.ROUNDS, Me.hand().size)
    }

    @Test
    fun withoutTheRuleThereIsNoneOfIt() = played(items = listOf("potato_peeler")).run {
        assertEquals(emptyList<Thing>(), table.rooms)
        Me.uses("potato_peeler")
        goesOn()
        assertEquals(setOf(Stock.LOOT, Stock.TREASURE, Stock.MONSTERS), table.piles.keys)
    }
}
