package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** Catan and each of its expansions: settle new land with roads, settlements and cities built of what it yields, and trade for what yours doesn't. */
abstract class Settling : Game<CatanState> {
    open val friendly = RuleOption.Switch("catan.friendly", "Friendly robber", default = false)

    /** With 5 or 6 players, as the extension had it before it paired players. */
    val allBuild = RuleOption.Switch("catan.allBuild", "Special building phase", default = false)

    /** What roads and the like in a row are called. */
    protected open val route = "road"

    override val players = 3..6
    override val category = GameCategory.BOARD
    override val hasHands = true

    /** What is played by these [rules]. */
    abstract fun scenario(rules: Rules): Scenario

    protected abstract fun island(players: Int, rules: Rules, random: Random): Island

    /** The color of each seat. */
    protected open fun colors(players: Int, rules: Rules, random: Random): List<Color> = COLORS.takeLast(players)

    override fun worths(rules: Rules) = scenario(rules).run { Build.entries.filter { it in builds || it == Build.DEVELOPMENT && hasDevelopments } }.map { build -> Worth(build.title, build.points, PieceKind.CARD, build.cost.map { it.card }) }

    override fun start(players: Int, rules: Rules, seed: Long): CatanState {
        val random = Random(seed)
        val box = Box.of(players)
        val scenario = scenario(rules)
        val everyone = seats(players).toSet()
        val island = island(players, rules, random)

        return CatanState(
            scenario,
            island,
            colors = colors(players, rules, random),
            isFriendly = rules[friendly],
            allBuild = rules[allBuild] && box == Box.EXTENDED,
            seed = random.nextLong(),
            turn = Seat(0),
            phase = Phase.Opening(everyone, everyone, List(players) { emptyList() }, List(players) { 0 }),
            robber = island.robber,
            pirate = island.pirate,
            hands = List(players) { emptyList() },
            deck = if (scenario.hasDevelopments) box.developments.shuffled(random) else emptyList(),
        )
    }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = state.choices(seat)

    /** All but the first tap on a corner or a coast in setup, which only aims there. */
    override fun showsAtOnce(move: Move, view: TableView) =
        !(move is Move.Play && move.from.seat?.let(Piles::placing) == move.from && Piles.isAimedAt(move.to) && view.pile(move.to)?.pieces.isNullOrEmpty())

    /** The roll that starts its next turn, for a seat that owes nothing now, not even an answer, and has no part in another's before that. */
    override fun premoves(state: CatanState, seat: Seat): List<Premove> = with(state) {
        val waits = !isOver && seat != turn && rollsNext(seat) && seat != trade.putTo && isSetUp && seat !in phase.due

        if (waits) listOf(Premove(Move.Roll(Piles.dice))) else emptyList()
    }

    /** Whoever an offer was put to is to answer it, for a phone passed around to be turned to them, though its mover may still think better of it. */
    override fun waitingOn(state: CatanState, able: Set<Seat>) = if (state.phase is Phase.Opening || state.phase.due.isNotEmpty()) able else able intersect setOf(state.trade.putTo ?: state.turn)

    /** The dice once they lie still, who starts, and the discards once all are given back. */
    override fun onward(state: CatanState): CatanState? = with(state) {
        when {
            isOver -> null
            phase is Phase.Opening && phase.rolling.isEmpty() -> openingDecided(phase)
            phase is Phase.Unfolding -> own.unfolded(this)
            phase is Phase.Discarding && phase.owed.isEmpty() -> copy(setOut = setOut.map { emptyList() }, phase = Phase.Playing).let { if (phase.toRob) own.robbing(it) else it }
            else -> null
        }
    }

    override fun pause(state: CatanState) = if (state.phase is Phase.Discarding) 1.seconds else state.own.pause(state)

    override fun view(state: CatanState, seat: Seat): TableView = state.seenBy(seat)

    override fun outcome(state: CatanState): Outcome? = state.ending?.outcome

    /** What there is to say of the cards a seat has played. */
    protected open val tallies: Array<Stat<CatanState>> get() = arrayOf(count("Knights played") { seat -> after.knights[seat.index] > before.knights[seat.index] })

    override val stats: Stats<CatanState> get() = Stats(
        sum("Resources produced") { seat -> if (before.isYielding(after)) added { it.hand(seat).size } else 0 },
        sum("Cards stolen") { seat ->
            if (after.turn == seat && after.notice != before.notice && after.notice?.text.orEmpty().contains(STOLE)) before.others.sumOf { before.hand(it).size - after.hand(it).size } else 0
        },
        count("Trades made") { seat -> seat in before.traders(this.seat, move) },
        *tallies,
        atTheEnd("Longest $route") { seat -> longestRoad(seat) },
        rounds = Rounds("turn", label = "Points after each turn", points = { state -> state.seats.associate { setOf(it) to state.points(it) } }) {
            before.isSetUp && after.roller != before.roller || starts { it.isOver }
        },
    )
}

/** Whether the lands have paid for a roll by [after], as they do once nothing else comes of it, or gold of theirs has, but not gold from the fog. */
internal fun CatanState.isYielding(after: CatanState) = phase is Phase.Unfolding && after.underWay !is Phase.Unfolding && roll != 7 || phase is Phase.Mining && phase.then == null
