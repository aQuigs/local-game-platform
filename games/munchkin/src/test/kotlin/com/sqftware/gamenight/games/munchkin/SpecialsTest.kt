package com.sqftware.gamenight.games.munchkin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the rest of the Doors do, and what each race and class can. */
class SpecialsTest {
    private fun fighting(monster: Card, ann: Player, ben: Player = player(), cat: Player = player()): Table = table(ann, ben, cat).copy(fight = Fight(ANN, listOf(Foe(1, monster.one))), turn = Turn(ANN, Phase.END, hasFought = true), born = 2)
    private fun Table.ours() = ours(checkNotNull(fight))
    private fun Table.theirs() = theirs(checkNotNull(fight))
    private fun Table.foes() = checkNotNull(fight).foes.map { it.card }

    // Into a fight

    @Test
    fun `a monster is made more or less, and its Treasures with it, of which one is always left`() {
        fun with(vararg cards: Card) = fighting(Card.LAME_GOBLIN, player(9), ben = player(hand = cards.toList())).let { cards.fold(it) { table, card -> table.after(Deed.Plays(BEN, card.one, Aim.OfFoe(1))) } }.let { it.theirs() to it.treasuresFor(checkNotNull(it.fight)) }

        assertEquals(listOf(11 to 3, 11 to 3, 6 to 2, 6 to 2, -4 to 1), listOf(Card.ANCIENT, Card.HUMONGOUS, Card.ENRAGED, Card.INTELLIGENT, Card.BABY).map { with(it) })
        assertEquals("a mate is as ancient", 22 to 6, with(Card.ANCIENT, Card.MATE))
    }

    @Test
    fun `its mate stays when the first is gone`() {
        val left = fighting(Card.LAME_GOBLIN, player(9, Card.POLLYMORPH_POTION), ben = player(hand = listOf(Card.MATE))).after(Deed.Plays(BEN, Card.MATE.one, Aim.OfFoe(1))).after(Deed.Plays(ANN, Card.POLLYMORPH_POTION.one, Aim.OfFoe(1)))

        assertEquals(1, left.theirs())
        assertEquals(2, left.treasuresFor(checkNotNull(left.fight)))
    }

    @Test
    fun `Illusion puts one monster in the place of another`() {
        val table = fighting(Card.PLUTONIUM_DRAGON, player(5, hand = listOf(Card.ILLUSION, Card.POTTED_PLANT, Card.ORCS))).after(Deed.Plays(ANN, Card.ILLUSION.one, Aim.OfFoe(1))).picks(ANN, Card.POTTED_PLANT)

        assertEquals(listOf(Card.POTTED_PLANT), table.foes())
        assertEquals(1, table.treasuresFor(checkNotNull(table.fight)))
        assertTrue(Card.PLUTONIUM_DRAGON.one in table.doors.discard)
    }

    @Test
    fun `a Wandering Monster joins in, and the undead need none`() {
        val table = fighting(Card.KING_TUT, player(5), ben = player(hand = listOf(Card.WANDERING_MONSTER, Card.GAZEBO, Card.MR_BONES)))
        val wandering = table.after(Deed.Plays(BEN, Card.WANDERING_MONSTER.one)).picks(BEN, Card.GAZEBO)

        assertEquals(listOf(Card.KING_TUT, Card.GAZEBO), wandering.foes())
        assertEquals(listOf(Card.KING_TUT, Card.MR_BONES), table.after(Deed.Plays(BEN, Card.MR_BONES.one)).foes())
        assertFalse(table.deeds(BEN).any { it is Deed.Plays && it.copy.card == Card.GAZEBO })
    }

    @Test
    fun `whoever helps has to stand back from a Gazebo that wanders in`() {
        val table = fighting(Card.ORCS, player(5), cat = player(hand = listOf(Card.WANDERING_MONSTER, Card.GAZEBO))).run { copy(fight = fight?.copy(helper = BEN, price = Price())) }

        assertNull(checkNotNull(table.after(Deed.Plays(CAT, Card.WANDERING_MONSTER.one)).fight).helper)
    }

