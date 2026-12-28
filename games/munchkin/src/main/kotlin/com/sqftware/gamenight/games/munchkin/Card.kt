package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.ScannedCard
import kotlinx.serialization.Serializable

/** What a card may ask of a player, or hold against them. */
enum class Trait {
    HUMAN, DWARF, ELF, HALFLING,
    CLERIC, THIEF, WARRIOR, WIZARD,
    MALE, FEMALE,
}

/** Where an item is worn. Hands are counted, as an item may take none, one or both. */
enum class Slot { HEADGEAR, ARMOR, FOOTGEAR }

/** How a monster can be sent off by what its card says: the button for it, what is [told] of it, and whether its Treasure [stays][leaves]. */
class Dismissal(val word: String, val told: String, val leaves: Boolean = false)

/** What a card is, with what is printed on it as numbers. What it does besides is in [Doing]. */
sealed interface Kind {
    /**
     * It is so much stronger if any of [foes] fights it, gives so much to a roll to [run] from it, and lets anyone up to [spares] go. Killing it is worth so many [levels].
     */
    class Monster(
        val level: Int, val treasures: Int, val levels: Int = 1, val stronger: Int = 0, val foes: Set<Trait> = emptySet(), val run: Int = 0, val spares: Int = 0, val isUndead: Boolean = false,
        val dismissal: Dismissal? = null,
    ) : Kind

    /** Of a monster's strength and of the Treasures it is worth. */
    class Enhancer(val strength: Int, val treasures: Int) : Kind

    /** Is a player's race or class for as long as it lies before them. */
    class Being(val trait: Trait) : Kind {
        val isRace: Boolean get() = trait <= Trait.HALFLING
    }

    /** Lets its player be two of those at once, or one with nothing held against them. */
    class Both(val areRaces: Boolean) : Kind

    /** One that [stays] lies before its victim until it is over. */
    class Curse(val stays: Boolean = false) : Kind

    /**
     * Is worth [gold], none where it says "No Value". It gives its [bonus] and its [run] while it is worn, and one that is used [once] adds [swing] to either side of a fight.
     */
    class Item(
        val gold: Int, val bonus: Int = 0, val slot: Slot? = null, val hands: Int = 0, val isBig: Boolean = false, val onlyFor: Trait? = null, val notFor: Trait? = null, val run: Int = 0,
        val once: Boolean = false, val swing: Int = 0, val burns: Boolean = false, val isFetched: Boolean = false,
    ) : Kind

    data object LevelUp : Kind

    /** Does something of its own when it is played. */
    data object Special : Kind
}

