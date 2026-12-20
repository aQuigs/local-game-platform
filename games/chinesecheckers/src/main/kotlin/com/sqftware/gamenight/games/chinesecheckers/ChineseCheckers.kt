package com.sqftware.gamenight.games.chinesecheckers

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The point that each seat starts in, in turn, for so many. */
private val points = mapOf(2 to listOf(0, 3), 3 to listOf(0, 2, 4), 4 to listOf(0, 1, 3, 4), 5 to (0..4).toList(), 6 to (0..5).toList())

private val colors = listOf(Dye.RED, Dye.BLUE, Dye.YELLOW, Dye.GREEN, Dye.BLACK, Dye.WHITE)

data class ChineseCheckersState(
    val players: Int,
    val marbles: Map<Hex, Seat>,
    val turn: Seat,
    /** The way of the last marble to move, from where it was to where it is so far. */
    val way: List<Hex> = emptyList(),
    /** And the holes it has still to hop to. */
    val ahead: List<Hex> = emptyList(),
    val winner: Seat? = null,
    val said: Notice? = Notice("goes first", turn),
) {
    fun home(seat: Seat) = points.getValue(players)[seat.index]

    fun goal(seat: Seat) = point((home(seat) + POINTS / 2) % POINTS)

    /** How many of [seat]'s marbles are where they are going. */
    fun homed(seat: Seat) = goal(seat).count { marbles[it] == seat }
}

