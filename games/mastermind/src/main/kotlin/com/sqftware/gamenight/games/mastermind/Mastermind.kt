package com.sqftware.gamenight.games.mastermind

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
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
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** The color in each hole of a row, or null where there is none yet. */
internal typealias Pegs = List<Dye?>

internal const val HOLES = 4
internal const val GUESSES = 10

/** How many columns of the board the score of a guess takes up, beside it. */
private const val KEY = 2

private val none: Pegs = List(HOLES) { null }

/** How many pegs of a [guess] are right, and how many more are only of a right color. */
internal data class Key(val right: Int, val misplaced: Int)

internal fun Pegs.key(guess: Pegs): Key {
    val right = zip(guess).count { (one, other) -> one == other }

    return Key(right, misplaced = distinct().sumOf { color -> minOf(count { it == color }, guess.count { it == color }) } - right)
}

enum class Stage {
    HIDING,
    GUESSING,

    /** The last guess is about to be scored. */
    SCORING,

    /** The code is there for all to see. */
    SHOWN,
}

data class MastermindState(
    val repeats: Boolean,
    val rounds: Int,
    /** Whose code it is. */
    val maker: Seat,
    val stage: Stage = Stage.HIDING,
    val code: Pegs = none,
    /** From the first, and the last of them may still be in the making. */
    val guesses: List<Pegs> = emptyList(),
    /** How many guesses each seat has made, and one more for each code it did not crack. */
    val needed: List<Int> = listOf(0, 0),
    val round: Int = 1,
) {
    val breaker: Seat get() = maker.other
    val placer: Seat? get() = if (stage == Stage.HIDING) maker else breaker.takeIf { stage == Stage.GUESSING }
    val isCracked: Boolean get() = guesses.lastOrNull() == code
    val isOver: Boolean get() = stage == Stage.SHOWN && round == rounds

    /** The row that pegs are being placed in. */
    val row: Pegs get() = if (stage == Stage.HIDING) code else guesses.last()

    /** How many of the [guesses] have been scored. */
    val marked: Int get() = if (stage == Stage.SHOWN) guesses.size else guesses.size - 1
}

/** Mastermind: one seat hides a code of colored pegs, which the other works out from what it is told of each guess. */
object Mastermind : Game<MastermindState> {
    val repeatsOption = RuleOption.Switch("mastermind.repeats", "A code can use a color more than once", default = true)
    val codesOption = RuleOption.Pick("mastermind.codes", "Codes for each player to crack", choices = listOf(1, 2, 3), default = 1)

    override val name = "Mastermind"
    override val players = 2..2
    override val options = listOf(codesOption, repeatsOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50)
    override val hasHands = true

    internal val colors = listOf(Dye.RED, Dye.YELLOW, Dye.GREEN, Dye.BLUE, Dye.WHITE, Dye.BLACK)

    internal val hide = Move.Say("Hide code")
    internal val guess = Move.Say("Guess")
    internal val next = Move.Say("Make a code")

    /** Those of a code are in row 0. Those of the first guess are in row 1. */
    internal fun hole(row: Int, hole: Int) = PileId("$row-${hole + 1}")

    internal fun key(row: Int) = PileId("key $row")

    internal fun tray(color: Dye) = PileId(color.word)

