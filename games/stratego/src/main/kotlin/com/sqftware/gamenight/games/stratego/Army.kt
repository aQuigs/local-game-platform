package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.SoldierRole.BOMB
import com.sqftware.gamenight.table.SoldierRole.CANNON
import com.sqftware.gamenight.table.SoldierRole.CAPTAIN
import com.sqftware.gamenight.table.SoldierRole.COLONEL
import com.sqftware.gamenight.table.SoldierRole.FLAG
import com.sqftware.gamenight.table.SoldierRole.GENERAL
import com.sqftware.gamenight.table.SoldierRole.LIEUTENANT
import com.sqftware.gamenight.table.SoldierRole.MAJOR
import com.sqftware.gamenight.table.SoldierRole.MARSHAL
import com.sqftware.gamenight.table.SoldierRole.MINER
import com.sqftware.gamenight.table.SoldierRole.SCOUT
import com.sqftware.gamenight.table.SoldierRole.SERGEANT
import com.sqftware.gamenight.table.SoldierRole.SPY
import com.sqftware.gamenight.table.Square
import kotlin.random.Random

/** How many of each an army of two has, one of more, for which there is half the room, and one that fights over a castle. */
internal val army = mapOf(FLAG to 1, BOMB to 6, SPY to 1, SCOUT to 8, MINER to 5, SERGEANT to 4, LIEUTENANT to 4, CAPTAIN to 4, MAJOR to 3, COLONEL to 2, GENERAL to 1, MARSHAL to 1)
internal val smallArmy = mapOf(FLAG to 1, BOMB to 3, SPY to 1, SCOUT to 3, MINER to 3, SERGEANT to 2, LIEUTENANT to 2, CAPTAIN to 2, MAJOR to 1, COLONEL to 1, GENERAL to 1, MARSHAL to 1)
internal val besiegers = mapOf(CANNON to 2, SPY to 1, SCOUT to 4, SERGEANT to 3, LIEUTENANT to 3, CAPTAIN to 3, MAJOR to 2, GENERAL to 1, MARSHAL to 1)

internal val SoldierRole.isMovable get() = this != FLAG && this != BOMB

/** Whether this takes [other] when it attacks it, or null if each takes the other. */
internal fun SoldierRole.beaten(other: SoldierRole): Boolean? = when {
    this == CANNON || this == other -> null
    this == MINER && other == BOMB || this == SPY && other == MARSHAL || other == CANNON -> true
    else -> this > other
}

/** How far back to keep each that does not belong in front. */
private val rear = mapOf(MINER to 2.0, SPY to 1.5, GENERAL to 1.0, MARSHAL to 1.0, SERGEANT to 1.0, BOMB to 1.5, CANNON to 1.0)

/** [seat]'s [army] as a player might arrange it in its [home], which is so many [files] wide and goes row by row from the back: those to keep for later behind the rest. */
internal fun arranged(seat: Seat, army: Map<SoldierRole, Int>, home: List<Square>, files: Int, random: Random, empty: Square? = null): Map<Square, Man> {
    val placed = if (FLAG in army) guarded(files, random) else emptyMap()
    val left = army.flatMap { (role, count) -> List(count - placed.values.count { it == role }) { role } }
    val others = home.indices.filter { it !in placed && home[it] != empty }.shuffled(random).sortedByDescending { it / files }

    return (placed + others.zip(left.fromTheFront(random))).entries.associate { (at, role) -> home[at] to Man(seat, role) }
}

/** A flag on the back row, with a bomb or two beside it. */
private fun guarded(files: Int, random: Random): Map<Int, SoldierRole> {
    val flag = random.nextInt(files)
    val beside = listOfNotNull((flag - 1).takeIf { it >= 0 }, (flag + 1).takeIf { it < files }, flag + files)

    return mapOf(flag to FLAG) + beside.filter { random.nextInt(4) > 0 }.associateWith { BOMB }
}

private fun List<SoldierRole>.fromTheFront(random: Random) = map { it to (rear[it] ?: 0.0) + random.nextDouble() * 2.5 }.sortedBy { it.second }.map { it.first }
