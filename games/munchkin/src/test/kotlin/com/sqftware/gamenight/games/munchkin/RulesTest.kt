package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    // Help

    /** Ann needs Ben's help against the Harpies, who gives it for so many of their two Treasures. */
    private fun helped(ann: Player, ben: Player, price: Price = Price(picksFirst = true), sharesWins: Boolean = false): Table =
        table(ann, ben, player(), doors = listOf(Card.HARPIES), treasures = listOf(Card.HUGE_ROCK, Card.LEATHER_ARMOR), sharesWins = sharesWins)
            .kicks().after(Deed.AsksForHelp(ANN)).offers(BEN, price).after(Deed.TakesHelp(ANN, BEN))

    private fun Table.offers(by: Seat, price: Price) = after(Deed.SitsDown(by, Desk.Pricing())).after(Deed.NamesPrice(by, price))

    @Test
    fun `an item of the fighter's can be the price, which changes hands once the fight is won`() {
        val asking = table(player(1, Card.HELM_OF_COURAGE), player(5), player(), doors = listOf(Card.HARPIES)).kicks().after(Deed.AsksForHelp(ANN)).after(Deed.SitsDown(BEN, Desk.Pricing()))
        val price = Price(picksFirst = true, items = setOf(Card.HELM_OF_COURAGE.one))
        val won = asking.after(Deed.SitsDown(BEN, Desk.Pricing(price))).after(Deed.NamesPrice(BEN, price)).after(Deed.TakesHelp(ANN, BEN)).also { assertEquals(listOf(Card.HELM_OF_COURAGE), it[ANN].lies) }.wins()

        assertEquals(emptyList<Card>() to listOf(Card.HELM_OF_COURAGE), won[ANN].lies to won[BEN].lies)
    }

    @Test
    fun `a helper shares a win only where that is the house rule`() {
        fun winners(sharesWins: Boolean) = helped(player(9, Card.CHANGE_SEX), player(3, Card.BUCKLER_OF_SWASHING), sharesWins = sharesWins).wins().winners

        assertEquals(setOf(ANN), winners(sharesWins = false))
        assertEquals(setOf(ANN, BEN), winners(sharesWins = true))
    }

    @Test
    fun `an Elf goes up a level for helping, which may be the last`() {
        val over = helped(player(1), player(9, Card.ELF)).wins()

        assertEquals(2, over[ANN].level)
        assertEquals(setOf(BEN), over.winners)
    }

    @Test
    fun `a helper gets as many Treasures as agreed, and picks first where that was too`() {
        val picking = helped(player(1), player(5), Price(1, picksFirst = true)).wins()
        assertEquals(setOf(BEN), picking.waitsFor)
        val over = picking.picks(BEN, Card.HUGE_ROCK)

        assertEquals(listOf(Card.HUGE_ROCK), over[BEN].holds)
        assertEquals(listOf(Card.LEATHER_ARMOR), over[ANN].holds)
    }

    @Test
    fun `a price is for the fight as it was, so nobody is held to it once that changes`() {
        val asked = table(player(1), player(5), player(hand = listOf(Card.ANCIENT)), doors = listOf(Card.HARPIES)).kicks().after(Deed.AsksForHelp(ANN)).offers(BEN, Price(picksFirst = true))
        val now = asked.after(Deed.Plays(CAT, Card.ANCIENT.one, Aim.OfFoe(1)))

        assertTrue(Deed.TakesHelp(ANN, BEN) in asked.deeds(ANN))
        assertFalse(Deed.TakesHelp(ANN, BEN) in now.deeds(ANN))
    }

    @Test
    fun `it changes too as someone becomes what a monster hates`() {
        val table = table(player(1, hand = listOf(Card.ELF)), player(9), player(), doors = listOf(Card.FACE_SUCKER)).kicks().after(Deed.AsksForHelp(ANN)).offers(BEN, Price(picksFirst = true))
        assertTrue(Deed.TakesHelp(ANN, BEN) in table.deeds(ANN))

        assertFalse(table.after(Deed.Lays(ANN, Card.ELF.one)).deeds(ANN).any { it is Deed.TakesHelp })
    }

    @Test
    fun `a helper who gets all of the Treasures has none to pick`() {
        val over = helped(player(1), player(9), Price(treasures = 2, picksFirst = true)).wins()

        assertNull(over.asked)
        assertTrue(over[BEN].hand.isNotEmpty() && over[ANN].hand.isEmpty())
    }

    @Test
    fun `nobody is made to help with the winning fight`() {
        fun compelled(level: Int) = table(player(level, Card.KNEEPADS_OF_ALLURE), player(9), player(), doors = listOf(Card.WANNABE_VAMPIRE)).kicks().deeds(ANN).filterIsInstance<Deed.TakesHelp>()

        assertEquals(listOf(Deed.TakesHelp(ANN, BEN, isCompelled = true)), compelled(level = 8))
        assertEquals(emptyList<Deed>(), compelled(level = 9))
    }

    // Selling and trading

    private fun Table.sells(vararg cards: Card) = after(Deed.SitsDown(ANN, Desk.Selling())).let { cards.fold(it) { table, card -> table.after(Deed.SitsDown(ANN, Desk.Selling(table[ANN].desk!!.goods + card.one))) } }

    @Test
    fun `items for 1,000 Gold Pieces are a level, from the hand too, and nothing is given back`() {
        val table = table(player(1, Card.SANDALS_OF_PROTECTION, hand = listOf(Card.BOOTS_OF_BUTT_KICKING, Card.SLIMY_ARMOR)), player(), player())
        assertFalse(Deed.Sells(ANN) in table.sells(Card.SANDALS_OF_PROTECTION).deeds(ANN))
        val sold = table.sells(Card.SANDALS_OF_PROTECTION, Card.BOOTS_OF_BUTT_KICKING).after(Deed.Sells(ANN))

        assertEquals(2, sold[ANN].level)
        assertEquals(listOf(Card.SLIMY_ARMOR.one), sold[ANN].cards)
    }

    @Test
    fun `nobody sells their way to level 10`() {
        val rich = arrayOf(Card.POLLYMORPH_POTION, Card.WAND_OF_DOWSING)

        assertEquals(9, table(player(8, *rich), player(), player()).sells(*rich).after(Deed.Sells(ANN))[ANN].level)
        assertFalse(table(player(9, *rich), player(), player()).deeds(ANN).any { it is Deed.SitsDown && it.desk is Desk.Selling })
    }

    @Test
    fun `a Halfling sells the dearest item for double, once a turn`() {
        val table = table(player(1, Card.HALFLING, Card.MACE_OF_SHARPNESS, Card.KNEEPADS_OF_ALLURE, Card.HELM_OF_COURAGE), player(), player())
        val sold = table.sells(Card.MACE_OF_SHARPNESS).after(Deed.Sells(ANN))

        assertEquals(2, sold[ANN].level)
        assertEquals(800, sold.worthOf(ANN, setOf(Card.KNEEPADS_OF_ALLURE.one, Card.HELM_OF_COURAGE.one)))
    }

    @Test
    fun `a trade is made only if the other agrees`() {
        val goods = setOf(Card.HUGE_ROCK.one, Card.HELM_OF_COURAGE.one)
        val offered = table(player(1, Card.HUGE_ROCK), player(1, Card.HELM_OF_COURAGE), player()).copy(turn = Turn(CAT)).with(ANN) { copy(desk = Desk.Trading(BEN, goods, isOffered = true)) }
        val agreed = offered.after(Deed.Trades(BEN, ANN, isAgreed = true))
        val declined = offered.after(Deed.Trades(BEN, ANN, isAgreed = false))

        assertEquals(listOf(Card.HELM_OF_COURAGE) to listOf(Card.HUGE_ROCK), agreed[ANN].lies to agreed[BEN].lies)
        assertEquals(listOf(Card.HUGE_ROCK) to listOf(Card.HELM_OF_COURAGE), declined[ANN].lies to declined[BEN].lies)
        assertNull(declined[ANN].desk)
    }

    // Charity

    private val seven = listOf(Card.CLERIC, Card.THIEF, Card.WARRIOR, Card.WIZARD, Card.ELF, Card.DWARF, Card.MATE)

    @Test
    fun `cards over five go to those of the lowest Level, as evenly as can be`() {
        val ending = table(player(3, hand = seven), player(1), player(1)).copy(turn = Turn(ANN, Phase.END))
        assertFalse(Deed.EndsTurn(ANN) in ending.deeds(ANN))
        val once = ending.after(Deed.Gives(ANN, Card.MATE.one, BEN))

        assertEquals(setOf(CAT), once.deeds(ANN).filterIsInstance<Deed.Gives>().map { it.to }.toSet())
        assertTrue(Deed.EndsTurn(ANN) in once.after(Deed.Gives(ANN, Card.ELF.one, CAT)).deeds(ANN))
    }

    @Test
    fun `a curse can be given away too, rather than played on whoever gets it`() {
        val ending = table(player(3, hand = listOf(Card.DUCK_OF_DOOM) + seven.dropLast(1)), player(1), player(1)).copy(turn = Turn(ANN, Phase.END))
        val given = ending.after(Deed.Gives(ANN, Card.DUCK_OF_DOOM.one, to = null)).points(ANN, CAT)

        assertEquals(listOf(Card.DUCK_OF_DOOM) to 1, given[CAT].run { holds to level })
    }

    @Test
    fun `whoever has the lowest Level discards them instead, and a Dwarf holds six`() {
        val ending = table(player(1, hand = seven), player(1), player(2)).copy(turn = Turn(ANN, Phase.END))

        assertEquals(setOf(null), ending.deeds(ANN).filterIsInstance<Deed.Gives>().map { it.to }.toSet())
        assertEquals(1, ending.with(ANN) { copy(laid = listOf(Laid(Card.DWARF.one))) }[ANN].tooMany)
    }

    // Death

    /** Ann is caught by the Stoned Golem, with something in hand and before her. */
    private fun died(): Table {
        val ann = player(4, Card.WARRIOR, Card.HALFLING, Card.HELM_OF_COURAGE, hand = listOf(Card.MATE))
        var table = table(ann, player(2), player(6), doors = listOf(Card.STONED_GOLEM)).kicks().after(Deed.Flees(ANN)).with(ANN) { copy(laid = laid + Laid(Card.CHANGE_SEX.one)) }
        table = table.after(Deed.Runs(ANN, 1))
        while (table.asked?.question?.asks?.containsKey(ANN) == true) table = table.says(ANN, "Take the Bad Stuff")

        return table
    }

    @Test
    fun `the dead keep what they are, and the highest Level loots them first`() {
        val dead = died()

        assertEquals(setOf(CAT), dead.waitsFor)
        val looted = dead.picks(CAT, Card.HELM_OF_COURAGE)
        assertEquals(listOf(Card.HELM_OF_COURAGE), looted[CAT].holds)
        assertEquals(listOf(Card.MATE), looted[BEN].holds)
        assertEquals(listOf(Card.WARRIOR, Card.HALFLING, Card.CHANGE_SEX) to 4, looted[ANN].run { lies to level })
    }

    @Test
    fun `they are back as the next turn begins, with eight new cards in their own`() {
        var table = died().picks(CAT, Card.HELM_OF_COURAGE)
        assertTrue(table[ANN].isDead)

        table = table.after(Deed.EndsTurn(ANN))
        assertFalse(table[ANN].isDead)
        assertEquals(0, table[ANN].hand.size)

        table = table.copy(turn = Turn(CAT, Phase.END)).after(Deed.EndsTurn(CAT))
        assertEquals(8, table[ANN].hand.size)
    }
}
