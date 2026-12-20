package com.sqftware.gamenight.games.foursouls

import org.junit.Assert.assertEquals
import org.junit.Test

class DiceTest {
    private fun Played.rolls(number: Int) {
        nextRolls(number)
        Me.plays("pills_2")
        goesOn()
        answers("Roll")
    }

    @Test
    fun aRollMayBeChangedWhileItWaits() = played(items = listOf("book_of_belial", ""), hands = listOf("pills_2", "dice_shard"), cents = 0).run {
        rolls(2)
        Me.uses("book_of_belial", "Add 1", 2)
        goesOn()

        assertEquals(7, Me.cents)
    }

    @Test
    fun aRollThatWasThrownAgainCountsAsItNowShows() = played(hands = listOf("pills_2", "dice_shard"), cents = 0).run {
        rolls(1)
        nextRolls(3)
        You.plays("dice_shard", 1)
        goesOn()

        assertEquals(7, Me.cents)
    }

    /** Once, and again only if the die was changed. */
    @Test
    fun aCardMayChangeARollAsItIsAboutToCount() = played(items = listOf("sacred_heart eye_of_greed"), hands = listOf("pills_2"), cents = 0).run {
        rolls(1)
        goesOn()
        answers("Make it a 6")
        goesOn()
        assertEquals("a 6, for which it loses 4¢ of none", 0, Me.cents)
    }

    @Test
    fun whatIsAddedToARollStaysWithinADie() = played(items = listOf("eye_of_greed"), hands = listOf("iii_the_empress pills_2"), cents = 0).run {
        Me.plays("iii_the_empress", Me)
        goesOn()
        rolls(6)
        goesOn()
        assertEquals("not a 5, nor a 7", 0, Me.cents)
    }

    @Test
    fun everyoneSeesWhatARollCountedAs() = played(items = listOf("", "eye_of_greed"), hands = listOf("iii_the_empress pills_2")).run {
        Me.plays("iii_the_empress", Me)
        goesOn()
        rolls(4)
        goesOn()
        assertEquals("a 4 that counts as a 5", 6, You.cents)
    }

    @Test
    fun whatIsLookedForOnceGoesOnceItIsFound() = played(items = listOf("crystal_ball"), hands = listOf("pills_2")).run {
        Me.uses("crystal_ball", 3)
        goesOn()
        assertEquals(1, table.lasting.size)

        rolls(3)
        goesOn()
        assertEquals(3, Me.hand().size)
        assertEquals(emptyList<Lasting>(), table.lasting)
    }
}
