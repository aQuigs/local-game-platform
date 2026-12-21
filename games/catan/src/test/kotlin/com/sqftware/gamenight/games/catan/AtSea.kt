package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.with

// What the tests of its expansions set up alike

/** The rules that Catan is played by with this one. */
internal val Expansion.rules get() = Rules.DEFAULT.with(Catan.expansion, EXPANSIONS.indexOf(this))

/** Those of each scenario. */
internal val everyRules = EXPANSIONS.flatMap { expansion -> (expansion as? Book)?.scenarios?.map { expansion.rules.with(expansion.scenario, it.number) } ?: listOf(expansion.rules) }

internal val me = Seat(0)
internal val other = Seat(1)

/** The colors that nobody plays with two players. */
internal val white = Seat(2)
internal val orange = Seat(3)

internal val CatanState.tokens get() = duel!!.tokens

internal fun CatanState.bargains() = plays(Piles.tokens(turn).touched)

internal fun start(voyage: Scenario = Scenario.NEW_SHORES, players: Int = 3, seed: Long = 1, isVaried: Boolean = false) =
    Catan.start(players, Seafarers.rules.with(Seafarers.scenario, voyage.number).with(Seafarers.varied, isVaried), seed)

/** The rules of Traders & Barbarians by this scenario of its book. */
internal val Scenario.told get() = TradersBarbarians.rules.with(TradersBarbarians.scenario, number)

/** Its first player having rolled, with nothing on the board yet. */
internal fun tale(scenario: Scenario, players: Int = 3, seed: Long = 1, rules: Rules = scenario.told) = Catan.start(players, rules, seed).copy(turn = me, phase = Phase.Playing, hasRolled = true)

/** With the [first] to place anything having rolled the highest. */
internal fun CatanState.startedBy(first: Seat) = Catan.onward(copy(phase = Phase.Opening(setOf(first), emptySet(), seats.map { listOf(1, 1) }, seats.map { 1 })))!!

internal fun CatanState.moves(seat: Seat = turn) = Catan.legalMoves(this, seat)

internal fun CatanState.plays(move: Move, seat: Seat = turn) = Catan.play(this, seat, move)

/** By a second tap of the same place, as the first only aims there. */
internal fun CatanState.places(piece: Build, to: PileId) = build(piece, to).let { plays(it).plays(it) }

internal fun CatanState.with(vararg buildings: Pair<Corner, Seat>) = copy(buildings = this.buildings + buildings.associate { (corner, seat) -> corner to Building(seat) })

internal fun CatanState.laying(build: Build, sides: List<Side>, seat: Seat = me) = copy(routes = routes + sides.associateWith { Laid(seat, build) })

internal fun CatanState.sailing(sides: List<Side>, seat: Seat = me) = laying(Build.SHIP, sides, seat)

/** Holding only this card. */
internal fun CatanState.with(card: Print) = copy(held = held.with(turn, listOf(card)))

/** Each way things lie as they happen by themselves from here on. */
internal val CatanState.unfolding get() = generateSequence(this) { Catan.onward(it) }.toList()

/** And after these [dice]. */
internal fun CatanState.rolls(vararg dice: Int) = copy(dice = dice.toList(), phase = Phase.Rolled).unfolding
