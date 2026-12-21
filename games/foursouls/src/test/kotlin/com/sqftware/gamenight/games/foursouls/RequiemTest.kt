package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Requiem adds, where no situation of the other version says it. */
class RequiemTest {
    @Test
    fun whoeverIsAttackedIsNamedAndHitsBack() = played(monsters = "the_siren dip", items = listOf("", "halo_of_flies")).run {
        attacks(You)
        assertEquals("${Me.named} fights ${You.named}", table.told)

        attackRoll(5)
        assertEquals("That hits ${You.named}", table.seen(Me).facts.last().words)
        goesOn()
        assertEquals(1, You.health)

        strikes(6)
        assertEquals("spared by the Halo Of Flies", 1, You.health)
        strikes(3)
        assertEquals(1, Me.health)
        strikes(4)
        assertTrue(table[You].isDead)
        assertEquals("the attack is over", null, table.turn.fight)
    }

    @Test
    fun theHarbingersDiscardedAreGoneUntilDogmaDies() = played(items = listOf("broken_remote mr_boom jawbone", ""), monsters = "dogma the_harbingers", deck = "dip").run {
        Me.uses("mr_boom", "dogma")
        answers("the_harbingers")
        goesOn()
        assertFalse(isThere("the_harbingers"))
        assertFalse("the_harbingers" in discarded(Stock.MONSTERS))

        table = table.with(thing("dogma").target) { copy(hurt = 4) }.settled()
        goesOn()
        assertEquals("in a slot of its own", Spot.Slot(Stock.MONSTERS, 2), thing("the_harbingers").at)
        assertFalse("and must be attacked", Action.Declares(Declaration.END) in table.actions(Me))
    }

    @Test
    fun whoeverRollsTheLowestUnderTheBeastDies() = played(players = 3, monsters = "dip fatty").run {
        table = table.placed(Copy(card("the_beast")), Spot.Slot(Stock.MONSTERS, 0)).second.settled()
        attacks("the_beast")
        for (rolled in listOf(4, 2, 2)) {
            nextRolls(rolled)
            answers("Roll")
            goesOn()
        }

        assertEquals(listOf(false, true, true), table.seats.map { it.isDead })
        assertEquals("the attack goes on", thing("the_beast").number, table.turn.foe)
    }

    @Test
    fun magicMarkerMovesARollOfACard() = played(hands = listOf("magic_marker pills"), items = listOf("the_battery mystery_sack")).run {
        table = table.with(Me) { copy(played = -1) }
        // 1-2: Loot 1. 3-4: Gain 4¢.
        Me.plays("magic_marker")
        goesOn()
        listOf("A roll of 4", 5).forEach(::answers)
        goesOn()

        Me.uses("mystery_sack")
        goesOn()
        nextRolls(5)
        answers("Roll")
        goesOn()
        assertEquals(3 + 4, Me.cents)
    }

    @Test
    fun anAuctionGoesOnUntilNobodyTopsTheLastBid() = played(players = 3, items = listOf("auction_gavel"), shop = "meat dinner", cents = 6).run {
        Me.uses("auction_gavel", "meat")
        goesOn()
        listOf("1¢", "2¢", "4¢", "5¢", "Pass").forEach(::answers)
        goesOn()

        assertEquals(listOf(11, 6, 1), listOf(Me, You, Third).map { it.cents })
        assertTrue("meat" in Third.items())
    }

    @Test
    fun whatFriendlyBallKeepsGoesWithIt() = played(items = listOf("friendly_ball glass_cannon"), monsters = "leech dip").run {
        Me.uses("friendly_ball", "leech")
        goesOn()
        assertFalse("leech" in table.monsters.map { it.card.id })
        assertEquals("everyone sees what it keeps", listOf("Leech"), table.seen(You).piles.first { it.id.name == "owned" && it.id.seat == Me }.run { faded.map { "${pieces[it]}" } })

        Me.uses("glass_cannon", "friendly_ball")
        goesOn()
        assertTrue("leech" in discarded(Stock.MONSTERS))
    }

    @Test
    fun whoeverBecomesEdenPicksAnItemToStartWith() = played(items = listOf("the_d6 the_clicker"), treasure = "meat dinner synthoil").run {
        table = table.copy(outside = listOf(card("eden"), card("cain")))
        Me.uses("the_clicker")
        goesOn()
        listOf("eden", "dinner").forEach(::answers)

        assertEquals("eden", table.character(Me).card.id)
        assertEquals(listOf("dinner"), Me.items())
        assertTrue(table.isEternal(thing("dinner")))
        assertEquals(listOf("cain", "isaac"), table.outside.map { it.id })
    }

    @Test
    fun aHelperIsAskedToRoll() = played(items = listOf("", "sibling_rivalry"), monsters = "fatty dip").run {
        Me.does(Action.Declares(Declaration.ATTACK))
        You.uses("sibling_rivalry", You)
        goesOn()
        answers("fatty")
        goesOn()
        strikes(6)

        assertEquals("Roll to attack", table.seen(You).ask)
        assertEquals(setOf(You), table.waitsFor)
    }
}
