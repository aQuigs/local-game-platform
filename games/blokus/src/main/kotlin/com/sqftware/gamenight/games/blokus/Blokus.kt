package com.sqftware.gamenight.games.blokus

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TileSet
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.amountIn
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.placed
import com.sqftware.gamenight.table.room
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.theLessTheBetter
import com.sqftware.gamenight.table.then
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The colors in the order they play. */
internal val DYES = listOf(Dye.BLUE, Dye.YELLOW, Dye.RED, Dye.GREEN)

/** The room for another piece of [set] among these: pieces of a color meet only corner to corner, and the first of them covers a corner of the board. */
internal fun List<Laid>.room(set: Int, size: Int = Blokus.SIZE): List<String> {
    val own = filter { it.set == set }.flatMap { it.squares }
    val corners = listOf(0, size - 1).let { ends -> ends.flatMap { column -> ends.map { Square(column, it) } } }

    return room(size, taken = flatMap { it.squares } union own.flatMap { it.beside }, starts = own.flatMap { it.around }.ifEmpty { corners }.toSet())
}

@Serializable
data class BlokusState(
    val rules: Rules,
    val players: Int,
    /** Who has blue. */
    val first: Seat,
    val laid: List<Laid> = emptyList(),
    /** The color to play, until none can. */
    val turn: Int? = 0,
    /** The colors that can't play any more. */
    val out: Set<Int> = emptySet(),
    /** How many passed in a row since the last piece was laid. */
    val passes: Int = 0,
    /** How often the [shared] color was passed. */
    val sharedPasses: Int = 0,
    val said: Notice? = null,
) {
    /** What color [turn] can lay, and where. */
    internal val room: List<String> by lazy { turn?.let { laid.room(it) }.orEmpty() }
    internal val shapes: List<Polyomino> by lazy { turn?.let { set -> left(set).filter { it.placed(set, room).any() } }.orEmpty() }

    internal fun left(set: Int): List<Polyomino> = Polyomino.inTray - laid.filter { it.set == set }.map { it.shape }.toSet()

    /** The color that three players take turns with, which counts for none of them. */
    internal val shared get() = DYES.lastIndex.takeIf { players == 3 }

    internal fun seatOf(set: Int) = Seat((first.index + if (set == shared) laid.count { it.set == set } + sharedPasses else set) % players)

    internal fun setsOf(seat: Seat): List<Int> = DYES.indices.filter { it != shared && seatOf(it) == seat }
}

/** Blokus: each color's pieces go down one at a time, each touching its own only corner to corner, until nobody has room for another. */
object Blokus : Game<BlokusState> {
    val advanced = RuleOption.Switch("blokus.advanced", "Advanced scoring", default = false)
    val teamsOption = RuleOption.Switch("blokus.teams", "Teams of two, with 4 players", default = false)

    override val name = "Blokus"
    override val overview = "Fit your colored pieces onto a shared board, where each may touch your others only at the corners. The board fills up fast, so block the others out."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = BlokusState.serializer()
    override val players = 2..4
    override val options = listOf(advanced, teamsOption, showMoves)
    override val category = GameCategory.BOARD
    override val isNiche = true
    override val inPlay get() = recorded
    override val hasHands = false
    override val wire = 167

    internal const val SIZE = 20
    internal val board = PileId("board")
    internal val pass = Move.Say("Pass")

