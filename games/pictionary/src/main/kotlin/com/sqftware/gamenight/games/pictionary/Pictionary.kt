package com.sqftware.gamenight.games.pictionary

import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.WordCard
import com.sqftware.gamenight.table.WordLine
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What is going on: at the board until a card is taken, and then at the pads until everyone has read the word. */
enum class Stage {
    CARD, LOOK, DRAW, LATE, READ, ROLL, ROLLED, OVER;

    val isAtBoard: Boolean get() = this !in setOf(LOOK, DRAW, LATE, READ)
}

data class PictionaryState(
    val rules: Rules,
    /** The team of each seat in turn. */
    val teams: List<Int>,
    val seed: Long,
    /** The team whose turn it is. */
    val turn: Int,
    /** The square that each team is on. */
    val squares: List<Int> = listOf(0, 0),
    /** How often each has drawn, which says whose turn it is to. */
    val drew: List<Int> = listOf(0, 0),
    /** How many cards are done with. */
    val cards: Int = 0,
    val stage: Stage = Stage.CARD,
    /** Who has seen enough of the word to start. */
    val ready: Set<Seat> = emptySet(),
    /** Who types their guesses, as someone elsewhere has to. */
    val typing: Set<Seat> = emptySet(),
    /** Which team got the word that is read. */
    val got: Int? = null,
    val said: Notice? = null,
    val rolls: Int = 0,
)

/** Pictionary: one of a team draws a word for the others to guess before the sand runs out, and each that they get takes them along the board. */
object Pictionary : Game<PictionaryState> {
    private val TIME = 1.minutes

    /** For what was shouted in time to be tapped. */
    private val GRACE = 4.seconds

    private val TEAMS = listOf(PieceColor.RED, PieceColor.YELLOW)
    private val SIGNS = listOf("🔴", "🟡")
    private const val FULL = 55
    private const val SHORT = 35

    val squaresOption = RuleOption.Pick("pictionary.squares", "Board", choices = listOf(SHORT, FULL), default = FULL, words = mapOf(SHORT to "Short", FULL to "Full"))

    override val name = "Pictionary"
    override val players = 4..8
    override val options = listOf(squaresOption)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true

    /** In an All Play, two draw at once. */
    override val takesTurns = false

    override fun howToPlay(rules: Rules) = paragraphs(
        "Two teams race along a board of ${rules[squaresOption]} squares by guessing each other's drawings. You and your teammates take turns drawing.",
        "When you draw, peek at your word, then start the timer. Your team has one minute to guess it. Don't talk or point, and don't draw letters or numbers.",
        "Guess out loud! Whoever is drawing taps \"They got it\" once someone has it, or close enough. If you aren't in the same room, type your guess instead.",
        "If your team gets it, roll, move and draw again. If not, it's the other team's turn.",
        "The color of your square says what you draw: " + Category.entries.dropLast(1).joinToString { "${it.mark} is ${it.called.lowercase()}" } +
            ". On AP, All Play, someone from each team draws the same word at once, and the first team to get it takes the turn and rolls.",
        "To win, reach the last square and get an All Play word there on your own turn.",
    )

    val die = PileId("die")

    fun square(number: Int) = PileId("square $number")
    fun pad(artist: Seat) = PileId("pad", artist)

    val takeCard = Move.Say("Take a card")
    val start = Move.Say("Start timer")
    val gotIt = Move.Say("They got it!")
    val type = Move.Say("Type a guess")
    val shout = Move.Say("Hide keyboard")
    val guess = Move.Write("Guess", least = 1, most = 24, spaced = true)
    val roll = Move.Roll(die)

    override fun start(players: Int, rules: Rules, seed: Long) = PictionaryState(rules, List(players) { it % TEAMS.size }, seed, turn = seed.mod(TEAMS.size))

    override fun teams(players: Int, rules: Rules) = Teams(TEAMS.map { it.word }, most = players - 2)

    override fun teamed(state: PictionaryState, teams: List<Int>) = state.copy(teams = teams)

    override fun choices(state: PictionaryState, seat: Seat): List<Choice<PictionaryState>> = when (state.stage) {
        Stage.CARD -> if (seat != state.artist()) emptyList() else listOf(takeCard.then { state.copy(stage = Stage.LOOK, said = null) })
        Stage.LOOK -> if (seat !in state.artists - state.ready) emptyList() else listOf(start.then { state.readying(seat) })
        Stage.DRAW, Stage.LATE -> when {
            // A race, where both teams draw
            seat in state.artists -> listOf(gotIt.then(prompt = state.cards.takeIf { state.isAllPlay }) { state.getting(state.teamOf(seat)) })
            !state.isGuessing(seat) -> emptyList()
            seat in state.typing -> listOf(guess.then { state.guessing(seat, it.text) }, shout.then { state.copy(typing = state.typing - seat) })
            else -> listOf(type.then { state.copy(typing = state.typing + seat) })
        }
        Stage.ROLL -> if (seat != state.artist()) emptyList() else listOf(roll.then { state.copy(stage = Stage.ROLLED, rolls = state.rolls + 1) })
        Stage.READ, Stage.ROLLED, Stage.OVER -> emptyList()
    }

