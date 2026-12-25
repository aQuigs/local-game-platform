package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.games.weredoomed.Civilization.AUTOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.CORPORATOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.DEMOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.TECHNOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.THEOCRACY
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** The seats of [table], by the civilization that each has there. */
internal val AUTO = Seat(0)
internal val DEMO = Seat(1)
internal val CORP = Seat(2)
internal val THEO = Seat(3)
internal val TECH = Seat(4)

/** Five players, one of each civilization, each with ten of both tokens, and fifty in the Project, on the turn of the first. */
internal fun table(left: Int = 600, project: Int = 50, purse: Purse = Purse(10, 10), players: Int = 5): DoomedState =
    DoomedState(Rules.DEFAULT, seed = 1, left, listOf(AUTOCRACY, DEMOCRACY, CORPORATOCRACY, THEOCRACY, TECHNOCRACY).let { all -> List(players) { all[it % all.size] } }, Event.entries).run {
        copy(purses = List(players) { purse } + List(PLAYING_ALONG.size) { Purse() }, project = project, round = 1, stage = Stage.Act(AUTO, AUTO))
    }

internal fun DoomedState.having(seat: Seat, resources: Int = this[seat].resources, influence: Int = this[seat].influence) = copy(purses = purses.with(seat, Purse(resources, influence)))

internal fun DoomedState.moves(seat: Seat): List<Move> = WereDoomed.choices(this, seat).map { it.move }

internal fun DoomedState.makes(seat: Seat, move: Move): DoomedState =
    checkNotNull(WereDoomed.choices(this, seat).singleOrNull { it.move == move }) { "$seat can't make $move, but ${moves(seat)}" }.effect(move)

internal fun DoomedState.says(seat: Seat, words: String) = makes(seat, moves(seat).single { it is Move.Say && it.word == words })

internal fun DoomedState.points(seat: Seat, at: Seat) = makes(seat, Move.Point(at))

internal fun DoomedState.does(seat: Seat, action: Action, at: Seat? = null) =
    makes(seat, if (at == null) Move.PointAt(WereDoomed.action(action), 0) else moves(seat).filterIsInstance<Move.Play>().single { it.from == WereDoomed.action(action) && it.to == cardOf(at) })

internal fun DoomedState.onTurn(seat: Seat) = copy(stage = Stage.Act(seat, seat), asks = emptyList())

internal fun DoomedState.draws(event: Event, by: Seat = AUTO): DoomedState = copy(deck = listOf(event) + (deck - event), stage = Stage.Draw, coin = by).makes(by, WereDoomed.draw)

/** Has [by] draw [event], and read it if that needs doing. */
internal fun DoomedState.drawn(event: Event, by: Seat = AUTO): DoomedState = draws(event, by).run { if (asks.lastOrNull() is Ask.Read) makes(by, WereDoomed.finish) else this }

/** With [event] in the hand of [seat]. */
internal fun DoomedState.dealt(event: Event, seat: Seat): DoomedState = copy(deck = deck - event, hands = hands.with(seat, hands[seat.index] + event))

private fun DoomedState.playing(seat: Seat, event: Event): List<Move> = hands[seat.index].indexOf(event).let { at -> moves(seat).filter { it is Move.PointAt && it.pile == WereDoomed.held(seat) && it.position == at } }

internal fun DoomedState.canPlay(seat: Seat, event: Event) = playing(seat, event).isNotEmpty()

/** Plays [event] from the hand of [seat], and where it can answer several, on what [by] did. */
internal fun DoomedState.plays(seat: Seat, event: Event, by: Seat? = null) = makes(seat, playing(seat, event).single { by == null || by.named in (it as Move.PointAt).word.orEmpty() })

/** Everyone who may points at [seat], and so many seconds go by for all to see it. */
internal fun DoomedState.allPoint(at: Seat): DoomedState = (asks.last() as Ask.Pick).of.fold(this) { state, voter -> state.points(voter, at) }.passing(2)

internal fun DoomedState.passing(seconds: Int): DoomedState = generateSequence(this) { WereDoomed.timeUp(it) }.elementAt(seconds)

/** Has [seat] take, give or discard this many of a [token], [with] another if it is not its own. */
internal fun DoomedState.hands(seat: Seat, token: Token, many: Int, with: Seat? = null): DoomedState = generateSequence(this) { state ->
    val way = (state.asks.last() as Ask.Tokens).way
    val (from, to) = if (with == null) tokensOf(seat, token) to WereDoomed.bag(token) else if (way == Way.GIVE) tokensOf(seat, token) to tokensOf(with, token) else tokensOf(with, token) to tokensOf(seat, token)

    state.makes(seat, state.moves(seat).filterIsInstance<Move.Play>().single { it.from == from && it.to == to })
}.elementAt(many)

/** Goes on until the rocket flies. */
internal fun DoomedState.boarded(): DoomedState = WereDoomed.settled(copy(left = 0, stage = Stage.Resolve, asks = emptyList()).goingOn())

internal val DoomedState.seated: List<Seat> get() = (stage as Stage.Over).seated

/** Sure that no card or token is ever lost or made. */
internal fun DoomedState.assertWhole(told: String) {
    assertEquals("$told: twice over, or gone", Event.entries.filter { rules[WereDoomed.inRoom] || !it.isInRoom }, (deck + hands.flatten() + laid.map { it.event }).sorted())
    for (token in Token.entries) assertTrue("$told: more $token than there are", bag(token) >= 0)
    assertTrue("$told: less than nothing in $purses", purses.all { it.resources >= 0 && it.influence >= 0 } && project >= 0)
}
