package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Catan, 5th edition: settle an island with roads, settlements and cities built of what its lands yield, and trade for what yours don't. The first to 10 points wins. */
object Catan : Game<CatanState> {
    const val RANDOM = 0
    const val BEGINNER = 1
    const val RANDOM_NUMBERS = 2

    val board = RuleOption.Pick("catan.board", "Board", listOf(RANDOM, BEGINNER, RANDOM_NUMBERS), RANDOM, words = mapOf(RANDOM to "Random", BEGINNER to "Beginner", RANDOM_NUMBERS to "Random numbers"))
    val friendly = RuleOption.Switch("catan.friendly", "Friendly robber", default = false)

    override val name = "Catan"
    override val players = 3..4
    override val options = listOf(board, friendly)
    override val category = GameCategory.BOARD
    override val hasHands = true
    override val wire = 140

    override fun howToPlay(rules: Rules) = listOf(
        "Settle the island of Catan. Settlements are worth 1 point and cities 2, and the first to 10 points on their own turn wins.",
        when (rules[board]) {
            BEGINNER -> "The island is laid out as for a first game, with everyone's first two settlements and roads on it and their starting cards dealt."
            RANDOM_NUMBERS -> "The island is laid out at random, and so are its numbers, but never a 6 or an 8 beside another. Everyone then places a settlement and a road beside it, in turn and then back the other way. The second settlement earns a card of each land around it."
            else -> "The island is laid out at random, with its numbers in a spiral from a corner. Everyone then places a settlement and a road beside it, in turn and then back the other way. The second settlement earns a card of each land around it."
        },
        "Roll the dice at the start of your turn: every land with that number gives a card of what it yields to each settlement around it, and two to each city. Forests give lumber, pastures wool, fields grain, hills brick and mountains ore.",
        "Then trade and build as you like. Set out cards and tap the bank's stacks to ask for what you want. Tap a player to offer it to them, or wait for someone to accept and tap them. Or trade with the bank: 4 of a kind for 1, 3 for 1 with a settlement on a 3:1 harbor, and 2 for 1 on a harbor of that resource.",
        "Build a road beside your own road or building, and a settlement where a road of yours reaches, but never right beside another settlement. A city replaces one of your settlements. The building costs show what each takes.",
        "On a 7, anyone with more than 7 cards gives back half. Then the roller moves the robber to another land, which yields nothing while it is there, and takes a card at random from someone with a building beside it.${if (rules[friendly]) " The robber never goes beside anyone with only 2 points that everyone can see." else ""}",
        "A development card can be played on your turn, one a turn and never the turn you bought it. A knight moves the robber. Victory point cards stay hidden and count at once.",
        "The first with a road of 5 or more in a row gets the Longest Road, and the first to play 3 knights the Largest Army, each worth 2 points until someone else has more.",
    )

    override fun worths(rules: Rules) = Build.entries.map { build -> Worth(build.title, build.points, PieceKind.CARD, build.cost.map { PrintedCard(it.print) }) }

    override fun start(players: Int, rules: Rules, seed: Long): CatanState {
        val random = Random(seed)
        val island = if (rules[board] == BEGINNER) Island.beginner else Island.dealt(random, shuffled = rules[board] == RANDOM_NUMBERS)
        val everyone = seats(players).toSet()
        val state = CatanState(
            island,
            isFriendly = rules[friendly],
            seed = random.nextLong(),
            turn = Seat(0),
            phase = Phase.Opening(everyone, everyone, List(players) { emptyList() }, List(players) { 0 }),
            robber = island.desert,
            hands = List(players) { emptyList() },
            deck = DEVELOPMENT_CARDS.shuffled(random),
        )

        return if (rules[board] == BEGINNER) state.withStarts() else state
    }

    /** With the rulebook's settlements and roads of each color, and the starting cards of the second settlement. */
    private fun CatanState.withStarts() = seats.fold(this) { state, seat ->
        val starts = Island.starts.getValue(color(seat))
        val paid = starts.last().first.hexes.mapNotNull { island.terrain.getValue(it).resource }

        state.copy(buildings = state.buildings + starts.associate { it.first to Building(seat) }, roads = state.roads + starts.associate { it.second to seat }).holding(seat, paid)
    }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = state.choices(seat)

    /** All but the first tap on a corner in setup, which only aims there. */
    override fun showsAtOnce(move: Move, view: TableView) =
        !(move is Move.Play && move.from.seat?.let(Piles::placing) == move.from && move.to in Piles.corners && view.pile(move.to)?.pieces.isNullOrEmpty())

    /** The roll that starts its next turn, for a seat that owes nothing now, not even an answer. */
    override fun premoves(state: CatanState, seat: Seat): List<Premove> = with(state) {
        val waits = winner == null && seat != turn && seat != trade.putTo && phase !is Phase.Opening && phase !is Phase.Placing && (phase as? Phase.Discarding)?.owed?.contains(seat) != true

        if (waits) listOf(Premove(Move.Roll(Piles.dice))) else emptyList()
    }

    /** Whoever an offer was put to is to answer it, for a phone passed around to be turned to them, though its mover may still think better of it. */
    override fun waitingOn(state: CatanState, able: Set<Seat>) = if (state.phase is Phase.Opening || state.phase is Phase.Discarding) able else able intersect setOf(state.trade.putTo ?: state.turn)

    /** The dice once they lie still, who starts, and the discards once all are given back. */
    override fun onward(state: CatanState): CatanState? = with(state) {
        when {
            winner != null -> null
            phase is Phase.Opening && phase.rolling.isEmpty() -> openingDecided(phase)
            phase == Phase.Rolled -> produced()
            phase is Phase.Discarding && phase.owed.isEmpty() -> copy(setOut = setOut.map { emptyList() }).robbing()
            else -> null
        }
    }

    override fun pause(state: CatanState) = if (state.phase is Phase.Discarding) 1.seconds else 1500.milliseconds

    override fun view(state: CatanState, seat: Seat): TableView = state.seenBy(seat)

    override fun outcome(state: CatanState): Outcome? = state.winner?.let { wonBy(setOf(it), state.seats.size) }

    override val stats: Stats<CatanState> = Stats(
        sum("Resources produced") { seat -> if (before.phase == Phase.Rolled && before.dice.sum() != 7) added { it.hand(seat).size } else 0 },
        count("Cards stolen") { seat -> after.turn == seat && after.notice != before.notice && after.notice?.text?.startsWith(STOLE) == true },
        count("Trades made") { seat -> seat in before.traders(this.seat, move) },
        count("Knights played") { seat -> after.knights[seat.index] > before.knights[seat.index] },
        atTheEnd("Longest road") { seat -> longestRoad(seat) },
        rounds = Rounds("turn", label = "Points after each turn", points = { state -> state.seats.associate { setOf(it) to state.points(it) } }) {
            before.phase !is Phase.Opening && before.phase !is Phase.Placing && after.turn != before.turn || starts { it.winner != null }
        },
    )
}