/** A card of the color edition, the 19th printing and later, by the name of its picture. */
enum class Card(val title: String, val kind: Kind, val copies: Int = 1, prints: Int = copies) {
    // Doors
    ORCS("3,872 Orcs", Kind.Monster(10, 3, stronger = 6, foes = setOf(Trait.DWARF))),
    AMAZON("Amazon", Kind.Monster(8, 2)),
    BIGFOOT("Bigfoot", Kind.Monster(12, 3, stronger = 3, foes = setOf(Trait.DWARF, Trait.HALFLING))),
    BULLROG("Bullrog", Kind.Monster(18, 5, levels = 2, spares = 4)),
    CRABS("Crabs", Kind.Monster(1, 1)),
    DROOLING_SLIME("Drooling Slime", Kind.Monster(1, 1, stronger = 4, foes = setOf(Trait.ELF))),
    FACE_SUCKER("Face Sucker", Kind.Monster(8, 2, stronger = 6, foes = setOf(Trait.ELF))),
    FLOATING_NOSE("Floating Nose", Kind.Monster(10, 3, dismissal = Dismissal("Bribe the Nose", "bribes the Floating Nose"))),
    FLYING_FROGS("Flying Frogs", Kind.Monster(2, 1, run = -1)),
    GAZEBO("Gazebo", Kind.Monster(8, 2)),
    GELATINOUS_OCTAHEDRON("Gelatinous Octahedron", Kind.Monster(2, 1, run = 1)),
    GHOULFIENDS("Ghoulfiends", Kind.Monster(8, 2)),
    HARPIES("Harpies", Kind.Monster(4, 2, stronger = 5, foes = setOf(Trait.WIZARD))),
    HIPPOGRIFF("Hippogriff", Kind.Monster(16, 4, levels = 2, spares = 3)),
    INSURANCE_SALESMAN("Insurance Salesman", Kind.Monster(14, 4)),
    KING_TUT("King Tut", Kind.Monster(16, 4, levels = 2, spares = 3, isUndead = true)),
    LAME_GOBLIN("Lame Goblin", Kind.Monster(1, 1, run = 1)),
    LARGE_ANGRY_CHICKEN("Large Angry Chicken", Kind.Monster(2, 1)),
    LAWYERS("Lawyers", Kind.Monster(6, 2)),
    LEPERCHAUN("Leperchaun", Kind.Monster(4, 2, stronger = 5, foes = setOf(Trait.ELF))),
    MAUL_RAT("Maul Rat", Kind.Monster(1, 1, stronger = 3, foes = setOf(Trait.CLERIC))),
    MR_BONES("Mr. Bones", Kind.Monster(2, 1, isUndead = true)),
    NET_TROLL("Net Troll", Kind.Monster(10, 3)),
    PIT_BULL("Pit Bull", Kind.Monster(2, 1)),
    PLATYCORE("Platycore", Kind.Monster(6, 2, stronger = 6, foes = setOf(Trait.WIZARD))),
    PLUTONIUM_DRAGON("Plutonium Dragon", Kind.Monster(20, 5, levels = 2, spares = 5)),
    POTTED_PLANT("Potted Plant", Kind.Monster(1, 1, spares = Table.WINNING)),
    PUKACHU("Pukachu", Kind.Monster(6, 2)),
    SHRIEKING_GEEK("Shrieking Geek", Kind.Monster(6, 2, stronger = 6, foes = setOf(Trait.WARRIOR))),
    SNAILS_ON_SPEED("Snails on Speed", Kind.Monster(4, 2, run = -2)),
    SQUIDZILLA("Squidzilla", Kind.Monster(18, 4, levels = 2, spares = 4)),
    STONED_GOLEM("Stoned Golem", Kind.Monster(14, 4, dismissal = Dismissal("Walk past the Golem", "walks past the Stoned Golem"))),
    TONGUE_DEMON("Tongue Demon", Kind.Monster(12, 3, stronger = 4, foes = setOf(Trait.CLERIC))),
    UNDEAD_HORSE("Undead Horse", Kind.Monster(4, 2, stronger = 5, foes = setOf(Trait.DWARF), isUndead = true)),
    UNSPEAKABLY_AWFUL_INDESCRIBABLE_HORROR("Unspeakably Awful Indescribable Horror", Kind.Monster(14, 4, stronger = 4, foes = setOf(Trait.WARRIOR))),
    WANNABE_VAMPIRE("Wannabe Vampire", Kind.Monster(12, 3, dismissal = Dismissal("Chase it away", "chases the Vampire away: booga booga!", leaves = true))),
    WIGHT_BROTHERS("Wight Brothers", Kind.Monster(16, 4, levels = 2, spares = 3, isUndead = true)),

    ANCIENT("Ancient", Kind.Enhancer(10, 2)),
    HUMONGOUS("Humongous", Kind.Enhancer(10, 2)),
    ENRAGED("Enraged", Kind.Enhancer(5, 1)),
    INTELLIGENT("Intelligent", Kind.Enhancer(5, 1)),
    BABY("Baby", Kind.Enhancer(-5, -1)),

    DWARF("Dwarf", Kind.Being(Trait.DWARF), copies = 3),
    ELF("Elf", Kind.Being(Trait.ELF), copies = 3),
    HALFLING("Halfling", Kind.Being(Trait.HALFLING), copies = 3),
    HALF_BREED("Half-Breed", Kind.Both(areRaces = true), copies = 2),
    CLERIC("Cleric", Kind.Being(Trait.CLERIC), copies = 3),
    THIEF("Thief", Kind.Being(Trait.THIEF), copies = 3),
    WARRIOR("Warrior", Kind.Being(Trait.WARRIOR), copies = 3),
    WIZARD("Wizard", Kind.Being(Trait.WIZARD), copies = 3),
    SUPER_MUNCHKIN("Super Munchkin", Kind.Both(areRaces = false), copies = 2),

