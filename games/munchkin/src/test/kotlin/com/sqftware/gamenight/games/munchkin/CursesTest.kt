package com.sqftware.gamenight.games.munchkin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each curse does, by the words on its card and what the publisher's FAQ says of them. */
class CursesTest {
    /** Ben, whose turn it is not, curses Ann, who says OK. */
    private fun cursed(curse: Card, ann: Player, cat: Player = player(), discards: List<Card> = emptyList()): Table = landing(curse, ann, cat, discards).says(ANN, "OK")

    private fun landing(curse: Card, ann: Player, cat: Player = player(), discards: List<Card> = emptyList()): Table =
        table(ann, player(hand = listOf(curse)), cat).run { copy(doors = doors.copy(discard = discards.map { it.one })) }.after(Deed.Plays(BEN, curse.one, Aim.OfPlayer(ANN)))

    @Test
    fun `some cost levels`() {
        assertEquals(6, cursed(Card.DUCK_OF_DOOM, player(8))[ANN].level)
        assertEquals(7, cursed(Card.LOSE_A_LEVEL, player(8))[ANN].level)
        assertEquals(1, cursed(Card.LOSE_A_LEVEL, player(1))[ANN].level)
    }

    @Test
    fun `some take what she is wearing, but not what she only carries`() {
        val ann = player(5, Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD, Card.LEATHER_ARMOR, Card.BOOTS_OF_BUTT_KICKING)
        val carrying = ann.copy(laid = ann.laid.map { it.copy(isUsed = false) })

        assertEquals(listOf(Card.LEATHER_ARMOR, Card.BOOTS_OF_BUTT_KICKING), cursed(Card.LOSE_HEADGEAR, ann)[ANN].lies)
        assertEquals(listOf(Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD, Card.BOOTS_OF_BUTT_KICKING), cursed(Card.LOSE_ARMOR, ann)[ANN].lies)
        assertEquals(listOf(Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD, Card.LEATHER_ARMOR), cursed(Card.LOSE_FOOTGEAR, ann)[ANN].lies)
        for (curse in listOf(Card.LOSE_HEADGEAR, Card.LOSE_ARMOR, Card.LOSE_FOOTGEAR)) assertEquals(ann.lies, cursed(curse, carrying)[ANN].lies)
    }

    @Test
    fun `whoever wears two of a kind loses one of their choice, and the chicken`() {
        val ann = player(5, Card.HIRELING, Card.HORNY_HELMET, Card.CHICKEN_ON_YOUR_HEAD).run { copy(laid = laid + Laid(Card.HELM_OF_COURAGE.one, by = Card.HIRELING.one)) }

        assertEquals(listOf(Card.HIRELING, Card.HORNY_HELMET), cursed(Card.LOSE_HEADGEAR, ann).picks(ANN, Card.HELM_OF_COURAGE)[ANN].lies)
    }

    @Test
    fun `any curse that takes her headgear takes the chicken`() {
        val ann = player(5, Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD, Card.LEATHER_ARMOR)

        assertEquals(listOf(Card.LEATHER_ARMOR), cursed(Card.LOSE_1_SMALL_ITEM, ann).picks(ANN, Card.HELM_OF_COURAGE)[ANN].lies)
        assertEquals(listOf(Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD), cursed(Card.LOSE_1_SMALL_ITEM, ann).picks(ANN, Card.LEATHER_ARMOR)[ANN].lies)
        assertEquals(listOf(Card.LEATHER_ARMOR), cursed(Card.TRULY_OBNOXIOUS_CURSE, ann).picks(ANN, Card.HELM_OF_COURAGE)[ANN].lies)
    }

    @Test
    fun `she picks the big or small item that she loses`() {
        val ann = player(5, Card.HUGE_ROCK, Card.HELM_OF_COURAGE, Card.LEATHER_ARMOR)

        assertEquals(listOf(Card.HELM_OF_COURAGE, Card.LEATHER_ARMOR), cursed(Card.LOSE_1_BIG_ITEM, ann).picks(ANN, Card.HUGE_ROCK)[ANN].lies)
        assertEquals(listOf(Card.HUGE_ROCK, Card.HELM_OF_COURAGE), cursed(Card.LOSE_1_SMALL_ITEM, ann).picks(ANN, Card.LEATHER_ARMOR)[ANN].lies)
        assertNull(cursed(Card.LOSE_1_BIG_ITEM, player(5, Card.HELM_OF_COURAGE)).asked)
    }

