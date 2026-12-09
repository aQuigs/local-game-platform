package com.sqftware.gamenight

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableGame
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.sensibleMove
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Snapshot
import kotlin.random.Random

/** A player of one game that makes each [sensibleMove] once, however often a test asks it. */
class SensiblePlayer(seed: Long) {
    private val random = Random(seed)
    private var answered: Int? = null

    /** The move it makes of what [snapshot] offers its seat, or null when that is nothing it has not answered already. */
    fun answer(snapshot: Snapshot<CardMove, TableView>?): CardMove? {
        if (snapshot == null || snapshot.outcome != null || snapshot.moves.isEmpty() || snapshot.offeredSince == answered) {
            return null
        }
        answered = snapshot.offeredSince

        return snapshot.sensibleMove(random)
    }
}

/** A player for each seat of a table of [seats], the same ones whenever asked: so a game can be played out twice alike. */
fun sensiblePlayers(seats: Int) = List(seats) { SensiblePlayer(seed = it.toLong()) }

/** Every move of a game, and everything the game said after one. */
class PlayedOut(val moves: List<Pair<Seat, CardMove>>, val said: List<String>)

/**
 * The game [this] deals from [seed], with each seat playing as its player in [players] does, off any screen. Null if it
 * is still going after [atMost] moves.
 */
fun <S> TableGame<S>.playedOut(seed: Long, players: List<SensiblePlayer>, atMost: Int): PlayedOut? {
    var match = Match.start(this, players.size, Rules.DEFAULT, seed)
    val moves = mutableListOf<Pair<Seat, CardMove>>()
    val said = mutableListOf<String>()

    while (match.outcome == null) {
        val before = moves.size

        for (seat in match.seats) {
            val move = players[seat.index].answer(match.snapshot(seat)) ?: continue

            val played = checkNotNull(match.play(seat, move, match.version))
            val steps = generateSequence(played) { it.onward }.toList()
            match = steps.last()
            moves += seat to move
            said += steps.mapNotNull { it.snapshot(seat).view.notice?.text }
        }

        if (moves.size > atMost) {
            return null
        }
        check(moves.size > before) { "nobody has a move in the game from $seed, and it is not over" }
    }

    return PlayedOut(moves, said)
}

/**
 * A shuffle of Shithead for two from which [seat], with [sensiblePlayers] in both seats, gets to do everything a player
 * does in play: take the pile and play a card it cannot see, with the pile burned along the way, in a
 * game short enough to play by touch. It is found by playing games out, not kept as a number, since a newer Kotlin may
 * shuffle differently.
 */
fun aShuffleThatShowsEverything(seat: Seat): Long = (1L..1_000L).first { seed ->
    val game = Shithead.playedOut(seed, sensiblePlayers(2), atMost = 120) ?: return@first false
    val mine = game.moves.filter { it.first == seat }.map { it.second }

    mine.any { it is CardMove.Take } &&
        mine.any { it is CardMove.Play && it.from == Shithead.blind(seat) } &&
        game.said.any { "burns the pile" in it }
}
