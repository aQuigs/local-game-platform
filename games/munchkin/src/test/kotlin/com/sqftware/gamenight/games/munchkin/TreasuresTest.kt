package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each Treasure does, by the words on its card and what the publisher's FAQ says of them. */
class TreasuresTest {
    private val being = mapOf(
        Trait.ELF to Card.ELF, Trait.DWARF to Card.DWARF, Trait.HALFLING to Card.HALFLING, Trait.CLERIC to Card.CLERIC, Trait.THIEF to Card.THIEF, Trait.WARRIOR to Card.WARRIOR, Trait.WIZARD to Card.WIZARD,
    )

    private fun fighting(monster: Card, ann: Player, ben: Player = player(), cat: Player = player()): Table = table(ann, ben, cat).copy(fight = Fight(ANN, listOf(Foe(1, monster.one))), turn = Turn(ANN, Phase.END, hasFought = true), born = 2)
    private fun Table.ours() = ours(checkNotNull(fight))
    private fun Table.theirs() = theirs(checkNotNull(fight))
    private fun Table.plays(card: Card, at: Aim? = null) = after(Deed.Plays(Seat(players.indexOfFirst { card.one in it.cards }), card.one, at))

    // Items

    @Test
    fun `an item for some is of no use to anyone else`() {
        for (card in Card.entries) {
            val item = card.item?.takeIf { !it.once } ?: continue
            for ((trait, its) in being) {
                val isHuman = its.being?.isRace == false
                val may = (item.onlyFor in listOf(null, trait, Trait.MALE) || item.onlyFor == Trait.HUMAN && isHuman) && item.notFor != trait
                val laid = table(player(1, its, hand = listOf(card)), player(), player()).after(Deed.Lays(ANN, card.one))[ANN]

                assertEquals("$card for $trait", may, laid.used.isNotEmpty())
            }
        }
    }

    @Test
    fun `what a class can not use, a Super Munchkin of that one class can`() {
        assertEquals(1, player(1, Card.WIZARD, Card.MITHRIL_ARMOR).run { level + bonus })
        assertEquals(4, player(1, Card.WIZARD, Card.SUPER_MUNCHKIN, Card.MITHRIL_ARMOR).run { level + bonus })
    }

    @Test
    fun `there is one of each worn, and two hands`() {
        var table = table(player(hand = listOf(Card.BUCKLER_OF_SWASHING, Card.RAT_ON_A_STICK, Card.ELEVEN_FOOT_POLE, Card.HELM_OF_COURAGE, Card.HORNY_HELMET)), player(), player())
        for (card in table[ANN].holds) table = table.after(Deed.Lays(ANN, card.one))
        assertEquals(listOf(Card.BUCKLER_OF_SWASHING, Card.RAT_ON_A_STICK, Card.HELM_OF_COURAGE), table[ANN].used.map { it.card })

        // The pole takes both hands, and gives them back
        val poled = table.after(Deed.Turns(ANN, Card.ELEVEN_FOOT_POLE.one))
        assertEquals(setOf(Card.ELEVEN_FOOT_POLE, Card.HELM_OF_COURAGE), poled[ANN].used.map { it.card }.toSet())
        assertEquals(setOf(Card.HELM_OF_COURAGE), poled.after(Deed.Turns(ANN, Card.ELEVEN_FOOT_POLE.one))[ANN].used.map { it.card }.toSet())
    }

    @Test
    fun `nothing is laid or changed during a fight, but a race or a class is`() {
        val deeds = fighting(Card.ORCS, player(1, Card.HELM_OF_COURAGE, hand = listOf(Card.LEATHER_ARMOR, Card.ELF))).deeds(ANN)

        assertEquals(listOf(Card.ELF.one), deeds.filterIsInstance<Deed.Lays>().map { it.copy })
        assertFalse(deeds.any { it is Deed.Turns })
    }

    @Test
    fun `an Elf gets more from the Horny Helmet, and the Title adds three`() {
        assertEquals(listOf(1, 3), listOf(player(1, Card.HORNY_HELMET), player(1, Card.ELF, Card.HORNY_HELMET)).map { it.bonus })
        assertEquals(3, player(1, Card.REALLY_IMPRESSIVE_TITLE).bonus)
    }

