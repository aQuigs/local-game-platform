package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.InPlay
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Prompt
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.prompted
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.watched
import com.sqftware.gamenight.table.worded
import java.util.TreeMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlinx.serialization.KSerializer

/** One state of a game being watched, and the move that led to it from the one [before]. */
internal class Step<S>(val deal: Deal<S>, val version: Int, val state: S, val seat: Seat?, val move: Move?, val before: Step<S>?) {
    /** What happens to it by itself, worked out once for its match and for all that the phones are held against, since that may be a lot of work. */
    val onward: S? by lazy { deal.game.onward(state) }
}

/** One game dealt, and every state the table has been in since, for a test to hold what the phones are told against. */
internal class Deal<S>(val game: Game<S>, players: Int, rules: Rules) {
    private val steps = ConcurrentHashMap<Int, Step<S>>()
    private val alikeAt = Checkpointed<TableView> { version, before -> watched(seats.map { seen(version, it) }, before) }

    // Each worked out from the version before, as a match does: walking back from each version would take as long as the game so far, for a seat offered the same for long
    private val offeredAt = Checkpointed<Map<Seat, Offered>> { version, before ->
        val step = steps.getValue(version)
        // Its mover is offered its moves afresh even where they read the same, unless more of its move may be on its way
        val mover = step.seat.takeUnless { step.move?.isOngoing == true }

        seats.associateWith { seat ->
            val choices = offering(step, seat)
            val moves = choices.map { it.move }
            val was = before?.get(seat)

            val prompts = prompted(choices, was?.prompts, version)

            Offered(moves, if (was != null && seat != mover && was.moves == moves && was.prompts.worded == prompts.worded) was.since else version, prompts)
        }
    }

    /** What a seat is offered, since when, and what each move answers. */
    private class Offered(val moves: List<Move>, val since: Int, val prompts: Map<Move, Prompt?>)

    // What the latest few versions' watchers are told
    private val told = object : LinkedHashMap<Int, Any>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Any>) = size > 200
    }

    val seats = seats(players)
    val hasHands get() = game.hasHands
    val isPlayedOnTheHost = game.isPlayedOnTheHost(rules)

    /** Lets go of what can be worked out again once the next is dealt, as every deal of a night on a big board would not fit. */
    @Synchronized
    fun putAway() {
        told.clear()
        alikeAt.putAway()
        offeredAt.putAway()
    }

    @Synchronized
    fun reached(step: Step<S>) {
        var new: Step<S>? = step
        while (new != null && steps.putIfAbsent(new.version, new) == null) new = new.before
    }

    @get:Synchronized
    val latest: Int get() = steps.size - 1

    /** Who made the move to [version], and the move. */
    fun moveTo(version: Int): Pair<Seat, Move>? = steps[version]?.let { step -> step.seat?.let { it to step.move!! } }

    /** What a match would have [seat] choose from at [step]. */
    private fun offering(step: Step<S>, seat: Seat) = if (game.outcome(step.state) == null && (step.onward == null || game.canBeStopped(step.state))) game.choices(step.state, seat) else emptyList()

    fun offered(version: Int, seat: Seat): List<Move> = offering(steps.getValue(version), seat).map { it.move }

    fun snapshot(version: Int, seat: Seat): Snapshot? = steps[version]?.let { step ->
        val seen = seen(version, seat)
        val offered = offered(version, seat)
        val promptedSince = promptedSince(version, seat)
        val atOnce = if (promptedSince.isEmpty()) offered.indices.filter { game.showsAtOnce(offered[it], seen) } else emptyList()
        val toAct = toAct(version)
        val outcome = game.outcome(step.state)
        val premoves = if (outcome == null && seat !in toAct) game.premoves(step.state, seat) else emptyList()

        Snapshot(version, seen, offered, offeredAt.at(version).getValue(seat).since, toAct, outcome, promptedSince, atOnce = atOnce, premoves = premoves, isStudied = isStudied(step))
    }

    private fun seen(version: Int, seat: Seat) = steps.getValue(version).let { view(it, seat).copy(bankrolls = bankrolls(it.state)) }

    /** What the game shows [seat] at [step], but that the first two talk in private for eight versions in every sixteen, as chance hardly ever brings a game to where any do. */
    fun view(step: Step<S>, seat: Seat): TableView = game.view(step.state, seat).let { seen ->
        if (seats.size > 1 && seat.index < 2 && step.version / 8 % 2 == 1) seen.copy(confides = setOf(Seat(1 - seat.index))) else seen
    }

    private fun toAct(version: Int) = game.waitingOn(steps.getValue(version).state, able = seats.filterTo(mutableSetOf()) { offered(version, it).isNotEmpty() })

    /** What someone without a seat is shown, which holds what was shown of each version before it. */
    @Synchronized
    fun watching(version: Int): Snapshot? = steps[version]?.let { step ->
        Snapshot(version, watchedView(version), emptyList(), offeredSince = 0, toAct(version), game.outcome(step.state), isStudied = isStudied(step))
    }

    private fun isStudied(step: Step<S>) = game.outcome(step.state) == null && game.isStudied(step.state) == true

    /** What [make] makes of what those watching are shown at [version], made once for however many of them are told it. */
    @Synchronized
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> toWatchers(version: Int, make: (Snapshot) -> T): T? = told[version] as T? ?: watching(version)?.let(make)?.also { told[version] = it }

    private fun watchedView(version: Int): TableView = alikeAt.at(version).let { if (seats.size == 1) it else game.watched(steps.getValue(version).state, it) }

    private fun bankrolls(state: S) = if (game.category == GameCategory.GAMBLING) game.takings(state)!!.each else emptyList()

    private fun promptedSince(version: Int, seat: Seat): List<Int?> {
        val offered = offeredAt.at(version)
        if (offered.values.all { each -> each.prompts.values.all { it == null } }) return emptyList()

        return offered.getValue(seat).run { moves.map { prompts[it]?.since } }
    }
}

