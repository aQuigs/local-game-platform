package com.sqftware.gamenight.platform

import kotlinx.serialization.Serializable

/** A place at the table, counted from 0 in the order the players sit. */
@Serializable(with = SeatAsNumber::class)
data class Seat(val index: Int)

fun seats(count: Int): List<Seat> = List(count, ::Seat)

/** How a game ended: [places] runs from the winners down to last place, and seats that share a place tied. */
data class Outcome(val places: List<Set<Seat>>)

/**
 * The rules of one game, as pure functions over a state [S] that is a plain value. Nothing is kept between calls, so a host
 * can save a state, replay it or hand it to a test. [M] is a move a seat makes, and [V] is what one seat is allowed to see.
 */
interface Game<S, M, V> {
    val name: String

    /** How many can play. */
    val players: IntRange

    /** The house rules a table may set before play. */
    val options: List<RuleOption<*>>

    /**
     * How the game is played at a table with these [rules], a short paragraph at a time, for someone who never has: what
     * they are trying to do, what they do on a turn, and what any special card does. Every house rule shows in it.
     */
    fun howToPlay(rules: Rules): List<String>

    /**
     * Deals a new game. Everything random in it comes from [seed], so the same seed and moves give the same game. That holds
     * within one build of the app, not across them, since a newer Kotlin may shuffle differently: keep a game by keeping
     * its state, never its seed and moves.
     */
    fun start(players: Int, rules: Rules, seed: Long): S

    /** Every move [seat] may make now: none when it is not theirs to act, and none for anyone once the game is over. */
    fun legalMoves(state: S, seat: Seat): List<M>

    /**
     * The state after [seat] makes [move], which must be one of [legalMoves]. [Match] checks that, so the rules need not.
     * It is a new state: the one passed in is left as it was, since a host may still be showing it.
     */
    fun play(state: S, seat: Seat, move: M): S

    /** What [seat] may see. Only ever built on the host, so what a seat may not see never leaves it. */
    fun view(state: S, seat: Seat): V

    /** How the game ended, or null while it is still being played. */
    fun outcome(state: S): Outcome?
}