    @Test
    fun `some help their player to run`() {
        assertEquals(listOf(2, 3, 1, 0), listOf(Card.BOOTS_OF_RUNNING_REALLY_FAST, Card.TUBA_OF_CHARM, Card.ELF, Card.BOOTS_OF_BUTT_KICKING).map { player(1, it).runBonus })
    }

    @Test
    fun `the Tuba snags a Treasure on the way out`() {
        fun away(vararg laid: Card) = fighting(Card.POTTED_PLANT, player(1, *laid)).run { copy(fight = fight?.copy(played = listOf(Played(BEN, Card.PRETTY_BALLOONS.one, isAgainst = true)))) }.after(Deed.Flees(ANN)).after(Deed.Runs(ANN, 1))[ANN].hand.size

        assertEquals(1 to 0, away(Card.TUBA_OF_CHARM) to away())
    }

    // The Hireling, and Cheat!

    @Test
    fun `a Hireling adds one, carries one more item whatever it is, and goes with it`() {
        val table = table(player(3, Card.HIRELING, Card.CHAINSAW_OF_BLOODY_DISMEMBERMENT, hand = listOf(Card.HUGE_ROCK)), player(), player())
            .after(Deed.HandsOver(ANN, Card.CHAINSAW_OF_BLOODY_DISMEMBERMENT.one)).after(Deed.Lays(ANN, Card.HUGE_ROCK.one))
        assertEquals(1 + 3 + 3, table[ANN].bonus)

        val fled = table.copy(fight = Fight(ANN, listOf(Foe(1, Card.PLUTONIUM_DRAGON.one)))).after(Deed.Flees(ANN))
        val left = fled.with(ANN) { copy(level = 9) }.after(Deed.Runs(ANN, 1, leaving = Card.HIRELING.one))
        assertEquals(listOf(Card.HUGE_ROCK), left[ANN].lies)
        assertNull(left.fight)
    }

    @Test
    fun `Cheat has its player use what they could not`() {
        val poor = player(1, Card.HELM_OF_COURAGE, hand = listOf(Card.CHEAT, Card.BAD_ASS_BANDANA, Card.STAFF_OF_NAPALM))
        val table = table(poor, player(), player())

        assertEquals(1 + 3, table.plays(Card.CHEAT).picks(ANN, Card.BAD_ASS_BANDANA)[ANN].bonus)
        assertEquals(1 + 5, table.plays(Card.CHEAT).picks(ANN, Card.STAFF_OF_NAPALM)[ANN].bonus)
        assertEquals(listOf(Card.BAD_ASS_BANDANA, Card.STAFF_OF_NAPALM), table.cheatable(ANN).map { it.card })
    }

    // What is used up in a fight

    @Test
    fun `each potion helps either side, whoever throws it`() {
        for (card in Card.entries) {
            val swing = card.item?.swing?.takeIf { it > 0 } ?: continue
            val table = fighting(Card.ORCS, player(3), cat = player(1, card))
            val (forUs, againstUs) = listOf(false, true).map { table.plays(card, Aim.OfSide(it)) }

            assertEquals(card.title, 3 + swing to 10, forUs.ours() to forUs.theirs())
            assertEquals(card.title, 3 to 10 + swing, againstUs.ours() to againstUs.theirs())
        }
    }

    @Test
    fun `none does anything for whoever has the Malign Mirror, unless they have help`() {
        val mirrored = fighting(Card.ORCS, player(3, Card.MALIGN_MIRROR, Card.PRETTY_BALLOONS)).plays(Card.PRETTY_BALLOONS, Aim.OfSide(isAgainst = false))

        assertEquals(3, mirrored.ours())
        assertEquals(3 + 1 + 5, mirrored.copy(fight = mirrored.fight?.copy(helper = BEN)).ours())
    }

    @Test
    fun `a Doppleganger doubles a lone fighter, potions and all`() {
        val doubled = fighting(Card.ORCS, player(3, Card.BUCKLER_OF_SWASHING, hand = listOf(Card.DOPPLEGANGER, Card.SLEEP_POTION))).plays(Card.DOPPLEGANGER).plays(Card.SLEEP_POTION, Aim.OfSide(isAgainst = false))

        assertEquals((3 + 2 + 2) * 2, doubled.ours())
        assertFalse(fighting(Card.ORCS, player(3, Card.DOPPLEGANGER)).run { copy(fight = fight?.copy(helper = BEN)) }.deeds(ANN).any { it is Deed.Plays })
    }