/** Chinese Checkers: marbles step and hop across a star, to the point of it across from their own. */
object ChineseCheckers : Game<ChineseCheckersState> {
    override val name = "Chinese Checkers"
    override val wire = 60
    override val players = 2..6
    override val options = listOf(showMoves)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50, deal = 3)
    override val hasHands = false

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Be the first to move all ten of your marbles to the point of the star across from yours.",
        "On your turn, move one marble to any empty hole next to it, or hop it over a marble right beside it to the empty hole just past that one. It can be anyone's, and nothing is captured.",
        "After a hop, the same marble can hop again and again, in any direction. Tap it and then the hole where it ends up, or drag it there.",
        "A marble can hop through the other points of the star, but can't stop there. Once it is in the point across from yours, it can't leave it.",
        "If someone else's marble is still in that point once all of yours have left your own, and you can't reach an empty hole there, you can move onto it to swap places. A marble of yours that's already there can do so only with one farther in. So nobody can block you by staying.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): ChineseCheckersState {
        val marbles = points.getValue(players).flatMapIndexed { seat, at -> point(at).map { it to Seat(seat) } }.toMap()

        return ChineseCheckersState(players, marbles, seats(players).random(Random(seed)))
    }

    override fun choices(state: ChineseCheckersState, seat: Seat): List<Choice<ChineseCheckersState>> =
        if (seat == state.turn) state.ways(seat).map { way -> Move.Play(way.first().pile, listOf(0), way.last().pile).then { state.moving(way) } } else emptyList()

    /** To any hole beside a marble, or that it could hop to were there others wherever it needs them. */
    override fun tries(state: ChineseCheckersState, seat: Seat): List<Try> {
        val goal = state.goal(seat)
        val open = star.filter { it !in state.marbles || it in goal && state.marbles[it] != seat }

        return state.marbles.filterValues { it == seat }.keys.flatMap { from ->
            val beside = from.beside

            open.filter { to -> to in beside || (to - from).run { right % 2 == 0 && down % 2 == 0 } }.map { to -> Try(Move.Play(from.pile, listOf(0), to.pile)) }
        }
    }

    override fun waitingOn(state: ChineseCheckersState, able: Set<Seat>): Set<Seat> = if (state.ahead.isEmpty()) able else setOf(state.turn)

    override fun onward(state: ChineseCheckersState): ChineseCheckersState? = if (state.ahead.isEmpty()) null else state.hopped()

    override fun pause(state: ChineseCheckersState): Duration = 350.milliseconds

    /** The others are placed by how far they got. */
    override fun outcome(state: ChineseCheckersState): Outcome? = state.winner?.let { winner -> placedByHighest(state.players) { if (it == winner) Int.MAX_VALUE else state.homed(it) } }

    override val stats: Stats<ChineseCheckersState> = Stats(
        sum("Hops") { seat -> hops(seat) },
        most("Most hops at once") { seat -> hops(seat).takeIf { it > 0 } },
        atTheEnd("Marbles home") { seat -> homed(seat) },
    )

    /** How often the marble that [seat] has just moved hops, on all of its way. */
    private fun Change<ChineseCheckersState>.hops(seat: Seat): Int {
        if (this.seat != seat) return 0

        val way = after.way + after.ahead

        return if (way[1] in way[0].beside) 0 else way.size - 1
    }

    // A marble hops one hop at a time, so only a step to a hole beside it shows at once
    override fun showsAtOnce(move: Move, view: TableView) = move is Move.Play && star.firstOrNull { it.pile == move.from }?.beside.orEmpty().any { it.pile == move.to }

    override fun view(state: ChineseCheckersState, seat: Seat): TableView =
        TableView(star.map { state.seen(it, seat) }, state.said, seats(state.players).map { Fact(colors[it.index].title, seats = setOf(it)) }, ask = if (state.ahead.isEmpty()) "Choose a marble, then a hole for it" else "")

    private fun ChineseCheckersState.seen(hole: Hex, seat: Seat): PileView {
        val at = hole.turned(home(seat))
        val glow = if (winner == null) Glow.MOVED.takeIf { hole in way } else Glow.WON.takeIf { marbles[hole] == winner }
        val marble = marbles[hole]?.let { Orb(colors[it.index]) }

        return PileView(hole.pile, "", PileLayout.STACK, listOfNotNull(marble), PilePlace.Cell(at.column, at.row, Shade.DIMPLE, columns = 2), kind = PieceKind.MARBLE, glow = listOfNotNull(glow).associateBy { 0 })
    }

    /** Every way there is for a marble of [seat]'s to go: the shortest to each hole. It takes another's place only where that is in its way. */
    private fun ChineseCheckersState.ways(seat: Seat): List<List<Hex>> {
        val goal = goal(seat)
        val (swaps, moves) = marbles.filterValues { it == seat }.keys.flatMap { from ->
            val steps = from.beside.filter { it in star }.map { listOf(from, it) }

            (steps + hops(from)).distinctBy { it.last() }.filter { mayEnd(seat, from, it.last()) }
        }.partition { it.last() in marbles }
        val isBlocked = point(home(seat)).none { marbles[it] == seat } && moves.none { it.first() !in goal && it.last() in goal }

        return if (isBlocked) moves + swaps else moves
    }

    private fun ChineseCheckersState.hops(from: Hex): List<List<Hex>> {
        val found = linkedMapOf(from to listOf(from))
        val next = ArrayDeque(found.values)

        while (next.isNotEmpty()) {
            val way = next.removeFirst()
            val at = way.last()

            for (over in at.beside.filter { it != from && it in marbles }) {
                val to = over + (over - at)
                if (to in star && to !in found) {
                    found[to] = way + to
                    if (to !in marbles) next += way + to
                }
            }
        }

        return found.values.drop(1)
    }

    private fun ChineseCheckersState.mayEnd(seat: Seat, from: Hex, to: Hex): Boolean {
        val goal = goal(seat)

        return when (marbles[to]) {
            null -> to in goal || from !in goal && to.point in setOf(null, home(seat))
            seat -> false
            // Whose place it takes, or that one could be in its way for good. Always farther in, for it to come out in the end
            else -> to in goal && to.turned(home(seat)).row < from.turned(home(seat)).row
        }
    }

    private fun ChineseCheckersState.moving(way: List<Hex>) = copy(way = way.take(1), ahead = way.drop(1)).hopped()

    private fun ChineseCheckersState.hopped(): ChineseCheckersState {
        val to = ahead.first()
        val other = marbles[to]
        val after = copy(
            marbles = marbles - way.last() + (to to turn) + listOfNotNull(other?.let { way.first() to it }),
            way = way + to,
            ahead = ahead.drop(1),
            said = other?.let { Notice("swaps places with a ${colors[it.index].word} marble", turn) },
        )

        return if (after.ahead.isEmpty()) after.passed() else after
    }

    private fun ChineseCheckersState.passed(): ChineseCheckersState {
        if (homed(turn) == goal(turn).size) return copy(winner = turn, said = Notice("wins", turn, Sound.CHEER))

        // One that is hemmed in sits out
        return copy(turn = seats(players).inTurnAfter(turn).first { ways(it).isNotEmpty() })
    }
}
