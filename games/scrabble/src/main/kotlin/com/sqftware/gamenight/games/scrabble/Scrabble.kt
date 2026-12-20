package com.sqftware.gamenight.games.scrabble

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.letterTiles
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.views
import com.sqftware.gamenight.words.WordList
import com.sqftware.gamenight.words.lines
import com.sqftware.gamenight.words.spelled
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class ScrabbleState(
    val rules: Rules,
    val scores: Scores,
    val turn: Seat,
    val bag: List<LetterTile>,
    val racks: Map<Seat, List<LetterTile>>,
    val board: Map<Square, LetterTile> = emptyMap(),
    /** What the seat whose turn it is has laid so far, which it may still take back. */
    val laid: Map<Square, LetterTile> = emptyMap(),
    /** Whether it is to pass instead, or to pick tiles to exchange. */
    val isSkipping: Boolean = false,
    /** Those it has put in the bag, and is yet to draw as many others for. */
    val exchanged: List<LetterTile> = emptyList(),
    /** Who is yet to accept or challenge what is laid, once it is played. */
    val judges: Set<Seat> = emptySet(),
    /** Who is to miss their next turn, once for each that they owe. */
    val missing: List<Seat> = emptyList(),
    /** What was laid in the turn before. */
    val last: Set<Square> = emptySet(),
    /** How many turns in a row have scored nothing. */
    val scoreless: Int = 0,
    val said: Notice? = null,
    val end: End? = null,
)

/** What comes after the last turn, each for a while. */
enum class End { PLAYED, COUNTED, OVER }

/** Scrabble: words are laid across and down from those on the board, for the points of their tiles and of the squares under them. */
object Scrabble : Game<ScrabbleState> {
    private const val RACK = 7
    private const val ALL_LAID = 50
    private const val END = 14
    private val CENTER = Square(END / 2, END / 2)
    private val GRID = SquareBoard(END + 1)

    /** From a corner of the board in to its center: the rest is the same, mirrored. */
    private val QUARTER = listOf("T..d...T", ".D...t..", "..D...d.", "d..D...d", "....D...", ".t...t..", "..d...d.", "T..d...*")

    /** How many there are of each, by what it is worth. */
    internal val TILES = mapOf(1 to "A9 E12 I9 O8 U4 L4 N6 R6 S4 T6", 2 to "D4 G3", 3 to "B2 C2 M2 P2", 4 to "F2 H2 V2 W2 Y2", 5 to "K1", 8 to "J1 X1", 10 to "Q1 Z1")
        .flatMap { (points, letters) -> letterTiles(letters, points) } + List(2) { LetterTile.BLANK }

    internal const val CHANGED = 0
    internal const val LOST = 1
    internal const val CHALLENGED = 2

    val wrongOption =
        RuleOption.Pick("scrabble.wrong", "A word that isn't one", choices = listOf(CHANGED, LOST, CHALLENGED), default = CHANGED, words = mapOf(CHANGED to "Try again", LOST to "Lose turn", CHALLENGED to "Challenge"))

    override val name = "Scrabble"
    override val wire = 45
    override val players = 2..4
    override val options = listOf(wrongOption)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true
    override val deals = true

    override fun howToPlay(rules: Rules) = paragraphs(
        "Score the most points by laying letter tiles on the board to make words.",
        "Drag tiles from your rack onto the board, all in one line, across or down. The first word goes over the star. After that, yours must join what's there, and every row of letters you make or add to must be a word.",
        "Each word you make or add to scores the points on its tiles. A colored square under a tile you just laid counts its letter (DL and TL) or the whole word (DW and TW) two or three times. Laying all seven tiles scores 50 more. You then draw back up to seven.",
        "A blank tile can be any letter, and scores nothing.",
        when (rules[wrongOption]) {
            LOST -> "If you play something that isn't a word, you take your tiles back and lose your turn."
            CHALLENGED -> "You can bluff! What you play counts once everyone else accepts it, word or not. But if someone challenges it and any word you made isn't one, you take your tiles back and lose your turn. If they all are, the challenger misses their next turn."
            else -> "If you play something that isn't a word, you can change it."
        },
        "Instead of playing you can pass, or exchange any of your tiles while there are at least seven in the bag.",
        "The game ends when the bag is empty and someone has played their last tile, or when nobody has scored for two rounds, or three with two players. Everyone loses the points of the tiles they have left, and whoever has none left gets them all. If that ties, whoever was ahead before it wins.",
    )

    val bag = PileId("bag")
    val exchange = Move.Say("Exchange or pass")
    val pass = Move.Say("Pass")
    val cancel = Move.Say("Cancel")
    val takeBack = Move.Say("Take back")
    val challenge = Move.Say("Challenge")
    val accept = Move.Say("Accept")

