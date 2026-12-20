package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnTest {
    @Test
    fun aTurnPassesAndTheNextStartsWithALootCardAndEverythingUpright() = played(items = listOf("", "mr_boom")).run {
        table = table.with(thing("mr_boom").number) { copy(isUsed = true) }.with(thing("isaac").number) { copy(isUsed = true) }

        endsTurn()

        assertEquals(You, table.active)
        assertEquals(listOf("a_penny"), You.hand())
        assertFalse(thing("mr_boom").isUsed)
        assertTrue(thing("isaac").isUsed)
    }

    @Test
    fun oneLootCardIsFreeAndTheNextTurnsTheCharacterSideways() = played(hands = listOf("a_penny a_dime a_nickel")).run {
        Me.plays("a_penny")
        goesOn()
        assertFalse(thing("isaac").isUsed)

        Me.plays("a_dime")
        goesOn()
        assertTrue(thing("isaac").isUsed)
        assertEquals(14, Me.cents)

        assertTrue(table.actions(Me).none { it is Action.Plays })
    }

    @Test
    fun handsAreCutToTenAndEveryoneHealsAsTheTurnEnds() = played(hands = listOf(List(12) { "a_penny" }.joinToString(" "))).run {
        table = table.with(Me.target) { copy(hurt = 1) }.with(You.target) { copy(hurt = 1) }.with(thing("fatty").number) { copy(hurt = 1) }

        endsTurn()
        repeat(2) { answers("a_penny") }
        sees()

        assertEquals(10, Me.hand().size)
        assertEquals(listOf(2, 2, 4), listOf(Me.health, You.health, health("fatty")))
    }

    @Test
    fun whatLastsTillTheEndOfTheTurnEndsWithIt() = played(hands = listOf("vii_the_chariot")).run {
        Me.plays("vii_the_chariot", You)
        goesOn()
        assertEquals(3, You.health)

        endsTurn()
        assertEquals(2, You.health)
        assertEquals(emptyList<Lasting>(), table.lasting)
    }

    /** It takes as much of what they are hurt with it, so nobody dies of it. */
    @Test
    fun healthThatGoesAwayDoesNotKill() = played(items = listOf("breakfast"), hands = listOf("", "bomb bomb")).run {
        Me.does(Action.Declares(Declaration.ATTACK))
        You.plays("bomb", Me)
        goesOn()
        answers("dip")
        assertEquals(2, Me.health)
        goesOn()

        table = Doing(table, Cause(Me)).apply { destroy(thing("breakfast")) }.table.settled()
        assertEquals(2, Me.health)
    }

    @Test
    fun aSkippedTurnAndAnExtraOne() = played(players = 3).run {
        table = table.with(You) { copy(skips = 1) }.with(Third) { copy(extraTurns = 1) }

        endsTurn()
        assertEquals(Third, table.active)
        endsTurn()
        assertEquals(Third, table.active)
        endsTurn()
        assertEquals(Me, table.active)
    }

    @Test
    fun anExtraTurnMayBeTheOneThatIsSkipped() = played().run {
        table = table.with(Me) { copy(skips = 1, extraTurns = 1) }

        endsTurn()
        assertEquals(You, table.active)
        endsTurn()
        assertEquals(Me, table.active)
    }

    /** "This turn" leaves it to them when, but an additional attack comes at once. */
    @Test
    fun whatMustBeAttackedThisTurnMayWaitForAPurchase() = played(cents = 10).run {
        table = Doing(table, Cause(Me)).apply { mustAttackDeck(times = 2) }.table
        assertTrue(Action.Declares(Declaration.BUY) in table.actions(Me))
        assertFalse(Action.Declares(Declaration.END) in table.actions(Me))

        table = Doing(table, Cause(Me)).apply { addAttacks(1, must = true) }.table
        assertFalse(Action.Declares(Declaration.BUY) in table.actions(Me))
    }

    @Test
    fun buyingTakesTenCentsAndTheShopIsFilledAgain() = played(cents = 25, shop = "meat steamy_sale").run {
        Me.does(Action.Declares(Declaration.BUY))
        goesOn()
        answers("steamy_sale")
        goesOn()

        assertEquals(15, Me.cents)
        assertEquals(listOf("steamy_sale"), Me.items())
        assertEquals(listOf("meat", "breakfast"), table.shop.map { it.card.id })
        assertFalse(Action.Declares(Declaration.BUY) in table.actions(Me))
    }

    @Test
    fun theTopOfTheTreasureDeckIsForSaleToo() = played(cents = 10, treasure = "dinner").run {
        Me.does(Action.Declares(Declaration.BUY))
        goesOn()
        answers(Stock.TREASURE)

        assertEquals(listOf("dinner"), Me.items())
    }

    /** As they are in answer to its being said. */
    @Test
    fun whoeverCannotPayAnyMoreBuysNothing() = played(cents = 10, hands = listOf("", "bomb")).run {
        Me.does(Action.Declares(Declaration.BUY))
        table = table.with(Me) { copy(cents = 9) }
        goesOn()

        assertNull(table.asked)
        assertEquals(9, Me.cents)
    }

    @Test
    fun theMostSoulsWinAndThoseWhoGetThereTogetherTie() = played(players = 3).run {
        fun Table.souls(vararg each: Int) = each.withIndex().fold(this) { table, (seat, many) -> (0 until many).fold(table) { on, _ -> on.placed(Copy(card("monstro")), Spot.SoulOf(Seat(seat))).second } }

        assertNull(table.souls(3, 3, 0).settled().outcome())
        assertEquals(listOf(setOf(Me), setOf(You), setOf(Third)), table.souls(4, 3, 0).settled().outcome()?.places)
        assertEquals(listOf(setOf(Me, Third), setOf(You)), table.souls(4, 1, 5).settled().outcome()?.places)
    }

    @Test
    fun aBonusSoulGoesToTheFirstToDoWhatItSaysOnce() = played(hands = listOf("a_dime", "a_dime"), cents = 20).run {
        table = table.placed(Copy(card("soul_of_greed")), Spot.Aside).second
        Me.plays("a_dime")
        goesOn()
        assertEquals(1, table.score(Me))

        table = table.with(You) { copy(cents = 99) }
        endsTurn()
        assertEquals(0, table.score(You))
    }
}