    @Test
    fun `a Doppleganger is its player's own, and none of whoever has to fight instead`() {
        val table = fighting(Card.ORCS, player(3, Card.DOPPLEGANGER), ben = player(8), cat = player(1, Card.TRANSFERRAL_POTION)).plays(Card.DOPPLEGANGER)

        assertEquals(6 to 8, table.ours() to table.plays(Card.TRANSFERRAL_POTION, Aim.OfPlayer(BEN)).ours())
    }

    @Test
    fun `Yuppie Water is two for each Elf in the fight`() {
        val table = fighting(Card.ORCS, player(3, Card.ELF), ben = player(1, Card.ELF), cat = player(1, Card.YUPPIE_WATER)).run { copy(fight = fight?.copy(helper = BEN)) }

        assertEquals(4 + 4, table.plays(Card.YUPPIE_WATER).ours())
    }

    @Test
    fun `Halitosis kills the Floating Nose`() = assertEquals(2 to 3, fighting(Card.FLOATING_NOSE, player(1, Card.POTION_OF_HALITOSIS)).plays(Card.POTION_OF_HALITOSIS, Aim.OfFoe(1))[ANN].run { level to hand.size })

    private val noseAndOrcs = fighting(Card.FLOATING_NOSE, player(5, Card.POTION_OF_HALITOSIS), cat = player(1, Card.FRIENDSHIP_POTION, hand = listOf(Card.OUT_TO_LUNCH))).run { copy(fight = fight?.copy(foes = fight.foes + Foe(2, Card.ORCS.one)), born = 3) }

    @Test
    fun `it adds nothing against the rest once it has killed the Nose`() = assertEquals(listOf(5, 7), listOf(Aim.OfFoe(1), Aim.OfSide(isAgainst = false)).map { noseAndOrcs.plays(Card.POTION_OF_HALITOSIS, it).ours() })

    @Test
    fun `what was killed outright counts however the rest are gone, but the Friendship Potion leaves no Treasure`() {
        val left = noseAndOrcs.plays(Card.POTION_OF_HALITOSIS, Aim.OfFoe(1))
        assertEquals(3, checkNotNull(left.fight).left)

        assertEquals(6 to 3 + 2, left.plays(Card.OUT_TO_LUNCH)[ANN].run { level to hand.size })
        assertEquals(6 to 0, left.plays(Card.FRIENDSHIP_POTION)[ANN].run { level to hand.size })
    }

    @Test
    fun `Pollymorph and the Magic Lamp leave the Treasure, but no level`() {
        for (card in listOf(Card.POLLYMORPH_POTION, Card.MAGIC_LAMP)) assertEquals(card.title, 1 to 3, fighting(Card.ORCS, player(1, card)).plays(card, Aim.OfFoe(1))[ANN].run { level to hand.size })
    }

    @Test
    fun `the Lamp leaves none where it is one of several, and is for one's own turn`() {
        val two = fighting(Card.ORCS, player(9, Card.MAGIC_LAMP)).run { copy(fight = fight?.copy(foes = fight.foes + Foe(2, Card.POTTED_PLANT.one))) }
        val one = two.plays(Card.MAGIC_LAMP, Aim.OfFoe(1))

        assertEquals(1, one.treasuresFor(checkNotNull(one.fight)))
        assertFalse(fighting(Card.ORCS, player(), ben = player(1, Card.MAGIC_LAMP)).deeds(BEN).any { it is Deed.Plays })
    }

    @Test
    fun `the Friendship Potion ends it for nothing, and the room is still there to loot`() {
        val friends = fighting(Card.ORCS, player(1, Card.FRIENDSHIP_POTION)).plays(Card.FRIENDSHIP_POTION)

        assertNull(friends.fight)
        assertEquals(1 to 0, friends[ANN].run { level to hand.size })
        assertEquals(listOf<Deed>(Deed.Loots(ANN)), friends.with(ANN) { copy(hand = listOf(Card.GAZEBO.one)) }.deeds(ANN).filter { it is Deed.Loots || it is Deed.LooksForTrouble })
    }

    @Test
    fun `Transferral has someone else fight, who keeps what they win, and Ann goes on`() {
        val table = fighting(Card.ORCS, player(1, Card.TRANSFERRAL_POTION), ben = player(9 - 1, Card.CHAINSAW_OF_BLOODY_DISMEMBERMENT))
        val over = table.plays(Card.TRANSFERRAL_POTION, Aim.OfPlayer(BEN)).wins()

        assertEquals(9 to 3, over[BEN].run { level to hand.size })
        assertEquals(Turn(ANN, Phase.AFTER, onlyLoots = true, hasFought = true), over.turn)
    }