    override fun timer(state: PictionaryState) = when (state.stage) {
        Stage.DRAW -> TIME
        Stage.LATE -> GRACE
        else -> null
    }

    override fun showsTimer(state: PictionaryState) = state.stage == Stage.DRAW

    override fun timeUp(state: PictionaryState) =
        if (state.stage == Stage.DRAW) state.copy(stage = Stage.LATE, said = Notice("Time's up! Did they get it?", sound = Sound.TIME_UP))
        else state.copy(stage = Stage.READ, said = Notice("It was ${state.word.uppercase()}"))

    override fun onward(state: PictionaryState): PictionaryState? = when (state.stage) {
        Stage.READ -> state.read()
        Stage.ROLLED -> state.copy(stage = Stage.CARD, squares = state.squares.mapIndexed { team, square -> if (team == state.turn) minOf(square + state.rolled, state.last) else square })
        else -> null
    }

    override fun pause(state: PictionaryState) = if (state.stage == Stage.READ) 4.seconds else 1500.milliseconds

    override fun view(state: PictionaryState, seat: Seat) = TableView(
        if (state.stage.isAtBoard) state.board() else state.pads(seat),
        state.said ?: state.notice(),
        TEAMS.indices.map { Fact("${SIGNS[it]} ${TEAMS[it].word}", seats = state.members(it).toSet()) } + if (state.stage.isAtBoard) emptyList() else listOf(Fact(state.category.called)) + state.artists.map { Fact("Drawing", seats = setOf(it)) },
        ask = when (state.stage) {
            Stage.LOOK -> "Peek, then start"
            Stage.DRAW -> if (seat in state.artists) "Draw it!" else if (seat in state.typing) "Type your guess" else "Guess out loud!"
            Stage.LATE -> "Last chance!"
            else -> ""
        },
        hasKeyboard = !state.stage.isAtBoard && seat in state.typing && state.isGuessing(seat),
        draws = if (state.stage == Stage.DRAW && seat in state.artists) state.sketch(state.teamOf(seat)).number else null,
    )

    override fun outcome(state: PictionaryState) = if (state.stage == Stage.OVER) TEAMS.indices.map { state.members(it) }.wonBy(state.members(state.turn)) else null

    override val stats: Stats<PictionaryState> = Stats(
        count("Drawings guessed") { seat -> isDrawn && seat in before.artists && after.got == after.teamOf(seat) },
        count("Drawings missed") { seat -> isDrawn && seat in before.artists && after.got != after.teamOf(seat) },
        count("All Plays won") { seat -> isDrawn && before.isAllPlay && after.got == after.teamOf(seat) },
        rounds = Rounds("word", label = "Squares along", points = { state -> state.squares.withIndex().associate { (team, square) -> state.members(team).toSet() to square } }) {
            // Once the team that got it has moved
            starts { it.stage == Stage.CARD || it.stage == Stage.OVER }
        },
    )

    private val Change<PictionaryState>.isDrawn get() = starts { it.stage == Stage.READ }

    private fun PictionaryState.teamOf(seat: Seat) = teams[seat.index]

    private val Int.other get() = 1 - this

    private val PictionaryState.last get() = rules[squaresOption] - 1

    private val PictionaryState.category get() = categoryOf(squares[turn])

    /** Which the last square is too. */
    private fun categoryOf(square: Int) = Category.entries[square % Category.entries.size]

    private val PictionaryState.isAllPlay get() = category == Category.ALL_PLAY

    private fun PictionaryState.members(team: Int) = seats(teams.size).filter { teamOf(it) == team }

    private fun PictionaryState.artist(team: Int = turn) = members(team).let { it[drew[team] % it.size] }

    /** Whoever draws this word, or is about to. */
    private val PictionaryState.artists get() = if (isAllPlay) listOf(artist(), artist(turn.other)) else listOf(artist())

    private fun PictionaryState.isGuessing(seat: Seat) = seat !in artists && artists.any { teamOf(it) == teamOf(seat) }

    private fun PictionaryState.wordOf(category: Category) = category.words.shuffled(Random(seed + category.ordinal)).let { it[cards % it.size] }

    internal val PictionaryState.word get() = wordOf(category)

    /** One that nobody else has drawn on. */
    private fun PictionaryState.sketch(team: Int) = Sketch(cards * TEAMS.size + team, TEAMS[team])

    private val PictionaryState.rolled get() = Die.faces.random(Random(seed + rolls))

