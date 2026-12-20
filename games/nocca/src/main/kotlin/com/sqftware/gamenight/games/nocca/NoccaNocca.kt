package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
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
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.math.abs
import kotlin.random.Random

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

    /** How high so many levels are, in words. */
    private val HIGH = listOf("none", "one", "two", "three", "four", "five")

    val setupOption = RuleOption.Pick("nocca.setup", "Setup", choices = listOf(USUAL, RANDOM, OWN), default = USUAL, words = mapOf(USUAL to "Usual", RANDOM to "Random", OWN to "Your own"))
    val tallOption = RuleOption.Pick("nocca.tall", "Tall blocks each", choices = heights.indices.toList(), default = 0, words = mapOf(0 to "None"))
    val highestOption = RuleOption.Pick("nocca.highest", "Highest stack", choices = listOf(2, 3, 4), default = 3)
    val higherOption = RuleOption.Pick("nocca.higher", "Blocks each that go one higher", choices = listOf(0, 1, 2), default = 0, words = mapOf(0 to "None"))
    val lowerOption = RuleOption.Pick("nocca.lower", "Blocks each that go one lower", choices = listOf(0, 1, 2), default = 0, words = mapOf(0 to "None"))

    // Fewer than there are columns, or they could close off the board
    val wallsOption = RuleOption.Pick("nocca.walls", "Walls", choices = listOf(0, 2, 4), default = 0, words = mapOf(0 to "None"))

    override val name = "Nocca Nocca"
    override val players = 2..2
    override val options = listOf(setupOption, tallOption, highestOption, higherOption, lowerOption, wallsOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(10)
    override val hasHands = false

    // Tall blocks, gray ones and numbered ones
    override val wire = 97

    /** What a seat is yet to place. */
    internal fun supply(seat: Seat) = PileId("blocks", seat)

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Get one of your blocks into the goal past the far side of the board.",
        when (rules[setupOption]) {
            RANDOM -> "Your five blocks start at random in the two rows nearest you, and theirs are set up the same way."
            OWN -> "First take turns placing your five blocks, each on an empty square in the two rows nearest you."
            else -> null
        },
        "Move one block a turn, to any square next to it, even backward or diagonally. Tap it and then where it goes, or drag it there.",
        "You can climb onto any block, yours or theirs, up to ${HIGH[rules[highestOption]]} high. A block with another on top of it can't move.",
        rules[tallOption].takeIf { it > 0 }?.let { "${if (it == 1) "One of your blocks is" else "$it of your blocks are"} tall, which counts as two high." },
        rules[higherOption].takeIf { it > 0 }?.let { numbered(it, rules[highestOption] + 1) },
        rules[lowerOption].takeIf { it > 0 }?.let { numbered(it, rules[highestOption] - 1) },
        rules[wallsOption].takeIf { it > 0 }?.let { "$it squares start with a wall of gray blocks, the same for both of you. Nobody can move those, but you can climb onto them like any others." },
        "You also win if the other player can't move.",
        "It's a draw if the same position comes up three times.",
    )

    private fun numbered(count: Int, limit: Int) =
        "${if (count == 1) "One of your blocks has" else "$count of your blocks have"} a $limit on top, and can ${if (limit == 1) "never climb" else "climb up to ${HIGH[limit]} high"}, whatever the rest can do."

    override fun start(players: Int, rules: Rules, seed: Long): NoccaState {
        val random = Random(seed)
        val white = seats(players).random(random)
        val blocks = blocks(rules[tallOption], rules[higherOption], rules[lowerOption], rules[highestOption])
        val walls = walls(rules[wallsOption] / 2, rules[highestOption], random)
        val home = field.filter { home(it) == Seat(0) && it !in walls }

        fun begun(squares: List<Square>) =
            NoccaState(white, Position((walls + squares.zip(blocks) { square, block -> square to listOf(block) }).mirrored(), white, rules[highestOption]))

        return when (rules[setupOption]) {
            RANDOM -> begun(home.shuffled(random))
            OWN -> begun(emptyList()).copy(left = blocks.sortedBy { it.levels }.flatMap { block -> listOf(white.other, white).map { block.copy(seat = it) } })
            else -> begun(home)
        }
    }

    override fun choices(state: NoccaState, seat: Seat): List<Choice<NoccaState>> {
        val talk = state.talk.choices(seat, state.turn, said = { state.saying(it) }, ended = { winners, how -> state.copy(talk = Talk(), winners = winners, said = how) })
        if (seat != state.turn || state.talk.asked != null) return talk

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
            val shade = when (square.row) {
                1 -> shade(Seat(0))
                ROWS - 2 -> shade(Seat(1))
                else -> Shade.SHEET
            }

            state.shown(square, board.cell(square, isTurned, shade))
        }
        val goals = seats(2).map { state.shown(goal(it), board.cell(goal(it), isTurned, shade(it)).copy(column = 0, columns = COLUMNS)).copy(label = "Goal") }
        // Which are whose is not for words to say, since what color they are is up to the look of the table
        val colors = seats(2).map { owner ->
            val left = state.left.filter { it.seat == owner }
            // Apart from what is yet to be placed, for the last of that to be seen to go
            val (id, shown) = if (left.isEmpty()) PileId("color", owner) to listOf(Cube(owner)) else supply(owner) to left

            PileView(id, "", PileLayout.ROW, shown.map { state.block(it) }, kind = PieceKind.BLOCK)
        }

        return TableView(squares + goals + colors, state.talk.question(seat, state.turn) ?: state.said, ask = if (state.left.isEmpty() || state.talk.asked != null) "" else "Place a block in your two rows")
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

    private fun NoccaState.saying(next: Talk) = copy(talk = next, said = talk.heard(next, turn) ?: said)
}
