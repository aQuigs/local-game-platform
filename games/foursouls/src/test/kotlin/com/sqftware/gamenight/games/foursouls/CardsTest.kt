package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.ScannedCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What cards do that no situation of [SituationsTest] shows, or shows as we play it. */
class CardsTest {
    @Test
    fun everyCopyHasAPicture() {
        val copies = Box.entries.associateWith { box -> allCards.flatMap { it.copies(setOf(box)) } }
        val pictures = copies.values.flatten().map { it.piece as ScannedCard }.map { it.set.picture(it.card) }

        assertEquals(listOf(340, 68, 98, 211, 61), copies.values.map { it.size })
        assertEquals("copies that are the same print as another", 13, pictures.size - pictures.toSet().size)
        assertEquals("drawn nowhere", emptyList<String>(), pictures.filter { javaClass.getResource("/$it") == null })
    }

    @Test
    fun everyCardDoesWhatItSays() {
        val silent = allCards.filter { it.kind != Kind.CHARACTER && it.text.isNotEmpty() && it.id !in deeds }.map { "${it.id}: ${it.text}" }

        assertEquals(emptyList<String>(), silent)
        assertEquals("written for no card", emptySet<String>(), deeds.keys - allCards.map { it.id }.toSet())
    }

    @Test
    fun aNewSlotIsFilledAtOnce() = played(monsters = "hanger dip", treasure = "dinner").run {
        attacks("hanger")
        repeat(2) { strikes(6) }

        assertEquals(listOf("meat", "synthoil", "dinner"), table.shop.map { it.card.id })
    }

    @Test
    fun aShopUpgradeAddsTwoSlotsAndAnAttack() = played(deck = "shop_upgrade", treasure = "dinner champion_belt").run {
        attacks(Stock.MONSTERS, "dip")

        assertEquals(listOf("meat", "synthoil", "champion_belt", "dinner"), table.shop.map { it.card.id })
        assertTrue(Action.Declares(Declaration.ATTACK) in table.actions(Me))
    }

    @Test
    fun onlyTheShopIsOnSale() = played(items = listOf("steamy_sale"), cents = 5).run {
        Me.does(Action.Declares(Declaration.BUY))
        goesOn()

        assertEquals(table.shop.map { it.target }, checkNotNull(table.asked).question.options)
        answers("meat")
        goesOn()
        assertEquals(0, Me.cents)
    }

    @Test
    fun aShieldSilencesTheOthersOnItsPlayersTurnAlone() = played(items = listOf("trinity_shield", "mr_boom"), hands = listOf("a_dime", "bomb")).run {
        Me.plays("a_dime")
        assertFalse("nobody has anything to say", table.isOpen)

        goesOn()
        endsTurn()
        assertTrue(You.run { Action.Uses(thing("mr_boom").number) } in table.actions(You))
    }

    @Test
    fun aCopyOfALootCardIsAimedAnew() = played(items = listOf("blank_card"), hands = listOf("bomb"), monsters = "conjoined_fatty fatty").run {
        Me.uses("blank_card")
        goesOn()
        Me.plays("bomb", "conjoined_fatty")
        goesOn()
        answers("fatty")
        goesOn()

        assertEquals(listOf(1, 1), listOf(thing("conjoined_fatty").hurt, thing("fatty").hurt))
        assertEquals("the copy is no card", listOf("bomb"), discarded(Stock.LOOT))
    }
}
