package com.sqftware.gamenight.games.mancala

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.table.wonByCount
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val PITS = 6

/** The first seat's pits and then its store, then the other's, in the order that stones are sown. */
private const val HOLES = (PITS + 1) * 2

private fun ownerOf(hole: Int) = Seat(hole / (PITS + 1))

internal fun store(seat: Seat) = seat.index * (PITS + 1) + PITS

internal fun pits(seat: Seat) = store(seat) - PITS until store(seat)

private fun opposite(pit: Int) = HOLES - 2 - pit

internal fun pile(hole: Int) = ownerOf(hole).let { PileId(if (hole == store(it)) "Store" else "Pit ${hole % (PITS + 1) + 1}", it) }

internal fun hand(seat: Seat) = PileId("hand", seat)

private fun <T> List<T>.with(index: Int, value: T) = mapIndexed { at, was -> if (at == index) value else was }

data class MancalaState(
    /** The stones in each hole. */
    val holes: List<List<Orb>>,
    val turn: Seat,
    /** Where the last stone went. */
    val last: Int? = null,
    /** Those scooped up and still to be sown. */
    val hand: List<Orb> = emptyList(),
    /** The pits whose stones the seat whose turn it is has won, and is to put in its store. */
    val won: Set<Int> = emptySet(),
    /** Both seats, if it is a tie. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", turn),
    val avalanche: Boolean = false,
) {
    /** Whether the last stone has landed among others, which are to be scooped up with it. */
    val keepsGoing: Boolean get() = avalanche && hand.isEmpty() && last != null && last != store(ownerOf(last)) && holes[last].size > 1

    val isSowing: Boolean get() = hand.isNotEmpty() || keepsGoing
}

/** Mancala, as it is played in America: a seat sows the stones of one of its pits around the board, to end with the most in its store. */
object Mancala : Game<MancalaState> {
    val stonesOption = RuleOption.Pick("mancala.stones", "Stones in each pit", choices = listOf(3, 4, 5, 6), default = 4)
    val avalancheOption = RuleOption.Switch("mancala.avalanche", "Avalanche", default = false)

    override val name = "Mancala"
    override val players = 2..2
    override val options = listOf(stonesOption, avalancheOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25, deal = 3)
    override val hasHands = false

    private val colors = listOf(Dye.BLUE, Dye.GREEN, Dye.YELLOW, Dye.RED, Dye.WHITE, Dye.BLACK)

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Get the most stones into your store. The six pits down the left are yours, or along the bottom of a wide screen, and your store is at the end of them. Every pit starts with ${rules[stonesOption]} stones.",
        "On your turn, tap one of your pits to scoop up its stones. They drop one at a time down your side, into your store and up the other side, but never into the other player's store.",
        "If the last one lands in your store, go again.",
        if (rules[avalancheOption]) {
            "If it lands in a pit with stones in it, on either side, you scoop them all up and keep going from there. Your turn ends when it lands in an empty pit. Nothing is captured."
        } else {
            "If it lands in an empty pit of yours, and there are stones across from it, you capture those and your own. Tap them to put them in your store."
        },
        "The game ends when either player's pits are all empty. The other player puts what is left in their own store.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): MancalaState {
        val random = Random(seed)
        val each = rules[stonesOption]
        val stones = List(each * PITS * players) { Orb(colors[it % colors.size]) }.shuffled(random).chunked(each).iterator()