/**
 * What [next] makes of each version from what it made of the one before, of which the latest two hundred and every hundredth before
 * (once put away, only those) are kept to work any other out from, as all of a long game on a big board would not fit.
 */
private class Checkpointed<T : Any>(private val next: (version: Int, before: T?) -> T) {
    private val kept = TreeMap<Int, T>()

    @Synchronized
    fun at(version: Int): T {
        val from = kept.floorEntry(version)
        var made = from?.value
        for (each in (from?.key ?: -1) + 1..version) {
            made = next(each, made)
            kept[each] = made
            (each - 200).takeIf { !isKept(it) }?.let(kept::remove)
        }

        return made!!
    }

    @Synchronized
    fun putAway() {
        kept.keys.retainAll(::isKept)
    }

    private fun isKept(version: Int) = version % 100 == 0
}

/** A game played as it is, with every state it passes through kept. */
internal class Watched<S>(val game: Game<S>) : Game<Step<S>> {
    /** The game dealt last. */
    @Volatile
    var deal: Deal<S>? = null

    override val name: String get() = game.name
    override val overview: String get() = game.overview
    override val players: IntRange get() = game.players
    override val usualMost: Int get() = game.usualMost
    override val options: List<RuleOption<*>> get() = game.options
    override val category: GameCategory get() = game.category
    override val isNiche get() = game.isNiche
    override val formerName get() = game.formerName
    override val traits get() = game.traits
    override val serializer: KSerializer<Step<S>> get() = error("A night keeps no states")
    override val hasHands: Boolean get() = game.hasHands
    override val deals: Boolean get() = game.deals
    override val isReplayed: Boolean get() = game.isReplayed
    override val movesStandAlone: Boolean get() = game.movesStandAlone
    override val takesTurns: Boolean get() = game.takesTurns
    override val isPassedAround: Boolean get() = game.isPassedAround
    override val isPeeked: Boolean get() = game.isPeeked
    override val hasChoices: Boolean get() = game.hasChoices
    override fun isPlayedOnTheHost(rules: Rules) = game.isPlayedOnTheHost(rules)
    override val wire: Int get() = game.wire
    override val inPlay: InPlay get() = game.inPlay
    override val glimpse: InPlay get() = game.glimpse

