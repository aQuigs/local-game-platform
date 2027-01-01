package com.sqftware.gamenight.games.wheeloffortune

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** What a turn has come to. */
enum class Phase {
    /** To spin, buy a vowel or solve. */
    DECIDING,
    SPINNING,

    /** A consonant, or in the bonus round any letter. */
    CALLING,

    /** A vowel. */
    BUYING,

    /** The letters that were called light up, and are turned one after another. */
    TURNING,
    SOLVING,

    /** Lost, unless its player uses their Free Spin. */
    LOSING,

    /** The puzzle is over, and everyone reads it. */
    OVER,

    /** So is the game, and its winner has been told. */
    DONE,
}

@Serializable
data class WheelState(
    /** Feeds each spin, and moves on with it. */
    val seed: Long,
    /** In the order they come up, with the one for the bonus round last. */
    val puzzles: List<Puzzle>,
    /** In the envelope of the bonus round. It is drawn apart from the spin, as any seat can see where the wheel stops. */
    val prize: Int,
    val number: Int,
    val turn: Seat,
    /** What each seat has kept from the puzzles that it solved, and has earned in this one. */
    val kept: List<Int>,
    val earned: List<Int> = kept.map { 0 },
    /** Who has solved one, in turn. */
    val solvers: List<Seat> = emptyList(),
    val starter: Seat = turn,
    val phase: Phase = Phase.DECIDING,
    val called: Set<Char> = emptySet(),
    /** Where on the board there is something to read, and where a letter is lit that is yet to be turned. */
    val shown: Set<Int> = puzzles[number].board.indicesOf { it != ' ' && !it.isLetter() },
    val lit: List<Int> = emptyList(),
    /** The wedge that the wheel is at, how many it last turned past, and how often it has been spun. */
    val stop: Int = 0,
    val turned: Int = 0,
    val spins: Int = 0,
    /** What was last tried in vain in the bonus round. */
    val missed: String = "",
    val notice: Notice,
    /** What each letter is worth that is called for the last spin. A game kept from when the wheel had other wedges has it only in what was said of that spin. */
    val spun: Int = notice.text.filter(Char::isDigit).toIntOrNull() ?: 0,
    /** Whether such a letter wins the Free Spin too. */
    val isForFreeSpin: Boolean = false,
    /** Who has the Free Spin, which is on the wheel until someone has won it, and never again. */
    val freeSpin: Seat? = null,
    val isFreeSpinWon: Boolean = false,
) {
    val puzzle: Puzzle get() = puzzles[number]
    val isBonus: Boolean get() = number == puzzles.lastIndex

    /** The letters of the puzzle that nobody can read yet. */
    val hidden: Set<Char> get() = puzzle.board.filterIndexed { at, letter -> letter != ' ' && at !in shown }.toSet()

    /** The puzzle as far as it can be read. */
    val line: String get() {
        val places = puzzle.board.indices.filter { puzzle.board[it] != ' ' }.iterator()

        return puzzle.text.map { letter -> if (letter == ' ' || places.next() in shown) letter else '_' }.joinToString("")
    }
}

private fun String.indicesOf(isIt: (Char) -> Boolean) = indices.filterTo(mutableSetOf()) { isIt(this[it]) }

/** Wheel of Fortune, as on US television, with its wheel of 1990: whoever solves a puzzle keeps what they earned in it, and the leader plays a bonus round. */
object WheelOfFortune : Stocked<WheelState> {
    val puzzlesOption = RuleOption.Pick("wheelOfFortune.puzzles", "Puzzles", choices = listOf(2, 3, 4, 6), default = 4)

    override val name = "Wheel of Fortune"
    override val overview = "Spin the wheel, call a letter, and solve the puzzle on the board. Watch out for Bankrupt."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = WheelState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(puzzlesOption)
    override val category = GameCategory.SHOWS
    override val inPlay get() = recorded
    override val wire = 285
    override val hasHands = false
    override val isPassedAround = true

    internal const val VOWELS = "AEIOU"
    internal const val VOWEL_PRICE = 250
    internal const val LEAST_WON = 1_000

