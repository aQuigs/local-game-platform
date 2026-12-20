package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.table.Arrow
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.glide
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class ChutesAndLaddersState(
    /** Feeds the next spin, and moves on with it. */
    val seed: Long,
    val rules: Rules,
    val turn: Seat,
    /** The square each player is on: 0 beside the board. */
    val squares: List<Int>,
    /** Where the arrow points, and how often it has been spun. */
    val degrees: Int = 0,
    val spins: Int = 0,
    /** Whether it has yet to come to rest. */
    val isSpinning: Boolean = false,
    /** How many squares the pawn whose turn it is has still to go. */
    val left: Int = 0,
    /** Whether it is on its way up a ladder or down a chute, from the square it is still on. */
    val isRiding: Boolean = false,
    val said: Notice,
) {
    val seats get() = seats(squares.size)

    internal val square get() = squares[turn.index]
    internal val ride get() = checkNotNull(RIDES[square])
}

/** Chutes and Ladders: pawns race up the board by what a spinner says, up its ladders and down its chutes. */
object ChutesAndLadders : Game<ChutesAndLaddersState> {
    val exact = RuleOption.Switch("chutes.exact", "Land on 100 exactly", default = true)

    /** What the arrow stops on, in degrees clockwise from straight up. It never stops on a line. */
    internal val SPINS = listOf(2, 5, 4, 6, 1, 3).flatMapIndexed { part, number -> (-26..26).map { (part * 60 + it).mod(360) to number } }.toMap()

    override val name = "Chutes and Ladders"
    override val players = 2..4
    override val options = listOf(exact)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50, deal = 1)
    override val hasHands = false
    override val hasChoices = false

    // Its pawns glide along ladders and chutes
    override val wire = 130

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to reach square 100, at the top left.",
        "Spin on your turn, and your pawn goes that many squares. It starts beside square 1 and follows the numbers, right along one row and left along the next.",
        "Stop at the bottom of a ladder, and you climb to its top. Stop at the top of a chute, and you slide all the way down. If you only pass one, or stop at its other end, nothing happens.",
        "Any number of pawns can share a square.",
        if (rules[exact]) "You need the exact number to land on 100. If you spin more than that, you stay where you are." else "You don't need the exact number to land on 100. Any spin that takes you that far wins.",
    )

    internal val spinner = PileId("spinner")
    internal val spin = Move.Say("Spin", at = listOf(spinner))

    override fun start(players: Int, rules: Rules, seed: Long): ChutesAndLaddersState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return ChutesAndLaddersState(random.nextLong(), rules, first, List(players) { 0 }, said = Notice("goes first", first))
    }

    override fun choices(state: ChutesAndLaddersState, seat: Seat): List<Choice<ChutesAndLaddersState>> = if (seat == state.turn) listOf(spin.then { state.spun() }) else emptyList()

    override fun premoves(state: ChutesAndLaddersState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(spin))

    override fun waitingOn(state: ChutesAndLaddersState, able: Set<Seat>) = if (onward(state) == null) able else setOf(state.turn)

    override fun onward(state: ChutesAndLaddersState) = when {
        state.isSpinning -> state.stopped()
        state.left > 0 -> state.stepped()
        state.isRiding -> state.copy(squares = state.squares.with(state.turn, state.ride.to)).next(state.said)
        state.square in RIDES -> state.copy(isRiding = true)
        else -> null
    }

    /** The arrow has to come to rest. A pawn goes quickly, but is seen to stop before it climbs or slides, and to get to the other end. */
    override fun pause(state: ChutesAndLaddersState) = when {
        state.isSpinning -> 1600.milliseconds
        state.isRiding -> with(state) { glide(copy(isRiding = false).places()[turn.index], via(turn), places()[turn.index]) } + 300.milliseconds
        state.left == 0 -> 900.milliseconds
        else -> 260.milliseconds
    }

    override fun outcome(state: ChutesAndLaddersState) = if (GOAL in state.squares) placedByHighest(state.squares.size) { state.squares[it.index] } else null

    override val stats: Stats<ChutesAndLaddersState> = Stats(
        count("Ladders climbed") { seat -> rode(seat) > 0 },
        count("Chutes slid down") { seat -> rode(seat) < 0 },
        most("Biggest climb") { seat -> rode(seat).takeIf { it > 0 } },
        most("Longest slide") { seat -> (-rode(seat)).takeIf { it > 0 } },
    )

    /** How many squares a ladder took [seat] ahead by this, or a chute back. */
    private fun Change<ChutesAndLaddersState>.rode(seat: Seat) = if (before.square in RIDES && before.left == 0) added { it.squares[seat.index] } else 0

    internal val ChutesAndLaddersState.number get() = SPINS.getValue(degrees)

    private fun ChutesAndLaddersState.spun() = Random(seed).let { copy(seed = it.nextLong(), degrees = SPINS.keys.random(it), spins = spins + 1, isSpinning = true, said = Notice("spins", turn, isPassing = true)) }

    private fun ChutesAndLaddersState.stopped(): ChutesAndLaddersState {
        val rest = GOAL - square

        return if (number > rest && rules[exact]) {
            next(Notice("spins $number, too many to land on $GOAL", turn))
        } else {
            copy(isSpinning = false, left = minOf(number, rest), said = Notice("spins $number", turn))
        }
    }

    private fun ChutesAndLaddersState.stepped(): ChutesAndLaddersState {
        val there = copy(squares = squares.with(turn, square + 1), left = left - 1)

        return when {
            there.left > 0 -> there
            there.square in RIDES -> there.copy(said = Notice(there.ride.told, turn))
            there.square == GOAL -> there.next(Notice("makes it to $GOAL!", turn))
            else -> there.next(said)
        }
    }

    private fun ChutesAndLaddersState.next(said: Notice) = copy(turn = seats.inTurnAfter(turn).first(), isSpinning = false, isRiding = false, said = said)

    override fun view(state: ChutesAndLaddersState, seat: Seat) = TableView(
        PAWNS.piles(state.feet(), { state.via(it) }) { state.label(it) } +
            PileView(spinner, "Spinner", PileLayout.STACK, listOf(Arrow(state.degrees, "${state.number}")), bare(93, 128, 23, 23), kind = PieceKind.SPINNER, rolls = listOf(state.spins)),
        state.said,
        PAWNS.facts(state.seats),
        holdsTaps = false,
        board = PrintedBoard.CHUTES,
    )

    /** The square that the pawn of [seat] is seen on, which is the other end of a ladder or a chute as soon as it sets off. */
    private fun ChutesAndLaddersState.shown(seat: Seat) = if (seat == turn && isRiding) ride.to else squares[seat.index]

    private fun ChutesAndLaddersState.label(seat: Seat) = if (shown(seat) == 0) "beside square 1" else "square ${shown(seat)}"

    /** Where the foot of each pawn is: beside the board until it starts, and else in its square. */
    private fun ChutesAndLaddersState.feet() = seats.map { if (shown(it) == 0) 12.0 + it.index * 16 to 147.0 else middle(shown(it)).foot }

    private fun ChutesAndLaddersState.places() = PAWNS.places(feet())

    /** The places that the pawn of [seat] is seen to glide by on its way up a ladder or down a chute. */
    private fun ChutesAndLaddersState.via(seat: Seat) = if (seat == turn && isRiding) ride.between.map { it.place } else emptyList()
}
