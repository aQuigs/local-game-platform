package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** Catan, 5th edition, by itself or with one of its [EXPANSIONS]: settle new land with roads, settlements and cities built of what it yields, and trade for what yours doesn't. */
object Catan : Game<CatanState> {
    const val RANDOM = 0
    const val BEGINNER = 1
    const val RANDOM_NUMBERS = 2

    val expansion = RuleOption.Pick("catan.expansion", "Expansion", EXPANSIONS.indices.toList(), default = 0, words = EXPANSIONS.indices.associateWith { EXPANSIONS[it].title })

    val board = RuleOption.Pick(
        "catan.board", "Board", listOf(RANDOM, BEGINNER, RANDOM_NUMBERS), RANDOM, words = mapOf(RANDOM to "Random", BEGINNER to "Beginner", RANDOM_NUMBERS to "Random numbers"),
        onlyWith = { expansion(it) in setOf(Alone, CitiesKnights) },
    )

    /** But where there is no robber, or everyone starts with more than it spares. */
    val friendly = RuleOption.Switch("catan.friendly", "Friendly robber", default = false, onlyWith = { scenario(it).run { hasRobber && !startsWithCity } })

    /** With 5 or 6 players, as the extension had it before it paired players. */
    val allBuild = RuleOption.Switch("catan.allBuild", "Special building phase", default = false, onlyWith = { scenario(it).most == null })

    /** The variants of Traders & Barbarians, which go with most of the rest. */
    val harbormaster = RuleOption.Switch("catan.harbormaster", "Harbormaster", default = false, onlyWith = { expansion(it).hasVariants })
    val events = RuleOption.Switch("catan.events", "Event cards", default = false, onlyWith = { expansion(it).hasVariants })

    override val name = "Catan"
    override val overview = "Settle an island by building roads, settlements and cities. The dice decide who gets wood, brick, sheep, wheat and ore, and you trade for the rest."
    override val traits = Traits(Length.LONG, Difficulty.MODERATE)
    override val serializer = CatanState.serializer()
    override val options = listOf(expansion, board, friendly, allBuild, harbormaster, events) + EXPANSIONS.flatMap { it.options }
    override val inPlay get() = recorded
    override val wire = 227
    override val players = 2..6
    override val usualMost = 4
    override val category = GameCategory.BOARD
    override val hasHands = true

    internal fun expansion(rules: Rules): Expansion = EXPANSIONS[rules[expansion]]

    /** What is played by these [rules]. */
    internal fun scenario(rules: Rules): Scenario = expansion(rules).scenario(rules)

    override fun howToPlay(rules: Rules): List<Lesson> = expansion(rules).howToPlay(rules) + forTwo(rules) + variants(rules)

    /** With what a level of each wonder costs, where there are any. */
    override fun worths(rules: Rules): List<Worth> {
        val scenario = scenario(rules)
        val builds = Build.entries.filter { it in scenario.builds || it == Build.DEVELOPMENT && scenario.hasDevelopments }
        val wonders = if (scenario == Scenario.WONDERS) Wonder.entries else emptyList()
        fun points(build: Build) = if (build == Build.DEVELOPMENT && scenario.developments(players.first).none { it.isPoint }) "0 points" else build.points

        return builds.map { Worth(it.title, points(it), PieceKind.CARD, it.cost.map(Resource::card)) } + wonders.map { Worth(it.title, "a level", PieceKind.CARD, it.cost.map(Resource::card)) }
    }

    override fun start(players: Int, rules: Rules, seed: Long) = laidOut(players, rules.fitted(options, players), seed)

    private fun laidOut(players: Int, rules: Rules, seed: Long): CatanState {
        val random = Random(seed)
        val box = Box.of(players)
        val expansion = expansion(rules)
        val scenario = expansion.scenario(rules)
        val everyone = seats(players).toSet()
        val crowd = crowd(players)
        val island = expansion.island(crowd, rules, random)
        val state = CatanState(
            scenario,
            island,
            colors = expansion.colors(crowd, rules, random),
            awards = scenario.awards(rules),
            isFriendly = rules.has(friendly),
            allBuild = rules[allBuild] && box == Box.EXTENDED,
            seed = random.nextLong(),
            turn = Seat(0),
            phase = Phase.Opening(everyone, everyone, List(players) { emptyList() }, List(players) { 0 }),
            robber = island.robber.takeIf { scenario.hasRobber },
            pirate = island.pirate,
            hands = List(players) { emptyList() },
            deck = scenario.developments(crowd).shuffled(random),
            events = if (rules.has(events)) Events.shuffled(random) else null,
            duel = if (players == 2 && expansion.hasVariants) Duel() else null,
        )

        return expansion.begun(state, rules).run { if (duel == null) this else withNeutrals() }
    }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> =
        state.choices(seat).map { each -> each.move.then(each.prompt) { each.effect(it).withHarbormaster() } }

