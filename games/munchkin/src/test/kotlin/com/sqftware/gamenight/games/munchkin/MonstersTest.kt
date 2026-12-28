package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Die
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each monster does, by the words on its card and what the publisher's FAQ says of them. */
class MonstersTest {
    private fun meeting(monster: Card, ann: Player = player(), ben: Player = player(), cat: Player = player()): Table = table(ann, ben, cat, doors = listOf(monster)).kicks()

    private fun Table.foe() = checkNotNull(fight).foes.single()

    /** What becomes of Ann as [monster] catches her, on a 1. */
    private fun caught(monster: Card, ann: Player, ben: Player = player(), cat: Player = player(), seed: Long = ONES.first()): Table {
        val running = table(ann, ben, cat).copy(seed = seed, turn = Turn(ANN, Phase.END), fight = Fight(ANN, listOf(Foe(1, monster.one)), chases = listOf(Chase(ANN, 1))))
        val rolled = running.after(Deed.Runs(ANN, 1))

        return if (monster.cannotBeFled) rolled else rolled.says(ANN, "Take the Bad Stuff")
    }

    private fun levelAfter(monster: Card, ann: Player) = caught(monster, ann)[ANN].level

    @Test
    fun `most cost levels, but never the first`() {
        for ((monster, lost) in mapOf(
            Card.LAME_GOBLIN to 1, Card.MAUL_RAT to 1, Card.LARGE_ANGRY_CHICKEN to 1, Card.PIT_BULL to 2, Card.FLYING_FROGS to 2, Card.UNDEAD_HORSE to 2, Card.HARPIES to 2,
            Card.TONGUE_DEMON to 2, Card.GAZEBO to 3, Card.WANNABE_VAMPIRE to 3, Card.FLOATING_NOSE to 3, Card.MR_BONES to 3,
        )) {
            assertEquals(monster.title, 8 - lost, levelAfter(monster, player(8)))
            assertEquals(monster.title, 1, levelAfter(monster, player(1)))
        }
        assertEquals(5, levelAfter(Card.TONGUE_DEMON, player(8, Card.ELF)))
        assertEquals(1, levelAfter(Card.WIGHT_BROTHERS, player(8)))
    }

    @Test
    fun `the Ghoulfiends bring her down to the lowest Level of any character`() = assertEquals(3, caught(Card.GHOULFIENDS, player(7), player(3), player(5))[ANN].level)

    @Test
    fun `some take what is worn`() {
        val dressed = player(5, Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD, Card.LEATHER_ARMOR, Card.BOOTS_OF_BUTT_KICKING, Card.SPIKY_KNEES)

        assertEquals(listOf(Card.HELM_OF_COURAGE, Card.CHICKEN_ON_YOUR_HEAD), caught(Card.CRABS, dressed)[ANN].lies)
        assertEquals(listOf(Card.LEATHER_ARMOR, Card.BOOTS_OF_BUTT_KICKING, Card.SPIKY_KNEES) to 5, caught(Card.BIGFOOT, dressed)[ANN].run { lies to level })
        assertEquals(listOf(Card.LEATHER_ARMOR, Card.BOOTS_OF_BUTT_KICKING, Card.SPIKY_KNEES) to 4, caught(Card.FACE_SUCKER, dressed)[ANN].run { lies to level })
        assertEquals(5, caught(Card.DROOLING_SLIME, dressed)[ANN].also { assertFalse(Card.BOOTS_OF_BUTT_KICKING in it.lies) }.level)
        assertEquals(4, levelAfter(Card.DROOLING_SLIME, player(5)))
        assertEquals(listOf(Card.HELM_OF_COURAGE), caught(Card.GELATINOUS_OCTAHEDRON, player(5, Card.HELM_OF_COURAGE, Card.HUGE_ROCK))[ANN].lies)
    }

    @Test
    fun `some take the hand`() {
        val ann = player(5, Card.HELM_OF_COURAGE, hand = listOf(Card.MATE, Card.BABY, Card.CHEAT))

        assertEquals(emptyList<Card>() to listOf(Card.HELM_OF_COURAGE), caught(Card.PUKACHU, ann)[ANN].run { holds to lies })
        assertEquals(emptyList<Copy>(), caught(Card.KING_TUT, ann)[ANN].cards)
        val sued = caught(Card.LAWYERS, ann)
        assertEquals(listOf(0, 1, 1), sued.players.map { it.hand.size })

        val choosing = caught(Card.PLATYCORE, ann)
        assertEquals(3 to 3, choosing.says(ANN, "Lose 2 levels")[ANN].run { level to hand.size })
        assertEquals(5 to 0, choosing.says(ANN, "Discard your hand")[ANN].run { level to hand.size })
    }

