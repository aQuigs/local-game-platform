package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.with
import kotlin.random.Random

internal val third = Seat(2)

/** The first map of Cities & Knights with nothing on it, and the first of its 3 players, or of so many, having rolled. */
internal fun realm(players: Int = 3) = CitiesKnights.start(players, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), 1).copy(turn = me, phase = Phase.Playing, hasRolled = true)

/** The hills in the middle of that map, around which most of these tests go: a forest, mountains, fields, pastures and more mountains lie about it. */
internal val hills = Box.BASE.layout.first.land.toList()[9]

/** With cities of [seat] at these corners of the [hills], and roads along these sides of them. */
internal fun CatanState.around(seat: Seat, cities: List<Int> = emptyList(), roads: List<Int> = emptyList()) = copy(
    buildings = buildings + cities.associate { hills.corners[it] to Building(seat, isCity = true) },
    routes = routes + roads.associate { hills.sides[it] to Laid(seat, Build.ROAD) },
)

/** With a knight at this corner of them. */
internal fun CatanState.knight(at: Int, seat: Seat, rank: Int = 1, isActive: Boolean = true) = stationing(hills.corners[at], Knight(seat, rank, isActive))

internal fun CatanState.knightAt(at: Int) = realm.knights[hills.corners[at]]

internal fun CatanState.improved(seat: Seat, area: Area, level: Int) = ruled { copy(levels = levels.with(seat, levels[seat.index] + (area to level))) }

internal fun CatanState.landed() = ruled { copy(hasLanded = true) }

/** Holding only this progress card. */
internal fun CatanState.with(card: Print) = copy(held = held.with(turn, listOf(card)))

internal val CatanState.card get() = Move.Play(Piles.held(turn), listOf(0), Piles.played(turn))

internal fun CatanState.playing(card: Print) = with(card).run { plays(this.card) }

internal fun CatanState.isPlayable(card: Print) = with(card).run { this.card in moves() }

/** Each way things lie as they happen by themselves after these dice, of which the last is a 4, 5 or 6 for the gate of trade, politics or science, and else the ship. */
internal fun CatanState.rolls(vararg dice: Int) = generateSequence(copy(dice = dice.toList(), phase = Phase.Rolled)) { CitiesKnights.onward(it) }.toList()

internal fun touched(at: Int) = hills.corners[at].touched

internal fun marker(area: Area, seat: Seat = me) = Piles.marker(seat, area).let { Move.Flip(it, it) }

/** What a sensible player does next for its cities: improve one, or now and then activate a knight, act with one, or put one or a wall on the board. */
internal fun CatanState.governing(seat: Seat, moves: List<Move>, random: Random): Move? {
    if (own !is Realm) return null

    fun List<Move>.sometimes(of: Int) = randomOrNull(random)?.takeIf { random.nextInt(of) == 0 }
    val flips = moves.filterIsInstance<Move.Flip>()
    val plays = moves.filterIsInstance<Move.Play>()
    val pieces = plays.filter { it.from == Piles.supply(seat) && scenario.builds[it.positions.single()] in setOf(Build.WALL, Build.KNIGHT, Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT) }

    return flips.firstOrNull { flip -> Area.entries.any { flip.from == Piles.marker(seat, it) } }
        ?: flips.filter { Piles.isCorner(it.from) }.sometimes(of = 2)
        ?: plays.filter { Piles.isCorner(it.from) }.sometimes(of = 6)
        ?: pieces.sometimes(of = 3)
}