    fun rack(seat: Seat) = PileId("hand", seat)

    fun playFor(points: Int) = Move.Say("Play for $points")

    override fun start(players: Int, rules: Rules, seed: Long): ScrabbleState {
        val random = Random(seed)
        val tiles = TILES.shuffled(random)
        val racks = seats(players).zip(tiles.chunked(RACK)).toMap()
        val first = racks.keys.random(random)

        return ScrabbleState(rules, racks.keys.associate { setOf(it) to 0 }, first, tiles.drop(players * RACK), racks, said = Notice("goes first", first))
    }

    override fun choices(state: ScrabbleState, seat: Seat): List<Choice<ScrabbleState>> = when {
        seat in state.judges -> state.judging(seat)
        seat != state.turn || state.judges.isNotEmpty() -> emptyList()
        state.isSkipping -> listOfNotNull(
            if (state.canExchange) Move.Play(rack(seat), state.rack.indices.toList(), bag, most = RACK, word = "Exchange").then { state.exchanging(it.positions) } else null,
            pass.then { state.passing(Notice("passes", seat)) },
            cancel.then { state.copy(isSkipping = false) },
        )
        state.unnamed != null -> Move.Write.LETTERS.map { letter -> Move.Say("$letter").then { state.naming(letter) } } + takeBack.then { state.back(state.laid.keys) }
        state.laid.isEmpty() -> state.laying() + (if (state.canExchange) exchange else pass).then { state.copy(isSkipping = true) }
        else -> state.laying() + state.moving() + takeBack.then { state.back(state.laid.keys) } + listOfNotNull(state.words()?.let { words -> playFor(state.points(words)).then { state.playing(words) } })
    }

    // Tiles exchanged go into the bag
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.to != bag

    override fun view(state: ScrabbleState, seat: Seat): TableView {
        val glowing = state.laid.keys.ifEmpty { state.last }
        val squares = GRID.squares.map { square ->
            square.holding(state.tile(square), PieceKind.LETTER_TILE, GRID.cell(square, isTurned = false, square.shade), Glow.MOVED.takeIf { square in glowing })
        }
        val racks = state.racks.views(PieceKind.LETTER_TILE, seat, isOver = state.end != null).map { rack ->
            // Which keeps room for those that may still be taken back
            val out = if (rack.id.seat == state.turn) state.laid.size + state.exchanged.size else 0

            rack.copy(label = "Rack", gaps = (rack.pieces.size until rack.pieces.size + out).toSet())
        }

        return TableView(
            squares + racks + PileView(bag, "Bag", PileLayout.STACK, (state.bag + state.exchanged).map { null }, kind = PieceKind.BAG),
            outcome(state)?.lastWord() ?: state.said,
            state.scores.facts("Points") + state.missing.distinct().map { Fact("Skipped", seats = setOf(it)) },
            ask = state.ask,
            hasKeyboard = state.unnamed != null && seat == state.turn,
        )
    }

    override fun onward(state: ScrabbleState): ScrabbleState? = when {
        state.exchanged.isNotEmpty() -> state.drawing()
        state.end == End.PLAYED -> state.counting()
        state.end == End.COUNTED -> state.copy(end = End.OVER)
        else -> null
    }

    override fun pause(state: ScrabbleState): Duration = if (state.end == null) 1.seconds else 3.seconds

    override fun outcome(state: ScrabbleState): Outcome? =
        if (state.end == End.OVER) placedByHighest(state.racks.size, Tiebreaker("more points before leftover tiles") { -state.leftOver.getValue(it) }) { state.scores.getValue(setOf(it)) } else null

    override val stats: Stats<ScrabbleState> = Stats(
        most("Best turn") { seat -> played(seat)?.let { before.points(it) } },
        most("Longest word") { seat -> played(seat)?.maxOf { it.size } },
        sum("Words made") { seat -> played(seat)?.size },
        count("All seven laid") { seat -> played(seat) != null && before.laid.size == RACK },
        count("Not a word") { seat -> before.turn == seat && isTurnedDown },
        // The last turn is followed by what the tiles left over come to
        rounds = Rounds("turn", points = ScrabbleState::scores) { after.end == null && isTurnOver || starts { it.end == End.COUNTED } },
    )

    private val Change<ScrabbleState>.isTurnOver get() = after.board.size > before.board.size || after.scoreless > before.scoreless

    /** The words that [seat] has just scored, if it has. */
    private fun Change<ScrabbleState>.played(seat: Seat): List<List<Square>>? = if (before.turn == seat && after.board.size > before.board.size) before.words() else null