    @Test
    fun `the Truly Obnoxious one takes what gives the biggest bonus`() {
        assertEquals(listOf(Card.HELM_OF_COURAGE), cursed(Card.TRULY_OBNOXIOUS_CURSE, player(5, Card.HELM_OF_COURAGE, Card.HUGE_ROCK))[ANN].lies)
        assertEquals(listOf(Card.ELF, Card.LEATHER_ARMOR), cursed(Card.TRULY_OBNOXIOUS_CURSE, player(5, Card.ELF, Card.HORNY_HELMET, Card.LEATHER_ARMOR))[ANN].lies)
    }

    @Test
    fun `some take or change what she is`() {
        val both = player(5, Card.THIEF, Card.WARRIOR, Card.SUPER_MUNCHKIN)

        assertEquals(listOf(Card.WARRIOR, Card.SUPER_MUNCHKIN), cursed(Card.LOSE_CLASS, both).picks(ANN, Card.THIEF)[ANN].lies)
        assertEquals(emptyList<Card>(), cursed(Card.LOSE_CLASS, player(5, Card.THIEF, Card.SUPER_MUNCHKIN))[ANN].lies)
        assertEquals(4, cursed(Card.LOSE_CLASS, player(5))[ANN].level)
        assertEquals(emptyList<Card>() to 5, cursed(Card.LOSE_RACE, player(5, Card.ELF, Card.DWARF, Card.HALF_BREED))[ANN].run { lies to level })

        // The top one of the discards is the last
        val discards = listOf(Card.WIZARD, Card.CLERIC, Card.HALFLING, Card.MATE)
        assertEquals(setOf(Card.CLERIC, Card.SUPER_MUNCHKIN), cursed(Card.CHANGE_CLASS, both, discards = discards)[ANN].lies.toSet())
        assertEquals(listOf(Card.HALFLING), cursed(Card.CHANGE_RACE, player(5, Card.ELF), discards = discards)[ANN].lies)
        assertEquals(emptyList<Card>(), cursed(Card.CHANGE_CLASS, player(5, Card.THIEF))[ANN].lies)
        assertEquals(emptyList<Card>(), cursed(Card.CHANGE_CLASS, player(5), discards = discards)[ANN].lies)
    }

    @Test
    fun `Lose Two Cards gives one from the hand to each side, to keep`() {
        val over = cursed(Card.LOSE_TWO_CARDS, player(hand = listOf(Card.MATE, Card.BABY, Card.CHEAT)))

        assertEquals(listOf(1, 1, 1), over.players.map { it.hand.size })
    }

    @Test
    fun `Income Tax has everyone pay as much, or all they have and a level`() {
        val taxed = cursed(Card.INCOME_TAX, player(5, Card.SANDALS_OF_PROTECTION, Card.HUGE_ROCK), cat = player(5, Card.KNEEPADS_OF_ALLURE, Card.HELM_OF_COURAGE, Card.LEATHER_ARMOR)).picks(ANN, Card.SANDALS_OF_PROTECTION)

        // Ben has nothing, and is at Level 1 already
        assertEquals(setOf(CAT), taxed.waitsFor)
        val paid = taxed.picks(CAT, Card.KNEEPADS_OF_ALLURE).picks(CAT, Card.HELM_OF_COURAGE)
        assertEquals(listOf(Card.LEATHER_ARMOR) to 5, paid[CAT].run { lies to level })

        val broke = cursed(Card.INCOME_TAX, player(5, Card.SANDALS_OF_PROTECTION), cat = player(5, Card.HELM_OF_COURAGE)).picks(ANN, Card.SANDALS_OF_PROTECTION).picks(CAT, Card.HELM_OF_COURAGE)
        assertEquals(emptyList<Card>() to 4, broke[CAT].run { lies to level })
    }