    @Test
    fun `some let the others take things`() {
        val ann = player(5, Card.HELM_OF_COURAGE, Card.LEATHER_ARMOR, Card.HUGE_ROCK)

        // Ben can carry no second Big item, and both of the highest Level take one each
        val troll = caught(Card.NET_TROLL, ann, player(7, Card.CHAINSAW_OF_BLOODY_DISMEMBERMENT), player(7))
        assertFalse(Card.HUGE_ROCK in checkNotNull(troll.asked).question.asks.getValue(BEN).laid.map { it.card })
        assertEquals(listOf(Card.HUGE_ROCK), troll.picks(BEN, Card.HELM_OF_COURAGE).picks(CAT, Card.HUGE_ROCK)[CAT].lies)

        assertEquals(listOf(Card.HUGE_ROCK), caught(Card.LEPERCHAUN, ann).picks(BEN, Card.HELM_OF_COURAGE).picks(CAT, Card.LEATHER_ARMOR)[ANN].lies)

        // The Hippogriff starts on the right
        val stomped = caught(Card.HIPPOGRIFF, ann)
        assertEquals(setOf(CAT), stomped.waitsFor)
        assertEquals(listOf(Card.LEATHER_ARMOR), stomped.picks(CAT, Card.LEATHER_ARMOR).says(BEN, "Nothing")[CAT].lies)
    }

    @Test
    fun `the Insurance Salesman takes items until they come to 1,000`() {
        val sold = caught(Card.INSURANCE_SALESMAN, player(5, Card.MACE_OF_SHARPNESS, Card.SANDALS_OF_PROTECTION, Card.HELM_OF_COURAGE)).picks(ANN, Card.MACE_OF_SHARPNESS).picks(ANN, Card.SANDALS_OF_PROTECTION)

        assertNull(sold.asked)
        assertEquals(listOf(Card.HELM_OF_COURAGE), sold[ANN].lies)
    }

    @Test
    fun `some take what she is`() {
        val ann = player(5, Card.ELF, Card.THIEF, Card.WARRIOR, Card.SUPER_MUNCHKIN)

        assertEquals(emptyList<Card>(), caught(Card.SHRIEKING_GEEK, ann)[ANN].lies)
        assertEquals(listOf(Card.ELF) to 5, caught(Card.AMAZON, ann)[ANN].run { lies to level })
        assertEquals(2, levelAfter(Card.AMAZON, player(5)))
    }

    @Test
    fun `some kill, but a Wizard loses only that to the Horror`() {
        for (deadly in listOf(Card.STONED_GOLEM, Card.SQUIDZILLA, Card.BULLROG, Card.PLUTONIUM_DRAGON, Card.UNSPEAKABLY_AWFUL_INDESCRIBABLE_HORROR)) assertTrue(deadly.title, caught(deadly, player(8))[ANN].isDead)

        assertEquals(emptyList<Card>() to false, caught(Card.UNSPEAKABLY_AWFUL_INDESCRIBABLE_HORROR, player(8, Card.WIZARD))[ANN].run { lies to isDead })
    }

    @Test
    fun `a roll decides for the Orcs and the Snails`() {
        fun ends(monster: Card, ann: Player) = ONES.map { caught(monster, ann, seed = it).says(ANN, "Roll the die") }

        // Dead on a 1 or 2, or else down by the roll
        assertEquals(setOf(9 to true, 6 to false, 5 to false, 4 to false, 3 to false), ends(Card.ORCS, player(9)).map { it[ANN].run { level to isDead } }.toSet())

        // Only on a 1 is there anything left to pick from
        val robbed = ends(Card.SNAILS_ON_SPEED, player(5, Card.HELM_OF_COURAGE, hand = listOf(Card.MATE)))
        assertEquals(setOf(0, 2), robbed.map { it[ANN].cards.size }.toSet())
        assertEquals(listOf(Card.MATE), robbed.first { it.asked != null }.picks(ANN, Card.HELM_OF_COURAGE)[ANN].cards.map { it.card })
    }

