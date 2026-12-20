package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Premove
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

    /** With 5 or 6 players, as the extension had it before it paired players. */
    val allBuild = RuleOption.Switch("catan.allBuild", "Special building phase", default = false)

    override val name = "Catan"
    override val players = 3..6
    override val options = listOf(board, friendly, allBuild)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(600, deal = 3)
    override val hasHands = true
    override val wire = 154

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun worths(rules: Rules) = Build.entries.map { build -> Worth(build.title, build.points, PieceKind.CARD, build.cost.map { it.card }) }

    override fun start(players: Int, rules: Rules, seed: Long): CatanState {
        val random = Random(seed)
        val box = Box.of(players)
        val isFirst = rules[board] == BEGINNER
        val island = if (isFirst) box.layout.first else box.layout.dealt(random, shuffled = rules[board] == RANDOM_NUMBERS)
        val everyone = seats(players).toSet()
        val state = CatanState(
            island,
            colors = if (isFirst && players == 5) COLORS - COLORS.random(random) else COLORS.takeLast(players),
            isFriendly = rules[friendly],
            allBuild = rules[allBuild],
            seed = random.nextLong(),
            turn = Seat(0),
            phase = Phase.Opening(everyone, everyone, List(players) { emptyList() }, List(players) { 0 }),
            robber = island.deserts.first(),
            hands = List(players) { emptyList() },
            deck = box.developments.shuffled(random),
        )

        return if (isFirst) state.withStarts() else state
    }

    /** With the rulebook's settlements and roads of each color, and the starting cards of the second settlement. Of 6 colors, one left out keeps its settlements there. */
    private fun CatanState.withStarts(): CatanState {
        val starts = box.layout.starts
        val idle = if (box == Box.EXTENDED) (starts - colors.toSet()).values.flatten() else emptyList()

        return seats.fold(copy(buildings = idle.associate { it.first to Building(null) })) { state, seat ->
            val its = starts.getValue(color(seat))

            state.copy(buildings = state.buildings + its.associate { it.first to Building(seat) }, roads = state.roads + its.associate { it.second to seat }).holding(seat, island.yields(its.last().first))
        }
    }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = state.choices(seat)

    /** All but the first tap on a corner in setup, which only aims there. */
    override fun showsAtOnce(move: Move, view: TableView) =
        !(move is Move.Play && move.from.seat?.let(Piles::placing) == move.from && Piles.isCorner(move.to) && view.pile(move.to)?.pieces.isNullOrEmpty())

    /** The roll that starts its next turn, for a seat that owes nothing now, not even an answer, and has no part in another's before that. */
    override fun premoves(state: CatanState, seat: Seat): List<Premove> = with(state) {
        val waits = winner == null && seat != turn && rollsNext(seat) && seat != trade.putTo && phase !is Phase.Opening && phase !is Phase.Placing && (phase as? Phase.Discarding)?.owed?.contains(seat) != true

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
            before.phase !is Phase.Opening && before.phase !is Phase.Placing && after.roller != before.roller || starts { it.winner != null }
        },
    )
}