    /** Whether what was to be played has just been found to be no word. */
    private val Change<ScrabbleState>.isTurnedDown: Boolean
        get() = after.board == before.board && after.judges.isEmpty() && (move == challenge || move is Move.Say && before.words()?.let { move == playFor(before.points(it)) } == true)

    private val ScrabbleState.canExchange get() = bag.size >= RACK

    private val ScrabbleState.ask get() = when {
        unnamed != null -> "Name the blank"
        judges.isNotEmpty() -> "All real words?"
        isSkipping -> if (canExchange) "Pick tiles to exchange" else "Pass your turn?"
        laid.isEmpty() || words() != null -> "Make a word"
        hasGap -> "Leave no gaps"
        board.isEmpty() -> if (CENTER in laid) "Make a word" else "Cover the star"
        else -> "Join the other words"
    }

    private val ScrabbleState.rack get() = racks.getValue(turn)

    /** Where a blank lies that is yet to be given its letter. */
    private val ScrabbleState.unnamed get() = laid.keys.firstOrNull { laid[it] == LetterTile.BLANK }

    private fun ScrabbleState.tile(square: Square) = laid[square] ?: board[square]

    private fun ScrabbleState.naming(letter: Char) = copy(laid = laid.mapValues { (_, tile) -> if (tile == LetterTile.BLANK) LetterTile(letter, points = 0) else tile })

    /** The free squares in line with all of [others]. */
    private fun ScrabbleState.open(others: Set<Square>) = GRID.squares.filter { square -> tile(square) == null && (others.all { it.row == square.row } || others.all { it.column == square.column }) }

    private fun ScrabbleState.laying(): List<Choice<ScrabbleState>> =
        if (rack.isEmpty()) emptyList() else open(laid.keys).map { square ->
            Move.Play(rack(turn), rack.indices.toList(), square.pile, most = 1).then { play ->
                val tile = rack[play.positions.single()]

                copy(laid = laid + (square to tile), racks = racks + (turn to rack - tile))
            }
        }

    /** What is laid, to another square or back to the rack. */
    private fun ScrabbleState.moving(): List<Choice<ScrabbleState>> = laid.flatMap { (from, tile) ->
        val rest = laid - from

        open(rest.keys).map { to -> Move.Play(from.pile, listOf(0), to.pile).then { copy(laid = rest + (to to tile)) } } + Move.Play(from.pile, listOf(0), rack(turn)).then { back(setOf(from)) }
    }

    /** A blank is one again, whatever it was to be. */
    private fun ScrabbleState.back(squares: Set<Square>) =
        copy(laid = laid - squares, racks = racks + (turn to rack + squares.map { laid.getValue(it) }.map { if (it.points == 0) LetterTile.BLANK else it }))

    /** The lines of tiles that those laid are in, across and down. */
    private val ScrabbleState.lines get() = (board + laid).lines(laid.keys)

    private val ScrabbleState.hasGap get() = lines.all { it.size > 1 }

    /** Every word that the laid tiles make or add to, if they lie as they may: all in one line with no gap, and joined to the rest. */
    private fun ScrabbleState.words(): List<List<Square>>? {
        val words = lines.flatten().filter { it.size > 1 }
        val isJoined = if (board.isEmpty()) CENTER in laid else words.flatten().any { it in board }

        return words.takeIf { it.isNotEmpty() && isJoined && !hasGap }
    }

    private fun ScrabbleState.spelled(word: List<Square>) = (board + laid).spelled(word)

    private fun ScrabbleState.points(words: List<List<Square>>) = words.sumOf { worth(it) } + if (laid.size == RACK) ALL_LAID else 0

    private fun ScrabbleState.worth(word: List<Square>): Int {
        val letters = word.sumOf { square -> board[square]?.points ?: (laid.getValue(square).points * square.letterTimes) }

        return word.filter { it in laid }.fold(letters) { points, square -> points * square.wordTimes }
    }

    private fun ScrabbleState.playing(words: List<List<Square>>): ScrabbleState {
        val wrong = wrong(words)
        val tried = Notice("tries ${verdict(wrong)}", turn)

        return when {
            rules[wrongOption] == CHALLENGED -> copy(judges = racks.keys - turn, said = told(words))
            wrong.isEmpty() -> copy(said = told(words)).played(words)
            rules[wrongOption] == LOST -> back(laid.keys).passing(tried)
            else -> copy(said = tried)
        }
    }

    private fun ScrabbleState.judging(seat: Seat): List<Choice<ScrabbleState>> {
        val words = checkNotNull(words())

        return listOf(
            // Without a prompt, since a race would cover the board on a phone that everyone shares, and being first is worth nothing
            challenge.then { challenged(words, seat) },
            accept.then { if (judges.size == 1) played(words) else copy(judges = judges - seat) },
        )
    }