    // Before and instead of a fight

    @Test
    fun `the Amazon gives a woman a Treasure and goes`() {
        val met = meeting(Card.AMAZON, player(sex = Trait.FEMALE))

        assertNull(met.fight)
        assertEquals(1 to 1, met[ANN].run { hand.size to level })
        assertEquals(1, checkNotNull(meeting(Card.AMAZON).fight).foes.size)
    }

    @Test
    fun `the Lawyers leave a Thief alone, who may swap two Treasures`() {
        val met = meeting(Card.LAWYERS, player(1, Card.THIEF, hand = listOf(Card.LEATHER_ARMOR, Card.HUGE_ROCK, Card.MATE)))
        val swapped = met.picks(ANN, Card.LEATHER_ARMOR)

        assertNull(swapped.fight)
        assertEquals(3, swapped[ANN].hand.size)
        assertFalse(swapped[ANN].holds.any { it == Card.LEATHER_ARMOR || it == Card.HUGE_ROCK })
        assertEquals(3, met.says(ANN, "Keep them all")[ANN].hand.size)
    }

    @Test
    fun `a Cleric chases the Vampire away and takes his Treasure, but no level`() {
        val away = meeting(Card.WANNABE_VAMPIRE, player(1, Card.CLERIC)).after(Deed.Dismisses(ANN, 1))

        assertEquals(3 to 1, away[ANN].run { hand.size to level })
        assertFalse(meeting(Card.WANNABE_VAMPIRE).deeds(ANN).any { it is Deed.Dismisses })
    }

    @Test
    fun `anyone but a Halfling may walk past the Golem, for nothing`() {
        assertEquals(0, meeting(Card.STONED_GOLEM).after(Deed.Dismisses(ANN, 1))[ANN].hand.size)
        assertFalse(meeting(Card.STONED_GOLEM, player(1, Card.HALFLING)).deeds(ANN).any { it is Deed.Dismisses })
    }

    @Test
    fun `the Nose takes a bribe of 200 or more, and can't be fled`() {
        val met = meeting(Card.FLOATING_NOSE, player(5, Card.HELM_OF_COURAGE, Card.HUGE_ROCK))

        assertEquals(listOf<Deed>(Deed.Dismisses(ANN, 1, paying = Card.HELM_OF_COURAGE.one)), met.deeds(ANN).filter { it is Deed.Dismisses })
        assertEquals(2, met.after(Deed.Flees(ANN)).after(Deed.Runs(ANN, 1))[ANN].level)
    }

    @Test
    fun `the Tongue Demon costs an item before the fight`() = assertEquals(emptyList<Card>(), meeting(Card.TONGUE_DEMON, player(1, Card.HELM_OF_COURAGE)).picks(ANN, Card.HELM_OF_COURAGE)[ANN].lies)

    // In a fight

    @Test
    fun `each is stronger against whom its card says, but not against the one race or class of a Half-Breed or Super Munchkin`() {
        for ((monster, foe, more) in listOf(
            Triple(Card.DROOLING_SLIME, Card.ELF, 4), Triple(Card.MAUL_RAT, Card.CLERIC, 3), Triple(Card.UNDEAD_HORSE, Card.DWARF, 5), Triple(Card.LEPERCHAUN, Card.ELF, 5), Triple(Card.HARPIES, Card.WIZARD, 5),
            Triple(Card.SHRIEKING_GEEK, Card.WARRIOR, 6), Triple(Card.PLATYCORE, Card.WIZARD, 6), Triple(Card.FACE_SUCKER, Card.ELF, 6), Triple(Card.ORCS, Card.DWARF, 6), Triple(Card.BIGFOOT, Card.DWARF, 3),
            Triple(Card.BIGFOOT, Card.HALFLING, 3), Triple(Card.TONGUE_DEMON, Card.CLERIC, 4), Triple(Card.UNSPEAKABLY_AWFUL_INDESCRIBABLE_HORROR, Card.WARRIOR, 4),
        )) {
            val level = checkNotNull(monster.monster).level
            val both = if (checkNotNull(foe.being).isRace) Card.HALF_BREED else Card.SUPER_MUNCHKIN
            fun against(vararg laid: Card) = meeting(monster, player(1, *laid)).let { it.strengthOf(it.foe(), checkNotNull(it.fight)) }

            assertEquals("$monster against $foe", level + more, against(foe))
            assertEquals("$monster against only a half $foe", level, against(foe, both))
            assertEquals("$monster", level, against())
        }
    }