    @Test
    fun `Out to Lunch ends it with two Treasures for the fighter`() {
        val over = fighting(Card.PLUTONIUM_DRAGON, player(5), ben = player(hand = listOf(Card.OUT_TO_LUNCH))).after(Deed.Plays(BEN, Card.OUT_TO_LUNCH.one))

        assertNull(over.fight)
        assertEquals(5 to 2, over[ANN].run { level to hand.size })
    }

    @Test
    fun `Help Me Out Here takes only what turns the fight`() {
        val table = fighting(Card.ORCS, player(8, Card.HELM_OF_COURAGE, hand = listOf(Card.HELP_ME_OUT_HERE)), ben = player(1, Card.HORNY_HELMET, Card.BUCKLER_OF_SWASHING), cat = player(1, Card.PANTYHOSE_OF_GIANT_STRENGTH, Card.PRETTY_BALLOONS))
        assertEquals(setOf(Card.BUCKLER_OF_SWASHING, Card.PANTYHOSE_OF_GIANT_STRENGTH), table.snatchable(ANN).map { it.card }.toSet())
        val helped = table.after(Deed.Plays(ANN, Card.HELP_ME_OUT_HERE.one)).picks(ANN, Card.BUCKLER_OF_SWASHING)

        assertEquals(11 to listOf(Card.HORNY_HELMET), helped.ours() to helped[BEN].lies)
        assertFalse(table.with(ANN) { copy(level = 9) }.with(CAT) { copy(laid = emptyList()) }.with(BEN) { copy(laid = emptyList()) }.deeds(ANN).any { it is Deed.Plays })
    }

    @Test
    fun `whoever takes something for a hand picks what they discard for it, as long as they win`() {
        fun table(ann: Int) = fighting(Card.ORCS, player(ann, Card.RAT_ON_A_STICK, Card.SNEAKY_BASTARD_SWORD, hand = listOf(Card.HELP_ME_OUT_HERE)), ben = player(1, Card.GENTLEMENS_CLUB)).let { it.after(Deed.Plays(ANN, Card.HELP_ME_OUT_HERE.one)) }

        assertEquals("only without the rat", listOf(Card.SNEAKY_BASTARD_SWORD, Card.GENTLEMENS_CLUB), table(ann = 6)[ANN].lies)
        assertEquals(listOf(Card.RAT_ON_A_STICK, Card.GENTLEMENS_CLUB), table(ann = 7).picks(ANN, Card.SNEAKY_BASTARD_SWORD)[ANN].lies)
    }

    @Test
    fun `Help Me Out Here can take the Kneepads, and with them someone's help`() {
        val table = fighting(Card.ORCS, player(5, hand = listOf(Card.HELP_ME_OUT_HERE)), ben = player(1, Card.KNEEPADS_OF_ALLURE), cat = player(9)).after(Deed.Plays(ANN, Card.HELP_ME_OUT_HERE.one))

        assertEquals(CAT, checkNotNull(table.fight).helper)
        assertTrue(table.isWinning(checkNotNull(table.fight)))
    }

    @Test
    fun `Divine Intervention raises every Cleric, even to 10`() {
        val table = table(player(9, Card.CLERIC), player(3, Card.CLERIC), player(5)).run { copy(doors = doors.copy(deck = doors.deck + Card.DIVINE_INTERVENTION.one)) }.kicks()

        assertEquals(listOf(10, 4, 5), table.players.map { it.level })
        assertEquals(setOf(ANN), table.winners)
    }

    // Races and classes

    @Test
    fun `whoever loses what let them be two things at once stays one of them`() {
        for ((both, one, other) in listOf(listOf(Card.SUPER_MUNCHKIN, Card.WARRIOR, Card.CLERIC), listOf(Card.HALF_BREED, Card.ELF, Card.DWARF))) {
            val dropped = table(player(1, one, other, both), player(), player()).after(Deed.Drops(ANN, both.one))

            assertEquals(listOf(other), dropped.picks(ANN, other)[ANN].lies)
        }
    }