    /** All but the first tap on a corner or a coast in setup, which only aims there, and what only the host shows. */
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || !isAiming(move, view) && !isTold(move, view)

    private fun isAiming(move: Move.Play, view: TableView) = move.from.seat?.let(Piles::placing) == move.from && Piles.isAimedAt(move.to) && view.pile(move.to)?.pieces.isNullOrEmpty()

    /**
     * What a knight does, which is no longer active once it has, what comes to lie beside where it is put, a card that goes from hand to hand or back to its
     * stack, the old boot, which comes to lie before whoever is given it, and not in their hand, what comes to lie where something else does on a path or at a corner, which moves over for it or makes way, and what a ship takes aboard or does ashore.
     */
    private fun isTold(move: Move.Play, view: TableView) =
        Piles.isCorner(move.from) || Piles.isHand(move.from) && Piles.isHand(move.to) || Area.entries.any { move.to == Piles.deck(it) } || move.from == move.from.seat?.let(Piles::boot) ||
            Piles.isShared(move.to) && !view.pile(move.to)?.pieces.isNullOrEmpty() ||
            view.pile(move.from)?.pieces?.getOrNull(move.positions.first())?.let { liesBeside(it) || isStowed(it) || isShipTold(it, move, view) } == true

    /** Whether a ship that comes and goes does something where it is put but lie there, alone and as the view says. */
    private fun isShipTold(piece: Piece, move: Move.Play, view: TableView) = isShip(piece) && view.pile(move.to)?.run { pieces.isNotEmpty() || (turned[move.positions.first()] as? Token)?.picture != (piece as Token).picture } != false

    /** The roll that starts its next turn, for a seat that owes nothing now, not even an answer, and has no part in another's before that. */
    override fun premoves(state: CatanState, seat: Seat): List<Premove> = with(state) {
        val waits = !isOver && seat != turn && rollsNext(seat) && seat != trade.putTo && isSetUp && seat !in phase.due

        if (waits) listOf(Premove(start)) else emptyList()
    }

    /** Whoever an offer was put to is to answer it, for a phone passed around to be turned to them, though its mover may still think better of it. */
    override fun waitingOn(state: CatanState, able: Set<Seat>) = if (state.phase is Phase.Opening || state.phase.due.isNotEmpty()) able else able intersect setOf(state.trade.putTo ?: state.turn)

    /** The dice once they lie still, who starts, and the discards once all are given back. */
    override fun onward(state: CatanState): CatanState? = with(state) {
        when {
            isOver -> null
            phase is Phase.Opening && phase.rolling.isEmpty() -> openingDecided(phase)
            phase is Phase.Unfolding -> phase.next(this)
            phase is Phase.Discarding && phase.owed.isEmpty() -> copy(setOut = setOut.map { emptyList() }, phase = Phase.Playing).let { if (phase.toRob) own.robbing(it) else it }
            else -> null
        }?.withHarbormaster()
    }

    override fun pause(state: CatanState) = if (state.phase is Phase.Discarding) 1.seconds else state.own.pause(state)

    override fun view(state: CatanState, seat: Seat): TableView = state.seenBy(seat)

    override fun isStudied(state: CatanState) = false

    override fun outcome(state: CatanState): Outcome? = state.ending?.outcome

    override val resigning = Resigning<CatanState>(
        room = { it.phase == Phase.Playing && !it.hasRolled && it.partIn == null },
    ) { state, by -> state.copy(resignedTo = by) }

    /** What comes to nothing in a game is left out. */
    override val stats: Stats<CatanState> = Stats(
        sum("Resources produced") { seat -> if (before.isYielding(after)) added { it.hand(seat).cards.size } else 0 },
        sum("Cards stolen") { seat ->
            if (after.notice != before.notice && after.notice?.let { it.seat == seat && STOLE in it.text } == true) (before.seats - seat).sumOf { before.hand(it).size - after.hand(it).size } else 0
        },
        count("Trades made") { seat -> seat in before.traders(this.seat, move) },
        count("Knights played") { seat -> after.knights[seat.index] > before.knights[seat.index] },
        *EXPANSIONS.flatMap { it.tallies }.toTypedArray(),
        atTheEnd("Longest road") { seat -> longestRoad(seat) },
        rounds = Rounds("turn", label = "Points after each turn", points = { state -> state.seats.associate { setOf(it) to state.points(it) } }) {
            before.isSetUp && after.roller != before.roller || starts { it.isOver }
        },
    )
}

/** Whether the lands have paid for a roll by [after], as they do once nothing else comes of it, or gold of theirs has, but not gold from the fog. */
internal fun CatanState.isYielding(after: CatanState) = phase is Phase.Unfolding && after.underWay !is Phase.Unfolding && roll != 7 || phase is Phase.Mining && phase.then == null
