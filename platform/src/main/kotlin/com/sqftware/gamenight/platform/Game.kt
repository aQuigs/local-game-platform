package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlinx.serialization.Serializable

/** A place at the table, counted from 0 in the order the players sit. */
@Serializable
@JvmInline
value class Seat(val index: Int)

fun seats(count: Int): List<Seat> = List(count, ::Seat)

/** These seats in turn from the one after [seat], around to [seat] itself where it is one of them. */
fun Collection<Seat>.inTurnAfter(seat: Seat): List<Seat> = sortedBy { it.index }.partition { it.index > seat.index }.let { (after, before) -> after + before }

/** How a game ended: [places] runs from the winners down to last place, and seats that share a place tied. */
data class Outcome(val places: List<Set<Seat>>)

/** The rules of one game, as pure functions over a state [S]. [M] is a move a seat makes, and [V] is what one seat may see. */
interface Game<S, M, V> {
    val name: String
    val players: IntRange
    val options: List<RuleOption<*>>

    /** For someone who has never played, a short paragraph at a time. Every house rule shows in it. */
    fun howToPlay(rules: Rules): List<String>

    /**
     * Deals a new game. Everything random in it comes from [seed], but a newer Kotlin may shuffle differently: keep a game
     * by keeping its state, never its seed and moves.
     */
    fun start(players: Int, rules: Rules, seed: Long): S

    /** Every move [seat] may make now: none when there is nothing it can do, and none for anyone once the game is over. */
    fun legalMoves(state: S, seat: Seat): List<M>

    /** Whether a seat offered the legal move [offered] may make [move]: only that one, unless it stands for many. */
    fun covers(offered: M, move: M): Boolean = offered == move

    /** The seats that play stops without, of those [able] to move. The others may still move, as to slap a pile out of turn. */
    fun waitingOn(state: S, able: Set<Seat>): Set<Seat> = able

    /**
     * What [move] answers, such as the card that a slap is at, where seats race to be the first to make it, and null where they
     * do not. The time a seat took is counted from when this last changed, so a change to anything else does not start it again.
     */
    fun prompt(state: S, move: M): Any? = null

    /**
     * Whether it matters who is first to make a move with a [prompt], as it does not while a slap would be wrong. While it
     * does, every move is held until the other devices have been heard from.
     */
    fun isContested(state: S): Boolean = true

    /**
     * The state after [seat] makes [move], which [Match] has checked is legal. It is a new state: the one passed in is left
     * as it was, since a host may still be showing it.
     */
    fun play(state: S, seat: Seat, move: M): S

    /** [state], which [seat] has just moved to, now that it is known how long it [took]. Only a move that answers a [prompt] is clocked. */
    fun clocked(state: S, seat: Seat, took: Duration): S = state

    /**
     * What happens by itself once everyone has had a moment to see [state], as a pile that has been burned is swept away. Null
     * when the game waits on a seat. Nobody can move until it has happened.
     */
    fun onward(state: S): S? = null

    /** Only ever built on the host, so what [seat] may not see never leaves it. */
    fun view(state: S, seat: Seat): V

    /** Null while the game is still being played. */
    fun outcome(state: S): Outcome?
}