    private fun PictionaryState.readying(seat: Seat) = copy(ready = ready + seat).run { if (ready.size < artists.size) this else copy(stage = Stage.DRAW, ready = emptySet()) }

    private fun PictionaryState.getting(team: Int) = copy(stage = Stage.READ, got = team, said = Notice("${word.uppercase()}! ${TEAMS[team].word} got it", sound = Sound.CHEER))

    private fun PictionaryState.guessing(seat: Seat, text: String) = if (text.meant == word.meant) getting(teamOf(seat)) else copy(said = Notice("says $text", seat))

    /** Goes on from a word that everyone has read. The turn is for whoever got it, or else the other team. */
    private fun PictionaryState.read(): PictionaryState {
        if (got == turn && squares[turn] == last) return copy(stage = Stage.OVER, said = Notice("${TEAMS[turn].word} wins the game"))

        val drawn = drew.mapIndexed { team, times -> times + artists.count { teamOf(it) == team } }
        val next = got ?: turn.other

        return copy(turn = next, drew = drawn, cards = cards + 1, stage = if (got != null && squares[next] < last) Stage.ROLL else Stage.CARD, got = null, said = null)
    }

    /** What is said at the board, or at the pads before anyone has guessed. */
    private fun PictionaryState.notice(): Notice? = when (stage) {
        Stage.CARD -> if (isAllPlay) Notice("All Play! ${artists.joinToString(" and ") { it.named }} both draw") else Notice("draws for ${TEAMS[turn].word}", artist())
        Stage.ROLL -> Notice("rolls for ${TEAMS[turn].word}", artist())
        Stage.ROLLED -> Notice("${TEAMS[turn].word} moves $rolled")
        Stage.LOOK -> (artists - ready).first().let { Notice("is peeking at the word", it) }
        Stage.DRAW, Stage.LATE, Stage.READ, Stage.OVER -> null
    }

    /** The squares wind around the edge of the board, from the top of its middle and back, with the die inside. */
    private fun PictionaryState.board(): List<PileView> {
        val path = paths.getValue(rules[squaresOption])
        val (column, row) = path.first()
        val room = if (path.size == FULL) 4 else 2

        val spaces = path.mapIndexed { number, (column, row) ->
            val label = if (number == 0) "Start" else if (number == last) "Finish" else categoryOf(number).mark

            PileView(square(number), label, PileLayout.SPREAD, TEAMS.filterIndexed { team, _ -> squares[team] == number }.map(::Block), PilePlace.Cell(column, row, dye = categoryOf(number).color), kind = PieceKind.BLOCK)
        }

        return spaces +
            PileView(PileId("title"), name, PileLayout.SPREAD, emptyList(), PilePlace.Cell(column - 3, row + 1, columns = 5, dye = Dye.BLACK), kind = PieceKind.BLOCK) +
            PileView(die, "Die", PileLayout.SPREAD, listOf(Die(rolled)), PilePlace.Cell(column - 2, row + 2, Shade.BARE, columns = 3, rows = room), kind = PieceKind.DIE, rolls = listOf(rolls))
    }

    private val ways = mapOf('U' to Direction.UP, 'D' to Direction.DOWN, 'L' to Direction.LEFT, 'R' to Direction.RIGHT)
    private val paths = mapOf(
        FULL to path(5 to 2, "UURRRDDDDLLDDRRDDDDDLLLUUULLDDDLLLUUUUURRUULLUUUURRRDD"),
        SHORT to path(4 to 2, "UURRDDDDDDDDLLUULLDDLLUUUUUUUURRDD"),
    )

    /** The column and row of each square, from those of the first and which way each next one is. */
    private fun path(first: Pair<Int, Int>, turns: String) = turns.map(ways::getValue).runningFold(first) { (column, row), way -> column + way.x to row + way.y }

    /** A pad for each team that draws, with that of [seat] first. Whoever draws on it finds their card there when they peek, and it lies on top until they start. */
    private fun PictionaryState.pads(seat: Seat): List<PileView> = artists.sortedByDescending { teamOf(it) == teamOf(seat) }.map { artist ->
        val card = if (seat == artist && stage != Stage.READ) listOf(WordCard(Category.entries.map { WordLine(it.mark, it.color, wordOf(it)) }, category.ordinal)) else emptyList()

        PileView(pad(artist), "${TEAMS[teamOf(artist)].word} pad", PileLayout.STACK, listOf(sketch(teamOf(artist)).takeIf { stage != Stage.LOOK }), kind = PieceKind.PAD, secret = card)
    }
}

/** Alike for two ways to say the same: with or without spaces, "a" or "the" before it, or an "s" after it. */
private val String.meant get() = uppercase().replace(Regex("^(AN?|THE) "), "").filter { it != ' ' }.removeSuffix("S")