    private fun ScrabbleState.challenged(words: List<List<Square>>, by: Seat): ScrabbleState {
        val wrong = wrong(words)

        return if (wrong.isEmpty()) {
            copy(missing = missing + by, said = Notice("challenges ${verdict(words, not = "")}, and misses a turn", by)).played(words)
        } else {
            back(laid.keys).passing(Notice("challenges ${verdict(wrong)}", by))
        }
    }

    private fun ScrabbleState.wrong(words: List<List<Square>>) = words.filter { spelled(it) !in WordList }

    private fun ScrabbleState.verdict(words: List<List<Square>>, not: String = "n't") =
        "${words.joinToString(" and ") { spelled(it) }}, which ${if (words.size == 1) "is$not a word" else "are$not words"}"

    private fun ScrabbleState.told(words: List<List<Square>>): Notice {
        val played = "plays ${spelled(words.maxWith(compareBy({ word -> word.count(laid::containsKey) }, { it.size })))} for ${points(words)}"

        return if (laid.size == RACK) Notice("$played, with all seven tiles!", turn, Sound.CHEER) else Notice(played, turn)
    }

    private fun ScrabbleState.played(words: List<List<Square>>): ScrabbleState {
        val points = points(words)
        val drawn = RACK - rack.size

        return copy(
            scores = scores.adding { if (turn in it) points else 0 },
            bag = bag.drop(drawn),
            racks = racks + (turn to rack + bag.take(drawn)),
            board = board + laid,
            laid = emptyMap(),
            last = laid.keys,
            scoreless = 0,
        ).nextTurn()
    }

    private fun ScrabbleState.exchanging(positions: List<Int>): ScrabbleState {
        val said = Notice(if (positions.size == 1) "exchanges a tile" else "exchanges ${positions.size} tiles", turn)

        return copy(isSkipping = false, exchanged = positions.map(rack::get), racks = racks + (turn to rack.filterIndexed { at, _ -> at !in positions }), said = said)
    }

    private fun ScrabbleState.drawing(): ScrabbleState {
        val drawn = bag.take(exchanged.size)
        // Seeded by what nobody has seen
        val rest = (bag.drop(drawn.size) + exchanged).shuffled(Random(bag.hashCode()))

        return copy(exchanged = emptyList(), racks = racks + (turn to rack + drawn), bag = rest).passing(checkNotNull(said))
    }

    private fun ScrabbleState.passing(said: Notice) = copy(isSkipping = false, scoreless = scoreless + 1, said = said).nextTurn()

    private fun ScrabbleState.nextTurn(): ScrabbleState {
        val isLast = out != null || scoreless == maxOf(6, racks.size * 2)
        val next = racks.keys.inTurnAfter(turn).first()

        return if (next in missing) copy(turn = next, missing = missing - next).nextTurn() else copy(turn = next, judges = emptySet(), end = if (isLast) End.PLAYED else null)
    }

    /** Whoever has no tiles left, if anyone. */
    private val ScrabbleState.out get() = racks.keys.firstOrNull { racks.getValue(it).isEmpty() }

    /** What the tiles left over are worth to each seat once the game ends. */
    private val ScrabbleState.leftOver: Map<Seat, Int> get() {
        val left = racks.mapValues { (_, tiles) -> tiles.sumOf { it.points } }

        return left.mapValues { (seat, points) -> if (seat == out) left.values.sum() else -points }
    }

    private fun ScrabbleState.counting(): ScrabbleState {
        val said = out?.let { Notice("gets ${leftOver.getValue(it)} for the others' tiles", it) } ?: Notice("Everyone loses the points of their tiles")

        return copy(end = End.COUNTED, scores = scores.adding { leftOver.getValue(it.single()) }, said = said)
    }

    private val Square.shade get() = when (QUARTER[minOf(row, END - row)][minOf(column, END - column)]) {
        'd' -> Shade.DOUBLE_LETTER
        't' -> Shade.TRIPLE_LETTER
        'D' -> Shade.DOUBLE_WORD
        'T' -> Shade.TRIPLE_WORD
        '*' -> Shade.STAR
        else -> Shade.LETTERS
    }

    private val Square.letterTimes get() = if (shade == Shade.TRIPLE_LETTER) 3 else if (shade == Shade.DOUBLE_LETTER) 2 else 1

    private val Square.wordTimes get() = if (shade == Shade.TRIPLE_WORD) 3 else if (shade == Shade.DOUBLE_WORD || shade == Shade.STAR) 2 else 1
}