    @Test
    fun `a Cheat! card that is discarded leaves its item, to be carried`() {
        val ann = player(5, Card.WARRIOR, Card.BUCKLER_OF_SWASHING, hand = listOf(Card.CHEAT, Card.STAFF_OF_NAPALM))
        val cheated = table(ann, player(), player()).after(Deed.Plays(ANN, Card.CHEAT.one)).copy(fight = Fight(ANN, listOf(Foe(1, Card.ORCS.one))))
        assertEquals(5 + 2 + 5, cheated.ours())
        val berserk = cheated.after(Deed.Uses(ANN, Power.BERSERK, listOf(Card.CHEAT.one)))

        assertEquals(5 + 2 + 1, berserk.ours())
        assertTrue(Card.STAFF_OF_NAPALM in berserk[ANN].lies)
    }

    @Test
    fun `a Warrior gets one for each card, up to three, and wins ties`() {
        val hand = listOf(Card.MATE, Card.ELF, Card.CHEAT, Card.BABY)
        var table = fighting(Card.ORCS, player(7, Card.WARRIOR, hand = hand))
        for (card in hand.take(3)) table = table.after(Deed.Uses(ANN, Power.BERSERK, listOf(card.one)))

        assertEquals(10 to 10, table.ours() to table.theirs())
        assertTrue(table.isWinning(checkNotNull(table.fight)))
        assertFalse(table.deeds(ANN).any { it is Deed.Uses })
    }

    @Test
    fun `a Cleric gets three for each against the undead alone`() {
        assertEquals(5 + 3, fighting(Card.KING_TUT, player(5, Card.CLERIC, hand = listOf(Card.MATE))).after(Deed.Uses(ANN, Power.TURNING, listOf(Card.MATE.one))).ours())
        assertFalse(fighting(Card.ORCS, player(5, Card.CLERIC, hand = listOf(Card.MATE))).deeds(ANN).any { it is Deed.Uses })
    }

    @Test
    fun `a Cleric takes a card from the discards for one from the hand`() {
        val table = table(player(5, Card.CLERIC, hand = listOf(Card.MATE)), player(), player()).run { copy(doors = doors.copy(discard = listOf(Card.CHEAT.one, Card.HALFLING.one))) }.after(Deed.KicksDoor(ANN, raises = true))

        assertEquals(listOf(Card.HALFLING) to listOf(Card.CHEAT, Card.MATE), table[ANN].holds to table.doors.discard.map { it.card })
    }

    @Test
    fun `a Thief stabs each fighter once in a fight`() {
        val table = fighting(Card.ORCS, player(5), ben = player(1, Card.THIEF, hand = listOf(Card.MATE, Card.CHEAT))).after(Deed.Uses(BEN, Power.BACKSTAB, listOf(Card.MATE.one), Aim.OfPlayer(ANN)))

        assertEquals(3, table.ours())
        assertFalse(table.deeds(BEN).any { it is Deed.Uses })
    }

    @Test
    fun `a Thief steals a small item on a 4 or more, and loses a level on less`() {
        fun stealing(roll: Int) = table(player(3, Card.THIEF, hand = listOf(Card.MATE)), player(1, Card.HELM_OF_COURAGE, Card.HUGE_ROCK), player())
            .also { table -> assertEquals(listOf(Card.HELM_OF_COURAGE), table.stealable(ANN).map { it.card }) }
            .after(Deed.Uses(ANN, Power.THEFT, listOf(Card.MATE.one))).picks(ANN, Card.HELM_OF_COURAGE).run { copy(asked = asked?.run { copy(from = from.copy(seed = rolling(roll))) }) }.says(ANN, "Roll the die")

        assertEquals(3 to listOf(Card.THIEF, Card.HELM_OF_COURAGE), stealing(4)[ANN].run { level to lies })
        assertEquals(2 to listOf(Card.THIEF), stealing(3)[ANN].run { level to lies })
    }

