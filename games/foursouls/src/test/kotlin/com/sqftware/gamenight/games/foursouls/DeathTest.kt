package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeathTest {
    private fun Played.kills(who: Seat) {
        table = Doing(table, Cause(who)).apply { kill(who.target) }.table.settled()
        goesOn()
    }

    @Test
    fun dyingCostsAnItemACardACentAndEverythingUpright() = played(items = listOf("", "mr_boom the_d6 meat"), hands = listOf("", "bomb a_penny")).run {
        kills(You)
        assertEquals("not the eternal one", setOf("mr_boom", "meat"), checkNotNull(table.asked).question.options.map { table.thing((it as Target.OfThing).number)?.card?.id }.toSet())
        answers("meat")
        answers("a_penny")
        goesOn()

        assertEquals(listOf("mr_boom", "the_d6"), You.items())
        assertEquals(listOf("bomb"), You.hand())
        assertEquals(2, You.cents)
        assertTrue(table.things(You).all { it.isUsed })
        assertEquals("still my turn", Me, table.active)
        assertTrue(table[You].isDead)
    }

    @Test
    fun whoeverDiesInTheirOwnTurnEndsIt() = played(hands = listOf("", "bomb"), items = listOf("curse_of_greed")).run {
        kills(Me)

        assertEquals(You, table.active)
        assertFalse(table[Me].isDead)
        assertEquals(2, Me.health)
    }

    @Test
    fun theDeadCannotBeHurtNorAimedAt() = played(players = 3, hands = listOf("bomb")).run {
        kills(You)
        Me.does(Action.Plays(table[Me].hand.single()))

        assertFalse(You.target in checkNotNull(table.asked).question.options)
        assertTrue(Third.target in checkNotNull(table.asked).question.options)
    }

    @Test
    fun theDeadMayBePickedWhereNobodyElseIsLeftTo() = played(items = listOf("boomerang"), hands = listOf("", "bomb bomb")).run {
        kills(You)
        answers("bomb")
        Me.uses("boomerang", You)
        goesOn()

        assertEquals(listOf("bomb"), Me.hand())
    }

    @Test
    fun aDeathMayBeCalledOffThoughItsMonsterIsGone() = played(monsters = "dip fatty", hands = listOf("bomb", "o_the_fool")).run {
        Me.plays("bomb", "dip")
        while (waiting.lastOrNull() !is Waiting.Dying) okay()
        table = Doing(table, Cause(Me)).apply { putInDiscard(thing("dip")) }.table
        You.plays("o_the_fool")
        goesOn()

        assertEquals(You, table.active)
    }

    @Test
    fun aDeathThatIsPreventedLeavesOneHealth() = played(items = listOf("", "guppys_collar meat"), hands = listOf("gold_bomb")).run {
        Me.plays("gold_bomb", You)
        goesOn()
        nextRolls(2)
        answers("Roll")
        goesOn()

        assertEquals(1, You.health)
        assertFalse(table[You].isDead)
        assertEquals(listOf("guppys_collar", "meat"), You.items())
    }

    @Test
    fun aDeathThatIsNotGoesOn() = played(items = listOf("", "guppys_collar"), hands = listOf("gold_bomb")).run {
        Me.plays("gold_bomb", You)
        goesOn()
        nextRolls(4)
        answers("Roll")
        goesOn()

        assertTrue(table[You].isDead)
        assertEquals(emptyList<String>(), You.items())
    }

    /** Its text has the active player deal the damage. */
    @Test
    fun whoeverKilledPestilenceKilledWhatThatKilled() = played(hands = listOf("bomb gold_bomb"), monsters = "pestilence sloth").run {
        table = table.with(thing("pestilence").number) { copy(hurt = 3) }.with(thing("sloth").number) { copy(hurt = 1) }
        Me.plays("bomb", "pestilence")
        goesOn()
        answers("sloth")
        answers("sloth")
        goesOn()

        assertTrue(thing("sloth").isSoul)
        assertFalse("discarded for Sloth", "gold_bomb" in Me.hand())
    }

    @Test
    fun aShieldTakesDamageBeforeAnythingElseHearsOfIt() = played(items = listOf("", "guppys_hairball swallowed_penny"), hands = listOf("soul_heart bomb")).run {
        Me.plays("soul_heart", You)
        goesOn()
        Me.plays("bomb", You)
        goesOn()

        assertEquals(2, You.health)
        assertEquals("no roll, and no penny", 3, You.cents)
        assertEquals(emptyList<Lasting>(), table.lasting)
    }

    @Test
    fun whatIsLeftOfDamageForAShieldToStopSetsNothingOffEither() = played(items = listOf("", "moms_bra guppys_hairball"), hands = listOf("soul_heart gold_bomb")).run {
        Me.plays("soul_heart", You)
        You.uses("moms_bra", You)
        goesOn()
        Me.plays("gold_bomb", You)
        goesOn()
        assertEquals("What changes the damage first?", table.asked?.question?.says)

        answers("Mom's Bra")
        goesOn()
        assertEquals(2, You.health)
    }

    @Test
    fun whoeverDoesNotSayWhatChangesDamageFirstIsHurtTheLeastAndKeepsTheMost() {
        for ((bomb, kept) in listOf("bomb" to 1, "gold_bomb" to 0)) played(items = listOf("", "moms_bra"), hands = listOf("soul_heart $bomb")).run {
            table = table.copy(seconds = 5)
            Me.plays("soul_heart", You)
            You.uses("moms_bra", You)
            goesOn()
            Me.plays(bomb, You)
            goesOn()
            table = table.timeIsUp()
            goesOn()

            assertEquals(bomb, 2, You.health)
            assertEquals(bomb, kept, table.lasting.size)
        }
    }

    @Test
    fun oneHitUsesUpOneOfTwoShieldsThatAreAlike() = played(items = listOf("", "the_poop"), hands = listOf("bomb")).run {
        table = table.with(thing("the_poop").number) { copy(counters = 2) }
        Me.plays("bomb", You)
        repeat(2) {
            You.uses("the_poop")
            sees()
        }
        goesOn()

        assertEquals(2, You.health)
        assertEquals(1, table.lasting.size)
    }

    @Test
    fun whatIsGoneIsDestroyedOnlyOnce() = played(items = listOf("chaos_card")).run {
        Me.uses("chaos_card", "Destroy an item or soul", "chaos_card")
        goesOn()

        assertEquals(listOf("chaos_card"), discarded(Stock.TREASURE))
    }

    @Test
    fun damageMayBeCutByWhoeverHasACardForIt() = played(items = listOf("", "guppys_hairball"), hands = listOf("bomb")).run {
        Me.plays("bomb", You)
        goesOn()
        nextRolls(6)
        answers("Roll")
        goesOn()

        assertEquals(2, You.health)
    }

    /** Dry Baby makes it 1 and Daddy Haunt adds 1, so it is 1 or 2, and the player it happens to picks which. */
    @Test
    fun whoeverIsHurtPicksWhatChangesItFirst() {
        fun hurt(first: String) = played(items = listOf("", "daddy_haunt dry_baby"), hands = listOf("gold_bomb")).run {
            Me.plays("gold_bomb", You)
            goesOn()
            answers(first)
            You.health
        }

        assertEquals(1, hurt("Daddy Haunt"))
        assertEquals(0, hurt("Dry Baby"))
    }

    @Test
    fun aCardPassesToAnotherAsItsPlayerDies() = played(players = 3, items = listOf("", "daddy_haunt")).run {
        table = Doing(table, Cause(You)).apply { kill(You.target) }.table.settled()
        goesOn()
        answers(Third)
        goesOn()

        assertEquals(listOf("daddy_haunt"), Third.items())
    }

    @Test
    fun whoeverTakesPenaltiesTakesThem() = played(items = listOf("shadow", "meat mr_boom"), hands = listOf("", "bomb")).run {
        kills(You)
        assertEquals(Me, table.asked?.question?.seat)
        answers("meat")
        goesOn()

        assertEquals(listOf("bomb"), Me.hand())
        assertEquals(listOf(4, 2), listOf(Me.cents, You.cents))
    }

    @Test
    fun anItemThatWouldBeDestroyedMayBecomeASoul() = played(items = listOf("", "the_chest")).run {
        kills(You)

        assertEquals(1, table.score(You))
        assertEquals(emptyList<String>(), You.items())
    }
}