    CHANGE_CLASS("Curse! Change Class", Kind.Curse()),
    CHANGE_RACE("Curse! Change Race", Kind.Curse()),
    CHANGE_SEX("Curse! Change Sex", Kind.Curse(stays = true)),
    CHICKEN_ON_YOUR_HEAD("Curse! Chicken on Your Head", Kind.Curse(stays = true)),
    DUCK_OF_DOOM("Curse! Duck of Doom", Kind.Curse()),
    INCOME_TAX("Curse! Income Tax", Kind.Curse()),
    LOSE_1_BIG_ITEM("Curse! Lose 1 Big Item", Kind.Curse()),
    LOSE_1_SMALL_ITEM("Curse! Lose 1 Small Item", Kind.Curse(), copies = 2),
    LOSE_A_LEVEL("Curse! Lose a Level", Kind.Curse(), copies = 2),
    LOSE_ARMOR("Curse! Lose the Armor You Are Wearing", Kind.Curse()),
    LOSE_CLASS("Curse! Lose Your Class", Kind.Curse()),
    LOSE_FOOTGEAR("Curse! Lose the Footgear You Are Wearing", Kind.Curse()),
    LOSE_HEADGEAR("Curse! Lose the Headgear You Are Wearing", Kind.Curse()),
    LOSE_RACE("Curse! Lose Your Race", Kind.Curse()),
    LOSE_TWO_CARDS("Curse! Lose Two Cards", Kind.Curse()),
    MALIGN_MIRROR("Curse! Malign Mirror", Kind.Curse(stays = true)),
    TRULY_OBNOXIOUS_CURSE("Truly Obnoxious Curse!", Kind.Curse()),

    CHEAT("Cheat!", Kind.Special),
    DIVINE_INTERVENTION("Divine Intervention", Kind.Special),
    HELP_ME_OUT_HERE("Help Me Out Here!", Kind.Special),
    ILLUSION("Illusion", Kind.Special),
    MATE("Mate", Kind.Special),
    OUT_TO_LUNCH("Out to Lunch", Kind.Special),
    WANDERING_MONSTER("Wandering Monster", Kind.Special, copies = 3),

