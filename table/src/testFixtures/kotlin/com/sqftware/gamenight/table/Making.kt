package com.sqftware.gamenight.table

import kotlin.random.Random
import org.junit.Assert.assertEquals

/** What a match would have [seat] choose from. */
fun <S> Game<S>.offered(state: S, seat: Seat): List<Choice<S>> = if (outcome(state) == null && (onward(state) == null || canBeStopped(state))) choices(state, seat) else emptyList()

/** Whether all of [other] is in this part of a board. */
operator fun PilePlace.Cell.contains(other: PilePlace.Cell): Boolean =
    other.column >= column && other.row >= row && other.column + other.columns <= column + columns && other.row + other.rows <= row + rows

/** Whether any of [other] is under or over this. */
fun PilePlace.Cell.isOver(other: PilePlace.Cell): Boolean =
    column < other.column + other.columns && other.column < column + columns && row < other.row + other.rows && other.row < row + rows

fun <S> Game<S>.legalMoves(state: S, seat: Seat): List<Move> = offered(state, seat).map { it.move }

/** [state] once [seat] has made [move], which it must have been offered. */
fun <S> Game<S>.play(state: S, seat: Seat, move: Move): S {
    val offered = offered(state, seat)
    val covering = offered.filter { it.move.covers(move) }
    assertEquals("$seat makes $move, offered ${offered.map { it.move }}: choices that cover it", 1, covering.size)

    return covering.single().effect(move)
}

/** What [move] answers, if [seat] makes it. */
fun <S> Game<S>.prompt(state: S, seat: Seat, move: Move): Any? = offered(state, seat).single { it.move == move }.prompt

/** As [play], once all that comes of it has happened. */
fun <S> Game<S>.making(state: S, seat: Seat, move: Move): S = settled(play(state, seat, move))

tailrec fun <S> Game<S>.settled(state: S): S = settled(onward(state) ?: return state)

/** A game that goes on from [state]. */
fun <S> Game<S>.matchFrom(state: S, players: Int, rules: Rules = Rules.DEFAULT): Match<S> {
    val game = object : Game<S> by this {
        override fun start(players: Int, rules: Rules, seed: Long) = state
    }

    return Match.start(game, players, rules, seed = 0)
}

/** Once each of [seats] has resigned in turn, sure of it. */
fun <S> Match<S>.resigning(seats: List<Seat>): Match<S> = seats.fold(this) { match, seat ->
    listOf(EarlyEnd.RESIGNING.ask, EarlyEnd.RESIGNING.yes).fold(match) { before, move -> checkNotNull(before.play(seat, move, before.version)) { "$seat cannot say $move" } }
}

/** The seats that may resign now. */
val Match<*>.mayResign: List<Seat> get() = seats.filter { EarlyEnd.RESIGNING.ask in snapshot(it).moves }

/** How a game went that goes on from [state] with these [moves], to its end, where time runs out instead of each that is null. */
fun <S> Game<S>.results(state: S, players: Int, vararg moves: Pair<Seat, Move>?, rules: Rules = Rules.DEFAULT): Results {
    val over = moves.fold(matchFrom(state, players, rules).settled()) { match, step ->
        val (seat, move) = step ?: return@fold match.timeUp().settled()

        checkNotNull(match.play(seat, move, match.version)) { "$seat cannot make $move" }.settled()
    }

    return checkNotNull(over.results()) { "It is not over" }
}

/** House rules picked at [random]. */
fun Game<*>.anyRules(random: Random): Rules = options.fold(Rules.DEFAULT) { rules, option -> rules.withAny(option, random) }

private fun <T : Any> Rules.withAny(option: RuleOption<T>, random: Random) = with(option, option.choices.random(random))

/** Null where it came to nothing for anyone, which is not told. */
fun Results.line(label: String): List<Int?>? = lines.singleOrNull { it.label == label }?.numbers

/** For whoever plays at random to have some sense. */
val movesShown: Rules = Rules.DEFAULT.with(showMoves, true)

/** More than so many are a crowd, whose games take long. */
private const val CROWD = 10

/** The most whose games are played to the end: all who may play, or where those are a crowd, as many as it is meant for. */
val Game<*>.mostPlayed: Int get() = players.last.takeIf { it <= CROWD } ?: usualMost

/** How many play it where every number is tried: as many as play to the end, and then only as many as may play at all. */
val Game<*>.tables: List<Int> get() = sizes.filter { it <= mostPlayed || it == sizes.last() }

/** How many play it where only a few games of each are played: the fewest, and the most that play to the end. */
val Game<*>.fewestAndMost: Set<Int> get() = setOf(players.first, mostPlayed)
