package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.capitalized
import kotlinx.serialization.Serializable

/** In the order that they are found. */
enum class Key(val picture: TowerPicture) {
    BRASS(TowerPicture.BRASS_KEY),
    SILVER(TowerPicture.SILVER_KEY),
    GOLD(TowerPicture.GOLD_KEY),
    ;

    val title = capitalized(name)

    /** The one that the tower offers once this one is turned down. */
    val next get() = entries[(ordinal + entries.size - 1) % entries.size]
}

enum class Item(val picture: TowerPicture) {
    BEAST(TowerPicture.BEAST),
    SCOUT(TowerPicture.SCOUT),
    HEALER(TowerPicture.HEALER),
    SWORD(TowerPicture.SWORD),
    PEGASUS(TowerPicture.PEGASUS),
}

/** A house rule: whether every band always has Pegasus, and so never spends it, and whether it flies over a frontier. */
enum class PegasusMode(val word: String, val isKept: Boolean = true, val isOverFrontiers: Boolean = true) {
    OFF("Off", isKept = false),
    ON("On"),
    IN_KINGDOM("Kingdom only", isOverFrontiers = false),
}

internal val Rules.pegasusMode get() = PegasusMode.entries[this[DarkTower.pegasus]]

/** What can be robbed. */
@Serializable
data class Purse(val warriors: Int, val gold: Int) {
    /** A quarter of each, which is what a robber takes, and what that leaves. */
    val robbed: Pair<Purse, Purse> get() = Purse(quarter(warriors), quarter(gold)).let { taken -> taken to Purse(warriors - taken.warriors, gold - taken.gold) }

    operator fun plus(other: Purse) = Purse(minOf(warriors + other.warriors, MOST), minOf(gold + other.gold, MOST))
}

/** The most that anyone, the Dragon too, has of anything. */
internal const val MOST = 99

/** As the tower works it out, which is a little less: of the tens, and then of the rest. */
internal fun quarter(count: Int) = count / 10 * 10 / 4 + count % 10 / 4

/** The warriors of a player, with all that they carry. */
@Serializable
data class Band(
    val home: Kingdom,
    val at: Space = Realm.space(Place.CITADEL, home),
    val warriors: Int = 10,
    val gold: Int = 30,
    val food: Int = 25,
    /** How many frontiers it has crossed and keys it has found, which come by turns. */
    val stage: Int = 0,
    val items: Set<Item> = emptySet(),
    /** What a curse has left it with, which nobody sees before the tower shows it in its own next turn. */
    val curse: Purse? = null,
    /** Whether it has been at its Citadel since it last went into battle or to a Bazaar, and so gets no warriors there. */
    val isRested: Boolean = false,
) {
    val kingdom get() = home.after((stage + 1) / 2)
    val keys get() = Key.entries.take(stage / 2)

    /** The one to be found in the kingdom that it is in. */
    val missingKey get() = Key.entries.getOrNull(stage / 2).takeIf { !isOpen }

    /** Whether the frontier ahead opens to it. */
    val isOpen get() = stage % 2 == 0

    /** Whether it is home again with all three keys. */
    val isBack get() = stage == BACK

    /** The kingdoms that Pegasus may take it to. */
    fun skies(mode: PegasusMode) = if (Item.PEGASUS in items) setOf(kingdom, if (isOpen && mode.isOverFrontiers) kingdom.after(1) else kingdom) else emptySet()

    val ration get() = (warriors - 1) / 15 + 1

    /** Its warriors, in words. */
    val army get() = "${Count(warriors, "warrior", "warriors")}"

    val purse get() = Purse(warriors, gold)

    /** With so much, or as much of it as it can have. */
    fun holding(warriors: Int = this.warriors, gold: Int = this.gold, food: Int = this.food): Band {
        val many = minOf(warriors, MOST)

        return copy(warriors = many, gold = minOf(gold, many * 6 + if (Item.BEAST in items) 50 else 0, MOST), food = minOf(food, MOST))
    }

    companion object {
        const val BACK = 7
    }
}
