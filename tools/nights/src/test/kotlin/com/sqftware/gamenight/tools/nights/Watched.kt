package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableGame
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.platform.seats
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

/** One state of a game being watched, and the move that led to it from the one [before]. */
internal class Step<S>(val deal: Deal<S>, val version: Int, val state: S, val seat: Seat?, val move: CardMove?, val before: Step<S>?)

/** One game dealt, and every state the table has been in since, for a test to hold what the phones are told against. */
internal class Deal<S>(private val game: TableGame<S>, players: Int) {
    private val steps = ConcurrentHashMap<Int, Step<S>>()
    val seats = seats(players)
    val hasHands get() = game.hasHands

    /** Only a state the table has really been in is ever looked at: a move that lost a race leads to one that never is. */
    @Synchronized
    fun reached(step: Step<S>) {
        var new: Step<S>? = step
        while (new != null && steps.putIfAbsent(new.version, new) == null) new = new.before
    }

    @get:Synchronized
    val latest: Int get() = steps.size - 1

    /** Who made the move to [version], and the move. */
    fun moveTo(version: Int): Pair<Seat, CardMove>? = steps[version]?.let { step -> step.seat?.let { it to step.move!! } }

    fun offered(version: Int, seat: Seat): List<CardMove> = steps.getValue(version).state.let { if (game.onward(it) == null) game.legalMoves(it, seat) else emptyList() }

    fun snapshot(version: Int, seat: Seat): Snapshot<CardMove, TableView>? = steps[version]?.let { step ->
        val toAct = game.waitingOn(step.state, able = seats.filterTo(mutableSetOf()) { offered(version, it).isNotEmpty() })

        Snapshot(version, game.view(step.state, seat), offered(version, seat), offeredSince(version, seat), toAct, game.outcome(step.state), promptedSince(version, seat))
    }

    private fun promptedSince(version: Int, seat: Seat): List<Int?> {
        fun prompt(version: Int, move: CardMove) = game.prompt(steps.getValue(version).state, move)
        val isPrompted = seats.any { other -> offered(version, other).any { prompt(version, it) != null } }

        return offered(version, seat).filter { isPrompted }.map { move ->
            prompt(version, move)?.let { by -> (version downTo 1).firstOrNull { move !in offered(it - 1, seat) || prompt(it - 1, move) != by } ?: 0 }
        }
    }

    private fun offeredSince(version: Int, seat: Seat): Int {
        val now = offered(version, seat)
        var since = version
        while (since > 0 && steps.getValue(since).seat != seat && offered(since - 1, seat) == now) since--

        return since
    }
}

/** A game played as it is, with every state it passes through kept. */
internal class Watched<S>(val game: TableGame<S>) : Game<Step<S>, CardMove, TableView> {
    /** The game dealt last. */
    @Volatile
    var deal: Deal<S>? = null

    override val name: String get() = game.name
    override val players: IntRange get() = game.players
    override val options: List<RuleOption<*>> get() = game.options

    override fun howToPlay(rules: Rules) = game.howToPlay(rules)

    override fun start(players: Int, rules: Rules, seed: Long): Step<S> {
        val deal = Deal(game, players).also { this.deal = it }

        return Step(deal, version = 0, game.start(players, rules, seed), seat = null, move = null, before = null).also(deal::reached)
    }

    override fun legalMoves(state: Step<S>, seat: Seat) = game.legalMoves(state.state, seat)

    override fun covers(offered: CardMove, move: CardMove) = game.covers(offered, move)

    override fun prompt(state: Step<S>, move: CardMove) = game.prompt(state.state, move)

    override fun isContested(state: Step<S>) = game.isContested(state.state)

    override fun waitingOn(state: Step<S>, able: Set<Seat>) = game.waitingOn(state.state, able)

    override fun play(state: Step<S>, seat: Seat, move: CardMove) =
        Step(state.deal, state.version + 1, game.play(state.state, seat, move), seat, move, before = state)

    override fun clocked(state: Step<S>, seat: Seat, took: Duration) =
        Step(state.deal, state.version, game.clocked(state.state, seat, took), state.seat, state.move, state.before)

    override fun onward(state: Step<S>) =
        game.onward(state.state)?.let { Step(state.deal, state.version + 1, it, seat = null, move = null, before = state) }

    override fun view(state: Step<S>, seat: Seat): TableView {
        state.deal.reached(state)

        return game.view(state.state, seat)
    }

    override fun outcome(state: Step<S>) = game.outcome(state.state)
}