    @Test
    fun `the tax can be paid from the hand, in any order, and nobody shows that they could not`() {
        // For the 600 of the helmet, of which hers is worth 200 and the boots 400
        fun taxed(vararg held: Card) = cursed(Card.INCOME_TAX, player(5, Card.HORNY_HELMET), cat = player(5, Card.HELM_OF_COURAGE, hand = held.toList())).picks(ANN, Card.HORNY_HELMET)
        fun Table.cat() = this[CAT].run { Triple(level, lies, holds) }
        val both = listOf(Card.HELM_OF_COURAGE, Card.BOOTS_OF_BUTT_KICKING)

        for (order in listOf(both, both.reversed())) assertEquals(Triple(5, emptyList<Card>(), emptyList<Card>()), order.fold(taxed(Card.BOOTS_OF_BUTT_KICKING)) { table, card -> table.picks(CAT, card) }.cat())
        assertEquals(Triple(4, emptyList<Card>(), listOf(Card.BOOTS_OF_BUTT_KICKING)), taxed(Card.BOOTS_OF_BUTT_KICKING).picks(CAT, Card.HELM_OF_COURAGE).says(CAT, "That's all").cat())
        assertEquals(Triple(4, emptyList<Card>(), listOf(Card.MATE)), taxed(Card.MATE).picks(CAT, Card.HELM_OF_COURAGE).says(CAT, "That's all").cat())
    }

    @Test
    fun `a curse for her next fight is none for one she already runs from`() {
        val fled = table(player(5), player(hand = listOf(Card.MALIGN_MIRROR)), player(), doors = listOf(Card.ORCS)).kicks().after(Deed.Flees(ANN))
        val away = fled.after(Deed.Plays(BEN, Card.MALIGN_MIRROR.one, Aim.OfPlayer(ANN))).says(ANN, "OK").copy(seed = rolling(6)).after(Deed.Runs(ANN, 1))

        assertNull(away.fight)
        assertEquals(listOf(Card.MALIGN_MIRROR), away[ANN].lies)
    }

    @Test
    fun `Change Sex and the Malign Mirror last for one fight, and the change of sex for good`() {
        fun fighting(curse: Card) = cursed(curse, player(8, Card.BUCKLER_OF_SWASHING, Card.LEATHER_ARMOR, Card.HIRELING)).run { copy(doors = doors.copy(deck = doors.deck + Card.MAUL_RAT.one)) }.kicks()
        val changed = fighting(Card.CHANGE_SEX)
        val mirrored = fighting(Card.MALIGN_MIRROR)

        assertEquals(8 + 4 - 5, changed.ours(checkNotNull(changed.fight)))
        assertEquals(8 + 1 + 1, mirrored.ours(checkNotNull(mirrored.fight)))
        for (over in listOf(changed.wins(), mirrored.wins())) assertFalse(over[ANN].laid.any { it.card.kind is Kind.Curse })
        assertEquals(Trait.FEMALE, changed.wins()[ANN].sex)
    }

    @Test
    fun `the chicken takes one off every roll`() = assertEquals(listOf(4, 5), listOf(player(1, Card.CHICKEN_ON_YOUR_HEAD), player()).map { ann -> Doing(table(ann, player(), player()).copy(thrown = Thrown(ANN, 5, number = 1)), emptyList()).counted(ANN) })

    // Cancelling

    @Test
    fun `a Wishing Ring cancels one, whoever has it`() {
        val own = landing(Card.DUCK_OF_DOOM, player(8, hand = listOf(Card.WISHING_RING))).picks(ANN, Card.WISHING_RING)
        val others = landing(Card.DUCK_OF_DOOM, player(8), cat = player(hand = listOf(Card.WISHING_RING))).picks(CAT, Card.WISHING_RING)

        for (over in listOf(own, others)) {
            assertEquals(8, over[ANN].level)
            assertEquals(listOf(Card.WISHING_RING), over.treasures.discard.map { it.card })
        }
    }

    @Test
    fun `it lifts one that has lain there for a while too`() {
        val table = table(player(8, Card.MALIGN_MIRROR), player(hand = listOf(Card.WISHING_RING)), player())

        assertEquals(emptyList<Card>(), table.after(Deed.Plays(BEN, Card.WISHING_RING.one))[ANN].lies)
    }

    @Test
    fun `nothing tells who holds a ring while a curse lands`() {
        val asks = checkNotNull(landing(Card.DUCK_OF_DOOM, player(8), cat = player(hand = listOf(Card.WISHING_RING))).asked).question

        assertEquals(setOf(ANN), asks.waitsFor)
        for (seat in listOf(BEN, CAT)) assertTrue(WAIT in asks.asks.getValue(seat).options)
    }

    @Test
    fun `the Sandals of Protection stop those behind a door, but not those that are played`() {
        val ann = player(8, Card.SANDALS_OF_PROTECTION)

        assertEquals(8, table(ann, player(), player(), doors = listOf(Card.DUCK_OF_DOOM)).kicks()[ANN].level)
        assertEquals(6, cursed(Card.DUCK_OF_DOOM, ann)[ANN].level)
    }
}