    @Test
    fun `nobody steals while they fight, nor from whoever does`() {
        val fighting = fighting(Card.ORCS, player(3, Card.THIEF, Card.HELM_OF_COURAGE, hand = listOf(Card.MATE)), ben = player(1, Card.LEATHER_ARMOR), cat = player(1, Card.THIEF, hand = listOf(Card.CHEAT)))

        assertFalse(fighting.deeds(ANN).any { it is Deed.Uses && it.power == Power.THEFT })
        assertEquals(setOf(BEN), fighting.stealable(CAT).map(fighting::ownerOf).toSet())
    }

    @Test
    fun `a Wizard charms one monster with a whole hand of three or more`() {
        val hand = listOf(Card.MATE, Card.CHEAT, Card.BABY)
        val charmed = fighting(Card.PLUTONIUM_DRAGON, player(1, Card.WIZARD, hand = hand)).after(Deed.Uses(ANN, Power.CHARM, hand.map { it.one }, Aim.OfFoe(1)))

        assertNull(charmed.fight)
        assertEquals(1 to 5, charmed[ANN].run { level to this.hand.count { !it.card.isDoor } })
        assertFalse(fighting(Card.PLUTONIUM_DRAGON, player(1, Card.WIZARD, hand = hand.take(2))).deeds(ANN).any { it is Deed.Uses })
    }

    private fun running(ann: Player, roll: Int): Table = fighting(Card.ORCS, ann).after(Deed.Flees(ANN)).copy(seed = rolling(roll)).after(Deed.Runs(ANN, 1))

    @Test
    fun `a Wizard flies, one more for each card`() {
        val flown = running(player(5, Card.WIZARD, hand = listOf(Card.MATE, Card.CHEAT)), roll = 3).picks(ANN, Card.MATE)

        assertEquals(setOf(ANN), flown.waitsFor)
        assertNull(flown.picks(ANN, Card.CHEAT).fight)
    }

    @Test
    fun `a Halfling tries once more for a card, once`() {
        val again = running(player(5, Card.HALFLING, hand = listOf(Card.MATE, Card.CHEAT)), roll = 2).picks(ANN, Card.MATE)

        assertEquals(listOf(Card.CHEAT), again[ANN].holds)
        assertTrue(again.asked?.question?.asks?.get(ANN)?.options.orEmpty().none { it is Option.OfCard })
    }

    @Test
    fun `an Elf rolls one better`() {
        assertNull(running(player(5, Card.ELF), roll = 4).fight)
        assertEquals(setOf(ANN), running(player(5), roll = 4).waitsFor)
    }

    @Test
    fun `a Dwarf carries any number of Big items, until he is none`() {
        val ann = player(1, Card.DWARF, Card.HUGE_ROCK, Card.CHAINSAW_OF_BLOODY_DISMEMBERMENT, Card.MITHRIL_ARMOR)
        val dropped = table(ann, player(1), player(2)).after(Deed.Drops(ANN, Card.DWARF.one)).says(ANN, "Keep one").picks(ANN, Card.MITHRIL_ARMOR)

        // Ben has the lowest Level, and can carry one
        assertEquals(listOf(listOf(Card.MITHRIL_ARMOR), 1, 1), listOf(dropped[ANN].lies, dropped[BEN].laid.size, dropped[CAT].laid.size))
    }

    @Test
    fun `a Half-Breed is two races, and a Super Munchkin two classes`() {
        val table = table(player(1, Card.ELF, Card.THIEF, hand = listOf(Card.HALF_BREED, Card.SUPER_MUNCHKIN, Card.DWARF, Card.WIZARD)), player(), player())
        val both = listOf(Card.HALF_BREED, Card.SUPER_MUNCHKIN, Card.DWARF, Card.WIZARD).fold(table) { now, card -> now.after(Deed.Lays(ANN, card.one)).let { if (it.asked == null) it else it.says(ANN, "As well") } }

        assertEquals(setOf(Trait.ELF, Trait.DWARF, Trait.THIEF, Trait.WIZARD), both[ANN].races + both[ANN].classes)
        assertFalse("one of a race alone", table(player(hand = listOf(Card.HALF_BREED)), player(), player()).deeds(ANN).any { it is Deed.Lays })
    }
}