    // Treasures
    BAD_ASS_BANDANA("Bad-Ass Bandana", Kind.Item(400, bonus = 3, slot = Slot.HEADGEAR, onlyFor = Trait.HUMAN)),
    BOOTS_OF_BUTT_KICKING("Boots of Butt-Kicking", Kind.Item(400, bonus = 2, slot = Slot.FOOTGEAR)),
    BOOTS_OF_RUNNING_REALLY_FAST("Boots of Running Really Fast", Kind.Item(400, slot = Slot.FOOTGEAR, run = 2)),
    BOW_WITH_RIBBONS("Bow with Ribbons", Kind.Item(800, bonus = 4, hands = 2, onlyFor = Trait.ELF)),
    BROAD_SWORD("Broad Sword", Kind.Item(400, bonus = 3, hands = 1, onlyFor = Trait.FEMALE)),
    BUCKLER_OF_SWASHING("Buckler of Swashing", Kind.Item(400, bonus = 2, hands = 1)),
    CHAINSAW_OF_BLOODY_DISMEMBERMENT("Chainsaw of Bloody Dismemberment", Kind.Item(600, bonus = 3, hands = 2, isBig = true)),
    CHEESE_GRATER_OF_PEACE("Cheese Grater of Peace", Kind.Item(400, bonus = 3, hands = 1, onlyFor = Trait.CLERIC)),
    CLOAK_OF_OBSCURITY("Cloak of Obscurity", Kind.Item(600, bonus = 4, onlyFor = Trait.THIEF)),
    DAGGER_OF_TREACHERY("Dagger of Treachery", Kind.Item(400, bonus = 3, hands = 1, onlyFor = Trait.THIEF)),
    ELEVEN_FOOT_POLE("Eleven-Foot Pole", Kind.Item(200, bonus = 1, hands = 2, isFetched = true)),
    FLAMING_ARMOR("Flaming Armor", Kind.Item(400, bonus = 2, slot = Slot.ARMOR, burns = true)),
    GENTLEMENS_CLUB("Gentlemen's Club", Kind.Item(400, bonus = 3, hands = 1, onlyFor = Trait.MALE)),
    HAMMER_OF_KNEECAPPING("Hammer of Kneecapping", Kind.Item(600, bonus = 4, hands = 1, onlyFor = Trait.DWARF)),
    HELM_OF_COURAGE("Helm of Courage", Kind.Item(200, bonus = 1, slot = Slot.HEADGEAR)),
    HORNY_HELMET("Horny Helmet", Kind.Item(600, bonus = 1, slot = Slot.HEADGEAR)),
    HUGE_ROCK("Huge Rock", Kind.Item(0, bonus = 3, hands = 2, isBig = true)),
    KNEEPADS_OF_ALLURE("Kneepads of Allure", Kind.Item(600, notFor = Trait.CLERIC)),
    LEATHER_ARMOR("Leather Armor", Kind.Item(200, bonus = 1, slot = Slot.ARMOR)),
    LIMBURGER_AND_ANCHOVY_SANDWICH("Limburger and Anchovy Sandwich", Kind.Item(400, bonus = 3, onlyFor = Trait.HALFLING)),
    MACE_OF_SHARPNESS("Mace of Sharpness", Kind.Item(600, bonus = 4, hands = 1, onlyFor = Trait.CLERIC)),
    MITHRIL_ARMOR("Mithril Armor", Kind.Item(600, bonus = 3, slot = Slot.ARMOR, isBig = true, notFor = Trait.WIZARD)),
    PANTYHOSE_OF_GIANT_STRENGTH("Pantyhose of Giant Strength", Kind.Item(600, bonus = 3, notFor = Trait.WARRIOR)),
    POINTY_HAT_OF_POWER("Pointy Hat of Power", Kind.Item(400, bonus = 3, slot = Slot.HEADGEAR, onlyFor = Trait.WIZARD)),
    RAPIER_OF_UNFAIRNESS("Rapier of Unfairness", Kind.Item(600, bonus = 3, hands = 1, onlyFor = Trait.ELF)),
    RAT_ON_A_STICK("Rat on a Stick", Kind.Item(0, bonus = 1, hands = 1)),
    SANDALS_OF_PROTECTION("Sandals of Protection", Kind.Item(700, slot = Slot.FOOTGEAR)),
    SHIELD_OF_UBIQUITY("Shield of Ubiquity", Kind.Item(600, bonus = 4, hands = 1, isBig = true, onlyFor = Trait.WARRIOR)),
    SHORT_WIDE_ARMOR("Short Wide Armor", Kind.Item(400, bonus = 3, slot = Slot.ARMOR, onlyFor = Trait.DWARF)),
    SINGING_AND_DANCING_SWORD("Singing & Dancing Sword", Kind.Item(400, bonus = 2, notFor = Trait.THIEF)),
    SLIMY_ARMOR("Slimy Armor", Kind.Item(200, bonus = 1, slot = Slot.ARMOR)),
    SNEAKY_BASTARD_SWORD("Sneaky Bastard Sword", Kind.Item(400, bonus = 2, hands = 1)),
    SPIKY_KNEES("Spiky Knees", Kind.Item(200, bonus = 1)),
    STAFF_OF_NAPALM("Staff of Napalm", Kind.Item(800, bonus = 5, hands = 1, onlyFor = Trait.WIZARD, burns = true, isFetched = true)),
    STEPLADDER("Stepladder", Kind.Item(400, bonus = 3, isBig = true, onlyFor = Trait.HALFLING)),
    SWISS_ARMY_POLEARM("Swiss Army Polearm", Kind.Item(600, bonus = 4, hands = 2, isBig = true, onlyFor = Trait.HUMAN, isFetched = true)),
    TUBA_OF_CHARM("Tuba of Charm", Kind.Item(300, hands = 1, isBig = true, run = 3)),