    private fun Table.ours() = ours(checkNotNull(fight))

    @Test
    fun `some change what counts for everyone in the fight`() {
        val ann = player(4, Card.BUCKLER_OF_SWASHING, Card.HIRELING)

        assertEquals(7, meeting(Card.HARPIES, ann).ours())
        assertEquals(4, meeting(Card.GHOULFIENDS, ann).ours())
        assertEquals(3, meeting(Card.INSURANCE_SALESMAN, ann).ours())
        assertEquals(0, meeting(Card.SQUIDZILLA, player(4, Card.ELF)).ours())
    }

    @Test
    fun `nobody can help against the Gazebo`() = assertFalse(meeting(Card.GAZEBO).deeds(ANN).any { it is Deed.AsksForHelp })

    @Test
    fun `some are worth more to whoever beats them so`() {
        fun won(monster: Card, ann: Player) = meeting(monster, ann).wins()[ANN]

        assertEquals(2, won(Card.POTTED_PLANT, player(2, Card.ELF)).hand.size)
        assertEquals(1, won(Card.POTTED_PLANT, player(2)).hand.size)
        assertEquals(5, won(Card.LARGE_ANGRY_CHICKEN, player(3, Card.FLAMING_ARMOR)).level)
        assertEquals(4, won(Card.LARGE_ANGRY_CHICKEN, player(3)).level)
        assertEquals(9, won(Card.PUKACHU, player(7)).level)
        assertEquals(6, won(Card.PUKACHU, player(5, Card.BUCKLER_OF_SWASHING)).level)
    }

    // Running

    /** Ann runs from it, made strong enough that she has to. */
    private fun fleeing(monster: Card, ann: Player) = table(ann, player(), player()).copy(fight = Fight(ANN, listOf(Foe(1, monster.one, enhancers = listOf(Card.ANCIENT.one))))).after(Deed.Flees(ANN))

    @Test
    fun `some let the weak go without a roll`() {
        for ((monster, spares) in mapOf(Card.HIPPOGRIFF to 3, Card.KING_TUT to 3, Card.WIGHT_BROTHERS to 3, Card.SQUIDZILLA to 4, Card.BULLROG to 4, Card.PLUTONIUM_DRAGON to 5)) {
            val away = fleeing(monster, player(spares)).after(Deed.Runs(ANN, 1))

            assertEquals(monster.title, spares to null, away[ANN].level to away.thrown)
            assertFalse(monster.title, table(player(spares + 1), player(), player()).isLetGo(ANN, Foe(1, monster.one)))
        }
        assertFalse(table(player(1, Card.ELF), player(), player()).isLetGo(ANN, Foe(1, Card.SQUIDZILLA.one)))
        assertTrue(table(player(9), player(), player()).isLetGo(ANN, Foe(1, Card.POTTED_PLANT.one)))
    }

    @Test
    fun `some take levels even from whoever gets away`() {
        fun away(monster: Card, level: Int) = fleeing(monster, player(level, Card.HIRELING)).after(Deed.Runs(ANN, 1, leaving = Card.HIRELING.one))[ANN].level

        assertEquals(listOf(6, 6, 7), listOf(Card.KING_TUT, Card.WIGHT_BROTHERS, Card.MR_BONES).map { away(it, level = 8) })
    }

    @Test
    fun `something can be left behind for some`() {
        val ann = player(5, Card.HIRELING, Card.RAT_ON_A_STICK, Card.ELEVEN_FOOT_POLE)
        fun left(monster: Card) = fleeing(monster, ann).deeds(ANN).filterIsInstance<Deed.Runs>().mapNotNull { it.leaving?.card }

        assertEquals(listOf(Card.HIRELING, Card.RAT_ON_A_STICK, Card.ELEVEN_FOOT_POLE), left(Card.PIT_BULL))
        assertEquals(listOf(Card.HIRELING, Card.RAT_ON_A_STICK), left(Card.GAZEBO))
        assertEquals(listOf(Card.HIRELING), left(Card.NET_TROLL))
        assertEquals(emptyList<Card>(), left(Card.CRABS))
    }
}

/** Seeds of which the first roll is a 1. */
private val ONES = (1L..200L).filter { Die.faces.random(Random(it)) == 1 }