    override fun howToPlay(rules: Rules): List<Lesson> {
        val repeated = if (rules[repeatsOption]) "The same color can be in it more than once." else "No color can be in it more than once, but one can be in a guess."
        val turns = rules[codesOption].let { if (it == 1) "Then you switch." else "You take turns until each of you has had $it codes to crack." }

        return paragraphs(
            "One player hides a code of four colored pegs, and the other has $GUESSES guesses to crack it. $turns Whoever needs fewer guesses wins.",
            "To make a code, tap a color for each hole, from the left. Tap a peg to take it back, and the next color goes there. $repeated",
            "Guess the same way. Each guess is scored with little pegs: a black one for each peg of the right color in the right hole, and a white one for each of a right color in the wrong hole. Which is which, you have to work out.",
            "A code that is not cracked counts as ${GUESSES + 1} guesses.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long) = MastermindState(rules[repeatsOption], rules[codesOption] * players, seats(players).random(Random(seed)))

    override fun choices(state: MastermindState, seat: Seat): List<Choice<MastermindState>> = when {
        seat == state.placer -> state.placing()
        state.stage == Stage.SHOWN && seat == state.breaker -> listOf(next.then { state.switched() })
        else -> emptyList()
    }

    override fun waitingOn(state: MastermindState, able: Set<Seat>): Set<Seat> = if (state.stage == Stage.SCORING) setOf(state.breaker) else able

    override fun onward(state: MastermindState): MastermindState? = if (state.stage == Stage.SCORING) state.scored() else null

    override fun outcome(state: MastermindState): Outcome? = if (state.isOver) placedByLowest(players.last) { state.needed[it.index] } else null

    override val stats: Stats<MastermindState> = Stats(
        most("Best first guess") { seat -> guessed(seat)?.takeIf { before.guesses.size == 1 }?.let { before.code.key(it) }?.run { right + misplaced } },
        // Those that the score of an earlier one had ruled out
        count("Impossible guesses") { seat -> guessed(seat)?.let { guess -> before.guesses.dropLast(1).any { guess.key(it) != before.code.key(it) } } },
        count("Changes of mind") { seat -> this.seat == seat && before.placer == seat && before.stage == after.stage && before.row.zip(after.row).any { (was, now) -> was != null && was != now } },
        rounds = Rounds("code") { starts { it.stage == Stage.SHOWN } },
    )

    /** The guess of [seat]'s that has just been scored, if one has. */
    private fun Change<MastermindState>.guessed(seat: Seat): Pegs? = before.guesses.lastOrNull().takeIf { before.stage == Stage.SCORING && before.breaker == seat }

    override fun view(state: MastermindState, seat: Seat): TableView = state.run {
        val isSeen = stage == Stage.SHOWN || seat == maker
        val isFilling = seat == placer && null in row
        val secret = List(HOLES) { at -> pile(hole(0, at), "Code, hole ${at + 1}", cell(at + KEY, 0), if (isSeen) peg(code[at]) else listOf(null)) }

        val rows = (1..GUESSES).flatMap { row ->
            val pegs = guesses.getOrNull(row - 1) ?: none
            val marks = if (row <= marked) code.key(pegs).run { List(right) { Orb(Dye.BLACK) } + List(misplaced) { Orb(Dye.WHITE) } } else emptyList()

            List(HOLES) { at -> pile(hole(row, at), "Guess $row, hole ${at + 1}", cell(at + KEY, row), peg(pegs[at])) } +
                pile(key(row), "Score of guess $row", cell(0, row, columns = KEY), marks, PileLayout.SPREAD)
        }
        val tray = colors.mapIndexed { at, color -> pile(tray(color), color.word, cell(at, GUESSES + 1), peg(color)) }

        TableView(secret + rows + tray, said(seat), seats(2).map { Fact("Guesses", "${needed[it.index]}", setOf(it)) }, holdsTaps = !isFilling, ask = if (isFilling) "Pick a color for the next hole" else if (seat == placer) "Tap a peg to change it" else "")
    }

    private fun pile(id: PileId, label: String, place: PilePlace, pegs: List<Orb?>, layout: PileLayout = PileLayout.STACK) =
        PileView(id, label, layout, pegs, place, kind = PieceKind.PIN)

    /** In so many rows from the code, which is at the far end, and the guesses toward it. */
    private fun cell(column: Int, row: Int, columns: Int = 1) = PilePlace.Cell(column, if (row in 1..GUESSES) GUESSES + 1 - row else row, Shade.PEGHOLE, columns)

    private fun peg(color: Dye?) = listOfNotNull(color?.let(::Orb))

    private fun MastermindState.said(seat: Seat): Notice = when (stage) {
        Stage.HIDING -> if (seat == maker) Notice("Make a secret code") else Notice("is making a secret code", maker)
        Stage.GUESSING, Stage.SCORING -> Notice("has guess ${guesses.size} of $GUESSES", breaker)
        Stage.SHOWN -> if (isOver) result() else if (isCracked) Notice("cracks the code in ${guesses.size}!", breaker, Sound.CHEER) else Notice("didn't crack the code", breaker)
    }

    private fun MastermindState.result(): Notice {
        val (fewest, most) = needed.sorted()

        return if (fewest == most) Notice("It's a tie at $fewest") else Notice("needed fewer guesses, $fewest to $most", Seat(needed.indexOf(fewest)), Sound.CHEER)
    }

    /** A color goes to the first hole with none. Only once there is no such hole does its player say where. */
    private fun MastermindState.placing(): List<Choice<MastermindState>> {
        val at = guesses.size
        val next = row.indexOf(null)
        val open = colors.filter { repeats || stage == Stage.GUESSING || it !in code }
        val filled = row.indices.filter { row[it] != null }

        val placed = if (next >= 0) {
            open.map { color -> Move.Take(tray(color), hole(at, next)).then { _ -> with(next, color) } }
        } else {
            open.flatMap { color -> row.indices.filter { row[it] != color }.map { Move.Play(tray(color), listOf(0), hole(at, it)).then { _ -> with(it, color) } } }
        }
        val takenBack = filled.map { Move.Take(hole(at, it), tray(checkNotNull(row[it]))).then { _ -> with(it, null) } }
        val done = if (stage == Stage.HIDING) hide.then { copy(stage = Stage.GUESSING, guesses = listOf(none)) } else guess.then { copy(stage = Stage.SCORING) }

        return placed + takenBack + if (filled.size == HOLES) listOf(done) else emptyList()
    }

    private fun MastermindState.with(hole: Int, color: Dye?): MastermindState {
        val changed = row.mapIndexed { at, was -> if (at == hole) color else was }

        return if (stage == Stage.HIDING) copy(code = changed) else copy(guesses = guesses.dropLast(1) + listOf(changed))
    }

    private fun MastermindState.scored(): MastermindState {
        val isMissed = !isCracked && guesses.size == GUESSES
        val after = copy(needed = needed.mapIndexed { index, before -> if (index != breaker.index) before else if (isMissed) before + 2 else before + 1 })

        return if (isCracked || isMissed) after.copy(stage = Stage.SHOWN) else after.copy(stage = Stage.GUESSING, guesses = guesses + listOf(none))
    }

    private fun MastermindState.switched() = MastermindState(repeats, rounds, breaker, needed = needed, round = round + 1)
}