        return MancalaState(List(HOLES) { if (it == store(ownerOf(it))) emptyList() else stones.next() }, seats(players).random(random), avalanche = rules[avalancheOption])
    }

    override fun choices(state: MancalaState, seat: Seat): List<Choice<MancalaState>> = when {
        seat != state.turn -> emptyList()
        state.won.isNotEmpty() -> state.won.map { pit -> Move.Take(pile(pit), pile(store(seat))).then { state.stored() } }
        else -> pits(seat).filter { state.holes[it].isNotEmpty() }.map { pit -> Move.Take(pile(pit), hand(seat)).then { state.scooped(pit) } }
    }

    override fun waitingOn(state: MancalaState, able: Set<Seat>): Set<Seat> = if (state.isSowing) setOf(state.turn) else able

    override fun onward(state: MancalaState): MancalaState? = when {
        state.keepsGoing -> state.scooped(checkNotNull(state.last))
        state.isSowing -> state.sown()
        else -> null
    }

    override fun pause(state: MancalaState): Duration = 350.milliseconds

    override fun outcome(state: MancalaState): Outcome? = wonBy(state.winners)

    override val stats: Stats<MancalaState> = Stats(
        count("Extra turns") { seat -> sows(seat) && after.hand.isEmpty() && after.last == store(seat) && after.turn == seat && after.won.isEmpty() && after.winners.isEmpty() },
        sum("Stones captured") { seat -> captured(seat) },
        most("Biggest capture") { seat -> captured(seat) },
        most("Biggest scoop") { seat -> after.hand.size.takeIf { before.turn == seat && it > before.hand.size } },
        count("Stones given away") { seat -> sows(seat) && after.last in pits(seat.other) },
    )

    /** Whether [seat] has just dropped a stone. */
    private fun Change<MancalaState>.sows(seat: Seat) = before.turn == seat && after.hand.size < before.hand.size

    /** The stones that [seat] has just put in its store, unless they were left in its own pits at the end. */
    private fun Change<MancalaState>.captured(seat: Seat): Int? =
        if (this.seat == seat && before.won.any { ownerOf(it) != seat }) before.won.sumOf { before.holes[it].size } else null

    override fun view(state: MancalaState, seat: Seat): TableView = TableView(
        List(HOLES) { state.seen(it, seat) } + seats(2).map { PileView(hand(it), "", PileLayout.ROW, if (it == state.turn) state.hand else emptyList(), kind = PieceKind.GEM) },
        state.said,
        ask = if (state.isSowing) "" else if (state.won.isEmpty()) "Scoop up one of your pits" else "Tap those stones to put them in your store",
    )

    /** As it lies in front of [seat], whose own pits go down the left side to its store. */
    private fun MancalaState.seen(hole: Int, seat: Seat): PileView {
        val from = (hole - pits(seat).first).mod(HOLES)
        val place = when {
            from < PITS -> PilePlace.Cell(0, from + 1, Shade.PIT)
            from == PITS -> PilePlace.Cell(0, PITS + 1, Shade.PIT, columns = 2)
            from < HOLES - 1 -> PilePlace.Cell(1, HOLES - 1 - from, Shade.PIT)
            else -> PilePlace.Cell(0, 0, Shade.PIT, columns = 2)
        }
        val glow = if (hole in won) Glow.WON else Glow.MOVED.takeIf { hole == last }
        val id = pile(hole)

        return PileView(id, id.name, PileLayout.HEAP, holes[hole], place, kind = PieceKind.GEM, glow = listOfNotNull(glow).associateBy { 0 })
    }

    private fun MancalaState.scooped(pit: Int) = copy(holes = holes.with(pit, emptyList()), last = pit, hand = holes[pit], said = null)

    private fun MancalaState.sown(): MancalaState {
        val next = generateSequence(checkNotNull(last)) { (it + 1) % HOLES }.drop(1).first { it != store(turn.other) }
        val after = copy(holes = holes.with(next, holes[next] + hand.first()), last = next, hand = hand.drop(1))

        return if (after.hand.isEmpty()) after.landed(next) else after
    }

    /** Once the last stone is in [hole]. */
    private fun MancalaState.landed(hole: Int): MancalaState = when {
        hole == store(turn) -> passed(turn, Notice("goes again", turn))
        keepsGoing -> this
        !avalanche && hole in pits(turn) && holes[hole].size == 1 && holes[opposite(hole)].isNotEmpty() -> winning(setOf(hole, opposite(hole)), "captures")
        else -> passed(turn.other)
    }

    private fun MancalaState.winning(pits: Set<Int>, how: String): MancalaState {
        val count = pits.sumOf { holes[it].size }

        return copy(won = pits, said = Notice(if (count == 1) "$how 1 stone" else "$how $count stones", turn))
    }

    private fun MancalaState.stored(): MancalaState {
        val rest = won.fold(holes) { left, pit -> left.with(pit, emptyList()) }
        val store = store(turn)

        return copy(holes = rest.with(store, holes[store] + won.flatMap { holes[it] }), last = store, won = emptySet()).passed(turn.other)
    }

    private fun MancalaState.passed(next: Seat, said: Notice? = null): MancalaState {
        val filled = seats(2).flatMap(::pits).filter { holes[it].isNotEmpty() }.groupBy(::ownerOf)

        return when (filled.size) {
            0 -> ended()
            1 -> filled.entries.single().let { (keeper, left) -> copy(turn = keeper).winning(left.toSet(), "keeps the last") }
            else -> copy(turn = next, said = said)
        }
    }

    private fun MancalaState.ended(): MancalaState {
        val (winners, said) = wonByCount { holes[store(it)].size }

        return copy(winners = winners, said = said)
    }
}
