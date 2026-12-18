package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune

/** The space that the pawn was on when the turn began. */
private val Show.from get() = (state.phase as Phase.Stepping).from

/** What comes of the key that is pressed where the pawn is. */
internal fun Show.pressed(): Phase {
    band.curse?.let { return cursed(it) }

    if (band.at != from && band.at !in from.touching && !state.rules.pegasusMode.isKept) band = band.copy(items = band.items - Item.PEGASUS)
    eat()

    return if (band.warriors == 0) over() else met(state.place)
}

private fun Show.met(place: Place): Phase {
    if (place in setOf(Place.TOMB, Place.RUIN, Place.BAZAAR, Place.DARKTOWER)) band = band.copy(isRested = false)

    return when (place) {
        Place.PLAIN -> moved()
        Place.TOMB, Place.RUIN -> opened()
        Place.BAZAAR -> bazaar()
        Place.SANCTUARY, Place.CITADEL -> sheltered(isAtHome = place == Place.CITADEL && band.isBack)
        Place.FRONTIER -> crossed()
        Place.DARKTOWER -> besieged()
    }
}

/** A turn that a curse takes. Only now does its band see what it took. */
private fun Show.cursed(curse: Purse): Phase {
    light(TowerPicture.CURSED, mine("is cursed"), tune = TowerTune.ROUND_LOST)
    band = band.copy(curse = null)
    count(curse)
    eat()

    return over()
}

private fun Show.eat() {
    val left = band.food - band.ration
    val isLow = left < band.ration * 4
    band = band.holding(food = maxOf(left, 0))

    when {
        left < 0 -> {
            bury(1)
            if (band.warriors > 0) play(TowerTune.DEATH_MARCH, Notice("Hunger takes a warrior"))
        }
        isLow -> play(TowerTune.LOW_FOOD, mine("is low on food"))
        else -> atOnce()
    }
}

/** The end of a turn, or of the game for a player alone who has nobody left. */
internal fun Show.over(said: Notice? = null): Phase {
    if (band.warriors > 0) {
        play(TowerTune.TURN_OVER, said)

        return Phase.TurnOver
    }

    countWarriors(picture = TowerPicture.WARRIORS, tune = TowerTune.DEATH_MARCH)
    end(mine("is defeated"), number = 0)

    return Phase.Over(score = null)
}

/** Nobody is ever out, but for a player alone. */
internal fun Show.bury(count: Int) {
    band = band.holding(warriors = maxOf(band.warriors - count, if (state.isAlone) 0 else 1))
}

private fun Show.count(now: Purse) {
    countWarriors(now.warriors)
    countGold(now.gold)
}

private fun Show.moved(): Phase = when (roll()) {
    in 0..2 -> lost()
    in 3..4 -> attacked()
    in 5..7 -> plagued()
    in 8..10 -> ambushed()
    else -> {
        play(TowerTune.BEEP, Notice("A safe move for $name"))
        over()
    }
}

private fun Show.lost(): Phase {
    if (Item.SCOUT in band.items) {
        light(TowerPicture.LOST, mine("is lost"))
        light(TowerPicture.SCOUT, Notice("$name's Scout finds a way"))

        return Phase.Stepping(band.at)
    }

    light(TowerPicture.LOST, mine("is lost"), tune = TowerTune.FAILURE)
    band = band.copy(at = from)

    return over()
}

private fun Show.attacked(): Phase {
    light(TowerPicture.DRAGON, Notice("The Dragon attacks $name"), tune = TowerTune.DRAGON)

    if (Item.SWORD in band.items) {
        band = band.copy(items = band.items - Item.SWORD)
        light(TowerPicture.SWORD, mine("slays the Dragon"), tune = TowerTune.DRAGON_SLAIN)
        count(band.purse + world.hoard)
        world = World(world.bands)

        return over()
    }

    val (taken, left) = band.purse.robbed
    world = world.copy(hoard = world.hoard + taken)
    count(left)

    return Phase.Banishing
}

private fun Show.plagued(): Phase {
    val isCured = Item.HEALER in band.items
    light(TowerPicture.PLAGUE, Notice("Plague strikes $name"), tune = if (isCured) TowerTune.BEEP else TowerTune.DEATH_MARCH)

    if (isCured) {
        light(TowerPicture.HEALER, Notice("$name's Healer cures them"))
        countWarriors(band.warriors + 2)
    } else {
        bury(2)
        if (band.warriors > 0) countWarriors()
    }

    return over()
}

/** A door that opens and shuts again is one recording, as on the real tower, so that nothing comes between the two. It is found empty as it shuts. */
private fun Show.opened(): Phase {
    val found = roll()

    if (found in 0..1) {
        val opens = TowerTune.DOOR_OPENS.millis
        play(TowerTune.DOOR_OPENS_AND_SHUTS, hold = opens)
        pause(mine("finds nothing"), hold = TowerTune.DOOR_OPENS_AND_SHUTS.millis - opens)

        return over()
    }

    play(TowerTune.DOOR_OPENS)

    return if (found in 2..11) ambushed() else treasure()
}

/** Gold, and then something else, which comes to nothing where it is of no use. */
internal fun Show.treasure(): Phase {
    fun find(item: Item, words: String, tune: TowerTune = TowerTune.BEEP) {
        band = band.copy(items = band.items + item)
        light(item.picture, mine("finds $words"), tune = tune)
    }

    countGold(band.gold + roll(13..20))

    when (roll()) {
        in 0..9 -> band.missingKey?.let { key ->
            band = band.copy(stage = band.stage + 1)
            light(key.picture, mine("finds the ${key.title} Key"))
        }
        in 10..11 -> find(Item.PEGASUS, "Pegasus", TowerTune.PEGASUS)
        in 12..13 -> if (Item.SWORD !in band.items) find(Item.SWORD, "the Sword")
        else -> if (!state.isAlone) {
            ask(TowerPicture.WIZARD, mine("finds the Wizard"))

            return Phase.Cursing
        }
    }

    return over()
}

/** What the Wizard's [victim] loses is gained at once, while the victim has yet to see it. */
internal fun Show.enriched(victim: Seat): Phase {
    val theirs = world.bands.getValue(victim)
    // What an earlier curse has taken, they have yet to see
    val (taken, left) = (theirs.curse ?: theirs.purse).robbed
    world = world.with(victim, theirs.copy(curse = left))
    count(band.purse + taken)

    return over()
}

/** Each of the three is given by itself, to whoever has next to none of it. */
private fun Show.sheltered(isAtHome: Boolean): Phase {
    play(TowerTune.SANCTUARY)

    val warriors = when {
        isAtHome && band.isRested -> 0
        band.warriors <= 4 -> roll(5..8)
        isAtHome && band.warriors <= 24 -> band.warriors
        else -> 0
    }
    val food = if (band.food <= 5) roll(9..16) else 0
    val gold = if (band.gold <= 7) roll(9..16) else 0

    band = band.copy(isRested = band.isRested || isAtHome)
    if (warriors > 0) countWarriors(band.warriors + warriors)
    if (food > 0) countFood(band.food + food)
    if (gold > 0) countGold(band.gold + gold)

    return over()
}

private fun Show.crossed(): Phase {
    play(TowerTune.FRONTIER)

    if (band.isOpen) {
        band = band.copy(stage = band.stage + 1)

        return over(mine("crosses into ${band.kingdom.title}"))
    }

    light(TowerPicture.KEY_MISSING, mine("has no key"), tune = TowerTune.FAILURE)
    band = band.copy(at = from)

    return over()
}