    /** What a color earns with all of its pieces laid, and more if the last was the single square. */
    private const val ALL_LAID = 15
    private const val SINGLE_LAST = 5

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long) = BlokusState(rules, players, first = seats(players).random(Random(seed)))

    override fun teams(players: Int, rules: Rules) = if (players == 4 && rules[teamsOption]) teamsAcross(2, each = 2) else null

    override fun choices(state: BlokusState, seat: Seat): List<Choice<BlokusState>> = with(state) {
        if (turn == null || seat != seatOf(turn)) return emptyList()

        // Where moves are shown, everyone sees that there is a place
        listOfNotNull(Move.Lay(board, turn, shapes, room).then { made -> laying(checkNotNull(made.laid)) }, if (rules[showMoves]) null else pass.then { passing(turn) })
    }

    override fun tries(state: BlokusState, seat: Seat): List<Try> = with(state) {
        if (turn == null || seat != seatOf(turn)) emptyList() else listOf(Try(Move.Lay(board, turn, left(turn))) { made -> refusal(turn, (made as Move.Lay).laid?.squares.orEmpty().toSet()) })
    }

    override fun outcome(state: BlokusState) = if (state.turn == null) state.scores.outcome(lowestWins = !state.rules[advanced]) else null

    override fun meritOf(score: String) = if ("point" in score) amountIn(score) else theLessTheBetter(score)

    override val stats: Stats<BlokusState> = Stats(
        atTheEnd("Pieces laid") { seat -> laid.count { it.set in setsOf(seat) } },
        atTheEnd("Squares covered") { seat -> laid.filter { it.set in setsOf(seat) }.sumOf { it.shape.size } },
    )

    internal fun BlokusState.laying(piece: Laid): BlokusState = copy(laid = laid + piece, passes = 0).next(piece.set)

    /** It is asked again on its next turn, unless every color that still can has passed in a row. */
    private fun BlokusState.passing(set: Int): BlokusState {
        val next = copy(passes = passes + 1, sharedPasses = sharedPasses + if (set == shared) 1 else 0).next(set, passer = seatOf(set))

        return if (next.passes < DYES.size - next.out.size) next else next.copy(turn = null)
    }

    /** On from the color that played [last] to the next that can. One passed over stays out, since only its own pieces make room for it. */
    private fun BlokusState.next(last: Int, passer: Seat? = null): BlokusState {
        val waiting = DYES.indices.map { (last + 1 + it) % DYES.size } - out
        val passed = waiting.takeWhile { copy(turn = it).shapes.isEmpty() }
        val stuck = passed.filter { left(it).isNotEmpty() }
        val others = stuck.drop(1).joinToString("") { ", nor ${seatOf(it).named} with ${DYES[it].word}" }
        val said = stuck.firstOrNull()?.let { set ->
            val cannot = "can't go with ${DYES[set].word}$others"

            if (passer == null) Notice(cannot, seatOf(set), Sound.KNOCK) else Notice("passes, and ${seatOf(set).named} $cannot", passer, Sound.KNOCK)
        }

        return copy(turn = waiting.getOrNull(passed.size), out = out + passed, said = said ?: passer?.let { Notice("passes", it) })
    }

    /** Why no piece of [set] may cover these [squares]. */
    private fun BlokusState.refusal(set: Int, squares: Set<Square>): String {
        val own = laid.filter { it.set == set }.flatMapTo(mutableSetOf()) { it.squares }
        val dye = DYES[set]

        return when {
            squares.any { it.column !in 0 until SIZE || it.row !in 0 until SIZE } -> "That's off the board"
            laid.any { piece -> piece.squares.any(squares::contains) } -> "Another piece is there"
            own.isEmpty() -> "The first ${dye.word} piece goes in a corner"
            squares.any { it.beside.any(own::contains) } -> "${dye.title} pieces can't touch along a side"
            else -> "${dye.title} pieces have to touch at a corner"
        }
    }

    /** The squares that each side has left, or by [advanced] scoring what it has earned. */
    internal val BlokusState.scores: Scores get() = sides.associateWith { side -> side.flatMap(::setsOf).sumOf { score(it) } }

    private val BlokusState.sides get() = if (teams(players, rules) == null) seats(players).map(::setOf) else partners

    private fun BlokusState.squaresLeft(set: Int) = left(set).sumOf { it.size }

    private fun BlokusState.score(set: Int): Int = when {
        !rules[advanced] -> squaresLeft(set)
        left(set).isNotEmpty() -> -squaresLeft(set)
        laid.last { it.set == set }.shape == Polyomino.I1 -> ALL_LAID + SINGLE_LAST
        else -> ALL_LAID
    }

    internal fun pile(tiling: Tiling) = PileView(board, "Board", PileLayout.STACK, listOf(tiling), kind = PieceKind.TILING)

    override fun view(state: BlokusState, seat: Seat): TableView = with(state) {
        val sets = DYES.mapIndexed { set, dye -> TileSet(dye, seatOf(set), left(set), isOut = set in out) }
        val outcome = outcome(state)
        val facts = (if (outcome == null) seats(players).map(::setOf) else sides).map { side ->
            val colors = side.flatMap(::setsOf)

            Fact(capitalized(colors.map { DYES[it].word }.listed()), if (outcome != null && rules[advanced]) colors.sumOf { score(it) }.let { if (abs(it) == 1) "$it point" else "$it points" } else "${colors.sumOf { squaresLeft(it) }} left", side)
        }

        TableView(
            listOf(pile(Tiling(SIZE, sets, laid, turn))),
            outcome?.lastWord() ?: said,
            facts,
            partners = sides.first { seat in it } - seat,
            ask = turn?.let { "Lay a ${DYES[it].word} piece" }.orEmpty(),
        )
    }
}