    override fun howToPlay(rules: Rules) = game.howToPlay(rules)

    override fun notes(rules: Rules) = game.notes(rules)

    override fun start(players: Int, rules: Rules, seed: Long): Step<S> {
        deal?.putAway()
        val deal = Deal(game, players, rules).also { this.deal = it }

        return Step(deal, version = 0, game.start(players, rules, seed), seat = null, move = null, before = null)
    }

    override fun teams(players: Int, rules: Rules) = game.teams(players, rules)

    override fun teamed(state: Step<S>, teams: List<Int>) = Step(state.deal, state.version, game.teamed(state.state, teams), seat = null, move = null, before = null)

    override fun choices(state: Step<S>, seat: Seat) = game.choices(state.state, seat).map { choice ->
        choice.move.then(choice.prompt) { made -> Step(state.deal, state.version + 1, choice.effect(made), seat, made, before = state) }
    }

    override fun isContested(state: Step<S>) = game.isContested(state.state)

    override fun isStudied(state: Step<S>) = game.isStudied(state.state)

    override fun premoves(state: Step<S>, seat: Seat) = game.premoves(state.state, seat)

    override fun showsAtOnce(move: Move, view: TableView) = game.showsAtOnce(move, view)

    // Asked once of each match as it is made, so of every state the table is in and of no other: not of what a move makes before its time is
    // counted, nor of one that lost a race, while a view is not made until somebody is shown it
    override fun waitingOn(state: Step<S>, able: Set<Seat>) = game.waitingOn(state.state, able).also { state.deal.reached(state) }

    override fun standIn(state: Step<S>, seat: Seat) = game.standIn(state.state, seat)

    override fun clocked(state: Step<S>, seat: Seat, took: Duration) =
        Step(state.deal, state.version, game.clocked(state.state, seat, took), state.seat, state.move, state.before)

    override fun onward(state: Step<S>) =
        state.onward?.let { Step(state.deal, state.version + 1, it, seat = null, move = null, before = state) }

    override fun canBeStopped(state: Step<S>) = game.canBeStopped(state.state)

    // At once, where a timer is run by the night, as is a pause that can be stopped
    override fun pause(state: Step<S>) = if (canBeStopped(state)) game.pause(state.state) else Duration.ZERO

    override fun timer(state: Step<S>) = game.timer(state.state)

    override fun timerFrom(state: Step<S>) = game.timerFrom(state.state)

    override fun isDeadline(state: Step<S>) = game.isDeadline(state.state)

    override fun showsTimer(state: Step<S>) = false

    override fun timeLost(state: Step<S>, seat: Seat) = game.timeLost(state.state, seat)

    override fun resumed(state: Step<S>) =
        game.resumed(state.state).let { if (it == state.state) state else Step(state.deal, state.version + 1, it, seat = null, move = null, before = state) }

    override fun timeUp(state: Step<S>) = Step(state.deal, state.version + 1, game.timeUp(state.state), seat = null, move = null, before = state)

    override fun timeUpFor(state: Step<S>, seat: Seat) = Step(state.deal, state.version + 1, game.timeUpFor(state.state, seat), seat = null, move = null, before = state)

    override fun view(state: Step<S>, seat: Seat): TableView = state.deal.view(state, seat)

    override fun watched(state: Step<S>, alike: TableView) = game.watched(state.state, alike)

    override fun outcome(state: Step<S>) = game.outcome(state.state)
    override fun meritOf(score: String) = game.meritOf(score)

    override fun takings(state: Step<S>) = game.takings(state.state)

    // The contract plays every game for those, and resigns it
    override val stats = Stats.none<Step<S>>()
    override val resigning = null
}
