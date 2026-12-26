package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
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
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class NoccaState(
    /** The seat that goes first. */
    val white: Seat,
    val position: Position,
    /** The blocks that are yet to be placed, the next of them last. */
    val left: List<Cube> = emptyList(),
    /** Where the last move went from and to, or only where a block was placed. */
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
    private const val USUAL = 0
    const val RANDOM = 1
    const val OWN = 2

    val tallOption = RuleOption.Pick("nocca.tall", "Tall blocks each", choices = heights.indices.toList(), default = 0, words = mapOf(0 to "None"))
    val highestOption = RuleOption.Pick("nocca.highest", "Highest stack", choices = listOf(2, 3, 4), default = 3)
    val higherOption = RuleOption.Pick("nocca.higher", "Blocks each that go one higher", choices = listOf(0, 1, 2), default = 0, words = mapOf(0 to "None"))
    val lowerOption = RuleOption.Pick("nocca.lower", "Blocks each that go one lower", choices = listOf(0, 1, 2), default = 0, words = mapOf(0 to "None"))

    // Five blocks fill the row, so where each starts matters only if they are not all alike
    val setupOption = RuleOption.Pick(
        "nocca.setup",
        "Setup",
        choices = listOf(USUAL, RANDOM, OWN),
        default = USUAL,
        words = mapOf(USUAL to "Usual", RANDOM to "Random", OWN to "Your own"),
        onlyWith = { rules -> listOf(tallOption, higherOption, lowerOption).any { rules[it] > 0 } },
    )

    // Fewer than there are columns, or they could close off the board
    val wallsOption = RuleOption.Pick("nocca.walls", "Walls", choices = listOf(0, 2, 4), default = 0, words = mapOf(0 to "None"))

    override val name = "Nocca Nocca"
    override val overview = "Move your blocks across a tiny board, climbing on top of the other player's to pin them down. The first to get one past the far side wins."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = NoccaState.serializer()
    override val players = 2..2
    override val options = listOf(tallOption, highestOption, higherOption, lowerOption, setupOption, wallsOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(10)
    override val hasHands = false

    // Tall blocks, gray ones and numbered ones
    override val wire = 97

    /** What a seat is yet to place. */
    internal fun supply(seat: Seat) = PileId("blocks", seat)

    internal fun setup(rules: Rules): Int = if (setupOption.onlyWith(rules)) rules[setupOption] else USUAL

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): NoccaState {
        val random = Random(seed)
        val white = seats(players).random(random)
        val blocks = blocks(rules[tallOption], rules[higherOption], rules[lowerOption], rules[highestOption])
        val walls = walls(rules[wallsOption] / 2, rules[highestOption], random)
        val row = field.filter { home(it) == Seat(0) }

        fun begun(squares: List<Square>) =
            NoccaState(white, Position((walls + squares.zip(blocks) { square, block -> square to listOf(block) }).mirrored(), white, rules[highestOption]))

        return when (setup(rules)) {
            RANDOM -> begun(row.shuffled(random))
            OWN -> begun(emptyList()).copy(left = blocks.sortedBy { it.levels }.flatMap { block -> listOf(white.other, white).map { block.copy(seat = it) } })
            else -> begun(row)
        }
    }

    override fun choices(state: NoccaState, seat: Seat): List<Choice<NoccaState>> {
        val talk = state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.copy(winners = seats(2).toSet(), said = Notice("It's a draw")) })
        if (seat != state.turn || state.talk.isOffered) return talk

        val towers = state.position.towers
        val moves = if (state.left.isNotEmpty()) {
            val next = state.left.count { it.seat == seat } - 1

            field.filter { home(it) == seat && it !in towers }.map { Move.Play(supply(seat), listOf(next), it.pile).then { _ -> state.placed(it) } }
        } else {
            state.position.steps.map { Move.Play(it.from.pile, listOf(towers.getValue(it.from).lastIndex), it.to.pile).then { _ -> state.stepped(it) } }
        }

        return moves + talk
    }

    override fun outcome(state: NoccaState): Outcome? = wonBy(state.winners)

    override val resigning = Resigning<NoccaState>(room = { !it.talk.isOffered }) { state, by -> state.copy(winners = setOf(by)) }

    override val stats: Stats<NoccaState> = Stats(
        count("Climbs onto theirs") { seat -> moved(seat)?.let { before.position.towers[it.to]?.last()?.seat } == seat.other },
        most("Most held down") { seat -> after.position.towers.values.filter { it.last().seat == seat }.sumOf { tower -> tower.count { it.seat == seat.other } } },
        count("Steps back") { seat -> moved(seat)?.let { abs(goal(seat).row - it.to.row) > abs(goal(seat).row - it.from.row) } },
    )

    private fun Change<NoccaState>.moved(seat: Seat): Step? = if (moveOf(seat) is Move.Play && before.left.isEmpty()) after.path.let { (from, to) -> Step(from, to) } else null

    override fun view(state: NoccaState, seat: Seat): TableView {
        val isTurned = seat.index == 1
        fun shade(owner: Seat) = if (owner == state.white) Shade.LIGHT else Shade.DARK

        val squares = field.map { square ->
            state.shown(square, board.cell(square, isTurned, home(square)?.let(::shade) ?: Shade.SHEET))
        }
        val goals = seats(2).map { state.shown(goal(it), board.cell(goal(it), isTurned, shade(it)).copy(column = 0, columns = COLUMNS)).copy(label = "Goal") }
        // Which are whose is not for words to say, since what color they are is up to the look of the table
        val colors = seats(2).map { owner ->
            val left = state.left.filter { it.seat == owner }
            // Apart from what is yet to be placed, for the last of that to be seen to go
            val (id, shown) = if (left.isEmpty()) PileId("color", owner) to listOf(Cube(owner)) else supply(owner) to left

            PileView(id, "", PileLayout.ROW, shown.map { state.block(it) }, kind = PieceKind.BLOCK)
        }

        return TableView(squares + goals + colors, state.said, ask = if (state.left.isEmpty() || state.talk.isOffered) "" else "Place a block in your row")
    }

    private fun NoccaState.shown(square: Square, place: PilePlace.Cell): PileView {
        val tower = position.towers[square].orEmpty()
        val glow = when {
            winners.isEmpty() -> Glow.MOVED.takeIf { square in path }
            else -> Glow.WON.takeIf { square == tower.lastOrNull()?.seat?.let(::goal) }
        }

        return square.holding(tower.map { block(it) }, PieceKind.BLOCK, place, glow)
    }

    private fun NoccaState.block(cube: Cube): Block {
        val color = when (cube.seat) {
            null -> PieceColor.GRAY
            white -> PieceColor.WHITE
            else -> PieceColor.BLACK
        }

        return Block(color, isTall = cube.levels > 1, cube.limit)
    }

    private fun NoccaState.placed(square: Square) = passed(position.with(left.last(), square), listOf(square)).copy(left = left.dropLast(1))

    private fun NoccaState.stepped(step: Step): NoccaState {
        val next = position.after(step)
        val after = passed(next, listOf(step.from, step.to))

        return when {
            step.to == goal(turn) -> after.copy(winners = setOf(turn), said = Notice("gets through and wins", turn))
            next.steps.isEmpty() -> after.copy(winners = setOf(turn), said = Notice("traps every block and wins", turn))
            after.seen.isDraw -> after.copy(winners = seats(2).toSet(), said = Notice(Repeats.DRAW))
            else -> after
        }
    }

    private fun NoccaState.passed(next: Position, path: List<Square>) = copy(position = next, path = path, seen = seen.and(next), talk = Talk(), said = null)
}