    @Test
    fun `what was dead before the Transferral is still Ann's, once the fight is over`() {
        fun transferred(ann: Int, ben: Int) = fighting(Card.ORCS, player(ann, Card.TRANSFERRAL_POTION), ben = player(ben)).run { copy(fight = fight?.copy(earned = 1, left = 3)) }.plays(Card.TRANSFERRAL_POTION, Aim.OfPlayer(BEN))
        val table = transferred(ann = 1, ben = 9 - 1).with(BEN) { copy(laid = listOf(Laid(Card.HUGE_ROCK.one))) }

        assertEquals(1 to 0, table[ANN].run { level to hand.size })
        assertEquals(3, table.treasuresFor(checkNotNull(table.fight)))
        assertEquals(listOf(2 to 3, 9 to 3, 1 to 0), table.wins().players.map { it.level to it.hand.size })

        val last = transferred(ann = 9, ben = 1)
        assertEquals("not in the middle of a fight", emptySet<Seat>(), last.winners)
        assertEquals(setOf(ANN), last.after(Deed.Flees(BEN)).copy(seed = rolling(6)).after(Deed.Runs(BEN, 1)).winners)
    }

    // What is used up in running

    private fun running(ann: Player, ben: Player = player(), roll: Int = 1): Table = fighting(Card.ORCS, ann, ben).after(Deed.Flees(ANN)).copy(seed = rolling(roll))

    @Test
    fun `the Instant Wall gets both away`() {
        val fled = fighting(Card.ORCS, player(5), ben = player(2), cat = player(1, Card.INSTANT_WALL)).run { copy(fight = fight?.copy(helper = BEN)) }.after(Deed.Flees(ANN)).plays(Card.INSTANT_WALL)

        assertEquals(setOf(CAT), fled.waitsFor)
        val away = fled.says(CAT, "Both")
        assertNull(away.fight)
        assertEquals(listOf(5, 2, 1), away.players.map { it.level })
        assertEquals(setOf(BEN), fled.points(CAT, ANN).waitsFor)
    }

    @Test
    fun `a failed roll can still be saved`() {
        val caught = running(player(5, Card.INVISIBILITY_POTION, Card.LOADED_DIE)).after(Deed.Runs(ANN, 1))

        assertNull(caught.picks(ANN, Card.INVISIBILITY_POTION).fight)
        assertNull(caught.picks(ANN, Card.LOADED_DIE).says(ANN, "5").fight)
        assertEquals(setOf(ANN), caught.picks(ANN, Card.LOADED_DIE).says(ANN, "4").waitsFor)
    }

    @Test
    fun `the Flask of Glue has whoever got away roll again`() {
        // Whoever is asked can say to wait, whatever they hold, and only Ben can throw it
        val getting = running(player(5), ben = player(hand = listOf(Card.FLASK_OF_GLUE)), roll = 6).let { it.does(Deed.Runs(ANN, 1)) }
        val asks = checkNotNull(getting.asked).question
        assertEquals(emptySet<Any>() to setOf(BEN, CAT), asks.waitsFor to asks.asks.keys)
        assertEquals(listOf(1, 2), listOf(CAT, BEN).map { asks.asks.getValue(it).options.size })

        val glued = getting.picks(BEN, Card.FLASK_OF_GLUE)
        assertTrue(glued.fight == null || glued.waitsFor == setOf(ANN))
        assertEquals(listOf(Card.FLASK_OF_GLUE), glued.treasures.discard.map { it.card }.filter { it == Card.FLASK_OF_GLUE })
    }

    @Test
    fun `the dead are left nothing by a monster that vanishes`() {
        val table = fighting(Card.ORCS, player(5, Card.MAGIC_LAMP), ben = player(5)).run { copy(fight = fight?.copy(fighter = BEN, helper = ANN, chases = listOf(Chase(ANN, 1)))) }.with(BEN) { copy(isDead = true) }
        val over = table.plays(Card.MAGIC_LAMP, Aim.OfFoe(1))

        assertEquals(3 to 0, over[ANN].hand.size to over[BEN].hand.size)
    }

