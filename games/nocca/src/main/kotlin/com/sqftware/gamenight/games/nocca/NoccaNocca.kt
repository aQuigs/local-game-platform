package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Repeats
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.math.abs
import kotlin.random.Random

data class NoccaState(
    /** The seat that goes first. */
    val white: Seat,
    val position: Position = Position.start(white),
    /** Where the last move went from and to. */
    val path: List<Square> = emptyList(),
    /** How often each position has come up. */
    val seen: Repeats<Position> = Repeats<Position>().and(position),
    val talk: Talk = Talk(),
    /** Both seats, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", white),
) {
    val turn: Seat get() = position.turn
}

/** Nocca Nocca: two seats race to get a block past the other's side of the board, and hold each other's down by climbing onto them. */
object NoccaNocca : Game<NoccaState> {
    override val name = "Nocca Nocca"
    override val players = 2..2
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val hasHands = false

    override fun howToPlay(rules: Rules): List<String> = listOf(
        "Get one of your blocks into the goal past the far side of the board.",
        "Move one block a turn, to any square next to it, even backward or diagonally. Tap it and then where it goes, or drag it there.",
        "You can climb onto any block, yours or theirs, up to three high. A block with another on top of it can't move.",
        "You also win if the other player can't move.",
        "It's a draw if the same position comes up three times.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = NoccaState(seats(players).random(Random(seed)))

    override fun choices(state: NoccaState, seat: Seat): List<Choice<NoccaState>> {
        val talk = state.talk.choices(seat, state.turn, said = { state.saying(it) }, ended = { winners, how -> state.copy(talk = Talk(), winners = winners, said = how) })
        if (seat != state.turn || state.talk.asked != null) return talk

        val steps = state.position.steps.map { step ->
            val top = state.position.towers.getValue(step.from).lastIndex

            Move.Play(step.from.pile, listOf(top), step.to.pile).then { state.stepped(step) }
        }

        return steps + talk
    }

    override fun outcome(state: NoccaState): Outcome? = wonBy(state.winners)

    override val stats: Stats<NoccaState> = Stats(
        count("Climbs onto theirs") { seat -> moved(seat)?.let { before.position.towers[it.to]?.last() } == seat.other },
        most("Most held down") { seat -> after.position.towers.values.filter { it.last() == seat }.sumOf { tower -> tower.count { it == seat.other } } },
        count("Steps back") { seat -> moved(seat)?.let { abs(goal(seat).row - it.to.row) > abs(goal(seat).row - it.from.row) } },
    )

    private fun Change<NoccaState>.moved(seat: Seat): Step? = if (moveOf(seat) is Move.Play) after.path.let { (from, to) -> Step(from, to) } else null

    override fun view(state: NoccaState, seat: Seat): TableView {
        val isTurned = seat.index == 1
        fun shade(owner: Seat) = if (owner == state.white) Shade.LIGHT else Shade.DARK

        val squares = field.map { state.shown(it, board.cell(it, isTurned, starting(it)?.let(::shade) ?: Shade.SHEET)) }
        val goals = seats(2).map { state.shown(goal(it), board.cell(goal(it), isTurned, shade(it)).copy(column = 0, columns = COLUMNS)).copy(label = "Goal") }
        // Which are whose is not for words to say, since what color they are is up to the look of the table
        val colors = seats(2).map { PileView(PileId("color", it), "", PileLayout.ROW, listOf(state.block(it)), kind = PieceKind.BLOCK) }

        return TableView(squares + goals + colors, state.talk.question(seat, state.turn) ?: state.said)
    }

    private fun NoccaState.shown(square: Square, place: PilePlace.Cell): PileView {
        val tower = position.towers[square].orEmpty()
        val glow = when {
            winners.isEmpty() -> Glow.MOVED.takeIf { square in path }
            else -> Glow.WON.takeIf { tower.isNotEmpty() && square == goal(tower.last()) }
        }

        return square.holding(tower.map { block(it) }, PieceKind.BLOCK, place, glow)
    }

    private fun NoccaState.block(seat: Seat) = Block(if (seat == white) PieceColor.WHITE else PieceColor.BLACK)

    private fun NoccaState.stepped(step: Step): NoccaState {
        val next = position.after(step)
        val after = copy(position = next, path = listOf(step.from, step.to), seen = seen.and(next), talk = Talk(), said = null)

        return when {
            step.to == goal(turn) -> after.copy(winners = setOf(turn), said = Notice("gets through and wins", turn))
            next.steps.isEmpty() -> after.copy(winners = setOf(turn), said = Notice("traps every block and wins", turn))
            after.seen.isDraw -> after.copy(winners = seats(2).toSet(), said = Notice(Repeats.DRAW))
            else -> after
        }
    }

    private fun NoccaState.saying(next: Talk) = copy(talk = next, said = talk.heard(next, turn) ?: said)
}