    /** What is called for the leader in the bonus round, and how many consonants they add to it, besides a vowel. */
    internal const val GIVEN = "RSTLNE"
    private const val EXTRA = 3
    internal val TO_SOLVE = 30.seconds

    /** How often the wheel goes around at least. In more turns its pins pass too fast for it to be heard slowing down. */
    private const val TURNS = 1

    internal val wheel = PileId("wheel")
    internal val solving = PileId("solving")
    internal val spin = Move.Say("Spin", at = listOf(wheel))
    internal val buy = Move.Say("Buy a vowel")
    internal val pick = Move.Say("Pick a vowel")
    internal val toSolve = Move.Say("Solve")
    internal val neverMind = Move.Say("Never mind")
    internal val useFreeSpin = Move.Say("Use Free Spin")

    internal fun call(letter: Char) = Move.Say("$letter")

    /** Only what is missing from [line] is typed. */
    internal fun solve(line: String) = line.count { it == '_' }.let { Move.Write("Solve it", it, it, blanks = line) }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): WheelState {
        val random = Random(seed)
        val puzzles = Puzzle.all.drawn(rules[puzzlesOption], random, had) { it.text } + Puzzle.bonuses.drawn(1, random, had) { it.text }
        val first = seats(players).random(random)

        return WheelState(random.nextLong(), puzzles, PRIZES.random(random), number = 0, first, kept = List(players) { 0 }, notice = Notice("is up first", first))
    }

    override fun drew(dealt: WheelState) = dealt.puzzles.map { it.text }

    override fun choices(state: WheelState, seat: Seat): List<Choice<WheelState>> = with(state) {
        when {
            seat != turn -> emptyList()
            phase == Phase.DECIDING && isBonus -> listOf(spin.then { spinning() })
            phase == Phase.DECIDING -> listOfNotNull(
                toSolve.then { copy(phase = Phase.SOLVING) },
                (if (isFree) pick else buy).then { copy(phase = Phase.BUYING) }.takeIf { hidden.any(VOWELS::contains) && earned[turn.index] >= price },
                spin.then { spinning() }.takeUnless { isFree },
            )
            phase == Phase.CALLING || phase == Phase.BUYING -> callable().map { letter -> call(letter).then { if (isBonus) picking(letter) else calling(letter) } } + listOfNotNull(neverMind.then { copy(phase = Phase.DECIDING) }.takeIf { phase == Phase.BUYING })
            phase == Phase.SOLVING -> listOfNotNull(solve(line).then { solving(it.line) }, neverMind.then { copy(phase = Phase.DECIDING) }.takeUnless { isBonus })
            phase == Phase.LOSING -> listOf(
                endTurn.then { ended("${turn.named} keeps the Free Spin.") },
                useFreeSpin.then { copy(freeSpin = null, phase = Phase.DECIDING, notice = Notice("uses the Free Spin, and goes on", turn)) },
            )
            else -> emptyList()
        }
    }

    /** The spin that starts its next turn, while there are consonants to spin for. */
    override fun premoves(state: WheelState, seat: Seat): List<Premove> = if (seat == state.turn || state.isBonus || state.isFree) emptyList() else listOf(Premove(spin))

    override fun waitingOn(state: WheelState, able: Set<Seat>) = if (state.phase == Phase.SPINNING || state.phase == Phase.TURNING) setOf(state.turn) else able

    override fun onward(state: WheelState): WheelState? = with(state) {
        when (phase) {
            Phase.SPINNING -> landed()
            Phase.TURNING -> copy(shown = shown + lit.first(), lit = lit.drop(1)).turning()
            Phase.OVER -> if (isBonus) copy(phase = Phase.DONE, notice = ending(this).lastWord()) else nextRound()
            else -> null
        }
    }

    override fun pause(state: WheelState) = when (state.phase) {
        // It takes this long to come to rest, and nobody is told what it comes to before that
        Phase.SPINNING -> 4.seconds
        Phase.OVER -> 5.seconds
        else -> 700.milliseconds
    }

    override fun isStudied(state: WheelState) = state.isBonus

    override fun timer(state: WheelState) = TO_SOLVE.takeIf { state.isBonus && state.phase == Phase.SOLVING }

    override fun timeUp(state: WheelState) = state.over("The prize was ${state.prize.dollars}.", Sound.TIME_UP)

    override fun outcome(state: WheelState) = ending(state).takeIf { state.phase == Phase.DONE }

    override fun takings(state: WheelState) = Takings(state.kept)

    override val stats: Stats<WheelState> = Stats(
        count("Puzzles solved") { seat -> hasSolved && before.turn == seat },
        sum("Letters found") { seat -> found(seat) },
        count("Letters missed") { seat -> found(seat) == 0 },
        count("Wrong solutions") { seat -> moveOf(seat) is Move.Write && !hasSolved },
        count("Bankrupts") { seat -> isBankrupt && before.turn == seat },
        sum("Bankrupt loss", Measure.DOLLARS) { seat -> if (isBankrupt) before.earned[seat.index] - after.earned[seat.index] else 0 },
        rounds = Rounds("puzzle", label = "Money after each puzzle", measure = Measure.DOLLARS, points = { state -> state.kept.withIndex().associate { (seat, sum) -> setOf(Seat(seat)) to sum } }) { starts { it.phase == Phase.OVER } },
    )

    private val Change<WheelState>.hasSolved get() = after.solvers.size > before.solvers.size

    private val Change<WheelState>.isBankrupt get() = before.phase == Phase.SPINNING && before.wedges[before.stop].words == BANKRUPT

    /** How often the letter that [seat] calls with this is in the puzzle, if it does. In the bonus round most are given. */
    private fun Change<WheelState>.found(seat: Seat): Int? =
        (after.called - before.called).singleOrNull()?.takeIf { this.seat == seat && !before.isBonus }?.let { letter -> before.puzzle.board.count { it == letter } }

    override fun view(state: WheelState, seat: Seat): TableView = state.view(seat)

    private fun ending(state: WheelState): Outcome = placedByHighest(state.kept.size) { state.kept[it.index] }

    /** Whether only vowels are left, so that nobody spins and none is paid for. */
    private val WheelState.isFree get() = hidden.all(VOWELS::contains)

    private val WheelState.price get() = if (isFree) 0 else VOWEL_PRICE

    private val WheelState.next get() = Seat((turn.index + 1) % kept.size)

    /** How many consonants, and whether a vowel, there are still to pick in the bonus round. */
    internal val WheelState.toPick: Pair<Int, Int>
        get() = (called - GIVEN.toSet()).partition { it !in VOWELS }.let { (consonants, vowels) -> EXTRA - consonants.size to 1 - vowels.size }

    private fun WheelState.callable(): List<Char> {
        val (consonants, vowels) = if (isBonus) toPick else if (phase == Phase.BUYING) 0 to 1 else 1 to 0

        return (Move.Write.LETTERS - called).filter { (if (it in VOWELS) vowels else consonants) > 0 }
    }

    private fun WheelState.spinning(): WheelState {
        val random = Random(seed)
        val wedges = wedges.size
        val to = random.nextInt(wedges)

        return copy(seed = random.nextLong(), phase = Phase.SPINNING, stop = to, turned = TURNS * wedges + (stop - to).mod(wedges), spins = spins + 1, notice = Notice("spins the wheel…", turn))
    }

    private fun WheelState.landed(): WheelState {
        val wedge = wedges[stop]
        val sum = wedge.sum

        return when {
            isBonus -> copy(called = GIVEN.toSet()).told().turning(GIVEN)
            sum != null -> copy(
                phase = Phase.CALLING,
                spun = sum,
                isForFreeSpin = wedge.isFreeSpin,
                notice = Notice("spins ${sum.dollars}${if (wedge.isFreeSpin) " with the Free Spin on it." else ". Call a consonant."}", turn),
            )
            wedge.words == BANKRUPT -> copy(earned = earned.with(turn, 0)).passed("${turn.named} is bankrupt.", Sound.BUST)
            else -> passed("${turn.named} loses a turn.")
        }
    }

    private fun WheelState.calling(letter: Char): WheelState {
        val count = puzzle.board.count { it == letter }
        val isBought = letter in VOWELS
        val paid = if (isBought) -price else spun * count
        val now = copy(called = called + letter, earned = earned.with(turn, earned[turn.index] + paid))
        if (count == 0) return now.passed("${turn.named} calls $letter. There is none.")

        val isWon = !isBought && isForFreeSpin
        val told = (if (count == 1) "There is one" else "There are $count") + (if (isBought) "" else ", for ${paid.dollars}") + if (isWon) " and the Free Spin" else ""

        return now.copy(freeSpin = if (isWon) turn else freeSpin, isFreeSpinWon = isFreeSpinWon || isWon, notice = Notice("calls $letter. $told.", turn)).turning("$letter")
    }

    /** Turned together with the rest, once they are all picked. */
    private fun WheelState.picking(letter: Char): WheelState {
        val now = copy(called = called + letter).told()

        return if (now.toPick == 0 to 0) now.turning((now.called - GIVEN.toSet()).joinToString("")) else now
    }

    private fun WheelState.told() = copy(notice = Notice("has ${called.joinToString()}", turn))

    /** Has all of [letters] that are on the board turned. */
    private fun WheelState.turning(letters: String) = copy(phase = Phase.TURNING, lit = puzzle.board.indicesOf(letters::contains).sortedBy { puzzle.board[it] }).turning()

    /** Once those that are lit have been, whoever called the last of all has solved it. */
    private fun WheelState.turning(): WheelState = when {
        lit.isNotEmpty() -> this
        hidden.isEmpty() -> solved()
        !isBonus -> copy(phase = Phase.DECIDING)
        toPick == 0 to 0 -> copy(phase = Phase.SOLVING, notice = Notice("has ${TO_SOLVE.inWholeSeconds} seconds to solve it", turn))
        else -> copy(phase = Phase.CALLING)
    }

    private fun WheelState.solving(line: String): WheelState = when {
        line == puzzle.text -> solved()
        isBonus -> copy(missed = line, notice = Notice("It isn't $line.", sound = Sound.BUST))
        // All on one line of a small phone, with room for who is up
        else -> passed(if (line.length > 30) "${turn.named} is wrong." else "It isn't $line.")
    }

    private fun WheelState.solved(): WheelState {
        val won = if (isBonus) prize else maxOf(earned[turn.index], LEAST_WON)

        return copy(kept = kept.with(turn, kept[turn.index] + won), solvers = solvers + turn).over("${turn.named} solves it, and wins ${won.dollars}!", Sound.CHEER)
    }

    private fun WheelState.over(said: String, sound: Sound) = copy(phase = Phase.OVER, shown = puzzle.board.indicesOf { it != ' ' }, lit = emptyList(), notice = Notice(said, sound = sound))

    /** The turn is over, as was [said], but for whoever has the Free Spin only if they don't use it. */
    private fun WheelState.passed(said: String, sound: Sound? = null) =
        if (turn == freeSpin) copy(phase = Phase.LOSING, notice = Notice("$said Free Spin?", sound = sound)) else ended(said, sound)

    private fun WheelState.ended(said: String, sound: Sound? = null) = copy(turn = next, phase = Phase.DECIDING, notice = Notice("$said ${next.named} is up.", sound = sound))

    /** The next puzzle, which is started by the seat after the one that started this, or the bonus round for whoever leads, if they are tied for that the one of them who solved one last. */
    private fun WheelState.nextRound(): WheelState {
        val isLast = number + 1 == puzzles.lastIndex
        val leaders = ending(this).places.first()
        val (up, said) = when {
            !isLast -> Seat((starter.index + 1) % kept.size) to "starts the next round"
            leaders.size > 1 -> solvers.last(leaders::contains) to "wins the tie by solving last, and plays the bonus round"
            else -> leaders.single() to "plays the bonus round"
        }

        return WheelState(seed, puzzles, prize, number + 1, up, kept, solvers = solvers, stop = stop, spins = spins, notice = Notice(said, up), freeSpin = freeSpin, isFreeSpinWon = isFreeSpinWon)
    }
}