    COTION_OF_PONFUSION("Cotion of Ponfusion", Kind.Item(100, once = true, swing = 3)),
    DOPPLEGANGER("Doppleganger", Kind.Item(300, once = true)),
    ELECTRIC_RADIOACTIVE_ACID_POTION("Electric Radioactive Acid Potion", Kind.Item(200, once = true, swing = 5)),
    FLAMING_POISON_POTION("Flaming Poison Potion", Kind.Item(100, once = true, swing = 3, burns = true)),
    FLASK_OF_GLUE("Flask of Glue", Kind.Item(100, once = true)),
    FREEZING_EXPLOSIVE_POTION("Freezing Explosive Potion", Kind.Item(100, once = true, swing = 3)),
    FRIENDSHIP_POTION("Friendship Potion", Kind.Item(200, once = true)),
    INSTANT_WALL("Instant Wall", Kind.Item(300, once = true)),
    INVISIBILITY_POTION("Invisibility Potion", Kind.Item(200, once = true)),
    LOADED_DIE("Loaded Die", Kind.Item(300, once = true)),
    MAGIC_LAMP("Magic Lamp", Kind.Item(500, once = true)),
    MAGIC_MISSILE("Magic Missile", Kind.Item(300, once = true, swing = 5), copies = 2, prints = 1),
    NASTY_TASTING_SPORTS_DRINK("Nasty-Tasting Sports Drink", Kind.Item(200, once = true, swing = 2)),
    POLLYMORPH_POTION("Pollymorph Potion", Kind.Item(1300, once = true)),
    POTION_OF_HALITOSIS("Potion of Halitosis", Kind.Item(100, once = true, swing = 2)),
    PRETTY_BALLOONS("Pretty Balloons", Kind.Item(0, once = true, swing = 5)),
    SLEEP_POTION("Sleep Potion", Kind.Item(100, once = true, swing = 2)),
    TRANSFERRAL_POTION("Transferral Potion", Kind.Item(300, once = true)),
    WAND_OF_DOWSING("Wand of Dowsing", Kind.Item(1100, once = true, isFetched = true)),
    WISHING_RING("Wishing Ring", Kind.Item(500, once = true), copies = 2),
    YUPPIE_WATER("Yuppie Water", Kind.Item(100, once = true)),

    GOLD_PIECES("1,000 Gold Pieces", Kind.LevelUp),
    BOIL_AN_ANTHILL("Boil an Anthill", Kind.LevelUp),
    BRIBE_GM_WITH_FOOD("Bribe GM with Food", Kind.LevelUp),
    CONVENIENT_ADDITION_ERROR("Convenient Addition Error", Kind.LevelUp),
    INVOKE_OBSCURE_RULES("Invoke Obscure Rules", Kind.LevelUp),
    KILL_THE_HIRELING("Kill the Hireling", Kind.LevelUp),
    MUTILATE_THE_BODIES("Mutilate the Bodies", Kind.LevelUp),
    POTION_OF_GENERAL_STUDLINESS("Potion of General Studliness", Kind.LevelUp),
    WHINE_AT_THE_GM("Whine at the GM", Kind.LevelUp),

    HIRELING("Hireling", Kind.Special),
    HOARD("Hoard!", Kind.Special),
    REALLY_IMPRESSIVE_TITLE("Really Impressive Title", Kind.Special),
    STEAL_A_LEVEL("Steal a Level", Kind.Special),
    ;

    val isDoor: Boolean get() = this < BAD_ASS_BANDANA

    val monster: Kind.Monster? get() = kind as? Kind.Monster
    val item: Kind.Item? get() = kind as? Kind.Item
    val being: Kind.Being? get() = kind as? Kind.Being

    /** As it is spoken of in a sentence, which some monsters are by a name. */
    val called: String get() = if (this in NAMED) title else "the $title"

    /** Of each copy, made once, as every view shows most of them. */
    internal val pieces: List<ScannedCard> = List(copies) { ScannedCard(CardSet.MUNCHKIN, name.lowercase() + if (prints > 1) "_${it + 1}" else "", title) }

    companion object {
        private val NAMED = setOf(BIGFOOT, KING_TUT, MR_BONES, PUKACHU, SQUIDZILLA)

        fun deck(areDoors: Boolean): List<Copy> = entries.filter { it.isDoor == areDoors }.flatMap { card -> List(card.copies) { Copy(card, it) } }
    }
}

/** One of the copies of a card, which no other is. */
@Serializable
data class Copy(val card: Card, val number: Int = 0) {
    val piece: ScannedCard get() = card.pieces[number]

    override fun toString() = card.title
}