    @Test
    fun `one monster less is one less to run from, however each came to be`() {
        val chases = listOf(Chase(ANN, 1), Chase(ANN, 1, mustRoll = true), Chase(BEN, 1))
        val table = fighting(Card.ORCS, player(5, Card.MAGIC_LAMP)).run { copy(fight = fight?.copy(foes = listOf(Foe(1, Card.ORCS.one, mate = Card.MATE.one)), helper = BEN, chases = chases)) }

        assertEquals(listOf(ANN), checkNotNull(table.plays(Card.MAGIC_LAMP, Aim.OfFoe(1)).fight?.chases).map { it.seat })
    }

    // At any time

    @Test
    fun `the Wand of Dowsing finds any card that was discarded`() {
        val table = table(player(), player(hand = listOf(Card.WAND_OF_DOWSING)), player()).run { copy(doors = doors.copy(discard = listOf(Card.MATE.one, Card.ELF.one)), treasures = treasures.copy(discard = listOf(Card.HOARD.one))) }

        fun Table.finds(card: Card) = after(Deed.SitsDown(BEN, Desk.Browsing(areDoors = true))).plays(Card.WAND_OF_DOWSING, Aim.OfCard(card.one))
        assertEquals(listOf(Card.MATE), table.finds(Card.MATE)[BEN].holds)
        assertEquals(3, table.after(Deed.SitsDown(BEN, Desk.Browsing(areDoors = true))).after(Deed.SitsDown(BEN, Desk.Browsing(areDoors = false))).plays(Card.WAND_OF_DOWSING, Aim.OfCard(Card.HOARD.one))[BEN].hand.size)
    }

    @Test
    fun `anyone can go up a level at any time, but not to 10`() {
        for (card in Card.entries.filter { it.kind is Kind.LevelUp } - listOf(Card.KILL_THE_HIRELING, Card.MUTILATE_THE_BODIES, Card.WHINE_AT_THE_GM)) {
            val table = table(player(9), player(3, hand = listOf(card)), player(8))

            assertEquals(card.title, setOf(Aim.OfPlayer(BEN), Aim.OfPlayer(CAT)), table.deeds(BEN).filterIsInstance<Deed.Plays>().map { it.at }.toSet())
            assertEquals(card.title, 9, table.plays(card, Aim.OfPlayer(CAT))[CAT].level)
        }
    }

    @Test
    fun `some ways up ask for something`() {
        fun may(card: Card, ann: Int, table: Table.() -> Table = { this }) = table(player(ann, hand = listOf(card)), player(5), player(5)).table().deeds(ANN).any { it is Deed.Plays && it.at == Aim.OfPlayer(ANN) }

        assertEquals(listOf(true, false, false), listOf(4, 5, 6).map { may(Card.WHINE_AT_THE_GM, it) })
        assertEquals(listOf(false, true), listOf(false, true).map { fought -> may(Card.MUTILATE_THE_BODIES, 1) { copy(turn = turn.copy(hasFought = fought)) } })
        assertFalse(may(Card.KILL_THE_HIRELING, 1))

        val killed = table(player(1, hand = listOf(Card.KILL_THE_HIRELING)), player(1, Card.HIRELING), player()).plays(Card.KILL_THE_HIRELING, Aim.OfPlayer(ANN))
        assertEquals(2 to emptyList<Card>(), killed[ANN].level to killed[BEN].lies)
    }

    @Test
    fun `a level is stolen from someone who has one to lose`() {
        val table = table(player(8, hand = listOf(Card.STEAL_A_LEVEL)), player(3), player(1))

        assertEquals(listOf(9, 2, 1), table.plays(Card.STEAL_A_LEVEL, Aim.OfPlayer(BEN)).players.map { it.level })
        assertFalse(table.deeds(ANN).any { it is Deed.Plays && it.at == Aim.OfPlayer(CAT) })
        assertFalse(table.with(ANN) { copy(level = 9) }.deeds(ANN).any { it is Deed.Plays })
    }

    @Test
    fun `a Hoard is three more`() {
        val loot = fighting(Card.POTTED_PLANT, player(3)).run { copy(treasures = treasures.copy(deck = treasures.deck + Card.HOARD.one)) }.wins()

        assertEquals(3, loot[ANN].hand.size)
        assertEquals(listOf(Card.HOARD), loot.treasures.discard.map { it.card })
    }
}
