package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TowerTune

/** The spaces that [seat] may take as its home, send its pawn to or set the Dragon down on. */
internal fun DarkTowerState.inReach(seat: Seat): Set<Space> = when {
    phase == Phase.Choosing -> if (seat in world.bands) emptySet() else (Kingdom.entries - world.bands.values.map { it.home }.toSet()).map { Realm.space(Place.CITADEL, it) }.toSet()
    seat != turn -> emptySet()
    phase is Phase.Stepping && band.curse == null -> Realm.reach(band, phase.from, world.dragon, rules.pegasusMode)
    phase == Phase.Banishing -> Realm.spaces.filter { it.place == Place.PLAIN && it != world.dragon }.toSet() - world.bands.values.map { it.at }.toSet()
    else -> emptySet()
}

/** With [seat] at the Citadel of [home]. Once everyone has one, the first of them begins. */
internal fun DarkTowerState.settled(seat: Seat, home: Kingdom): DarkTowerState {
    val isShort = rules[DarkTower.level] == DarkTower.SHORT
    val band = Band(home, stage = if (isShort) Band.BACK else 0, items = Item.entries.filterTo(mutableSetOf()) { if (it == Item.PEGASUS) rules.pegasusMode.isKept else isShort })
    val now = with(world.with(seat, band))

    return if (now.world.bands.size < players) now else now.show("goes first") {
        play(TowerTune.THEME)
        Phase.Stepping(now.band.at)
    }
}

/** The place whose key is pressed where the pawn is now. One that has flown into the next kingdom has yet to cross its frontier. */
internal val DarkTowerState.place get() = when {
    band.curse != null -> Place.PLAIN
    band.at.kingdom == band.kingdom -> band.at.place
    else -> Place.FRONTIER
}

/** What comes [next] once the tower has shown all it had to. */
internal fun DarkTowerState.entered(next: Phase): DarkTowerState = when (next) {
    is Phase.Battle -> show { fought(next) }
    Phase.TurnOver -> passed()
    else -> copy(phase = next)
}

/** With the turn of whoever is next begun, who has heard only what everyone else has of the last. */
internal fun DarkTowerState.passed(): DarkTowerState {
    val order = seats.sortedBy { world.bands.getValue(it).home }
    val next = order[(order.indexOf(turn) + 1) % players]

    return copy(now = now.copy(said = now.heard), turn = next, round = if (next == first) minOf(round + 1, MOST) else round, phase = Phase.Stepping(world.bands.getValue(next).at))
}

/** The round that is on still counts. */
internal fun DarkTowerState.retreating(): DarkTowerState {
    val (beats, next) = phase as Phase.Showing

    return with(said = Notice("retreats", turn)).run {
        copy(now = now.copy(isFought = false), phase = Phase.Showing(beats.map { it.copy(isFought = false) }, (next as Phase.Battle).copy(isRetreating = true)))
    }
}
