package com.sqftware.gamenight.games.wheeloffortune

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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

    /** The puzzle is over, and everyone reads it. */
    OVER,

    /** So is the game, and its winner has been told. */
    DONE,
}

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

/** Wheel of Fortune, as on US television: whoever solves a puzzle keeps what they earned in it, and the leader plays a bonus round. */
object WheelOfFortune : Stocked<WheelState> {
    val puzzlesOption = RuleOption.Pick("wheelOfFortune.puzzles", "Puzzles", choices = listOf(2, 3, 4, 6), default = 4)

    override val name = "Wheel of Fortune"
    override val players = 2..6
    override val options = listOf(puzzlesOption)
    override val category = GameCategory.SHOWS
    override val inPlay = MidGame(90, deal = 3)
    override val wire = 62
    override val hasHands = false
    override val isPassedAround = true

    internal const val VOWELS = "AEIOU"
    private const val VOWEL_PRICE = 250
    private const val LEAST_WON = 1_000

    /** What is called for the leader in the bonus round, and how many consonants they add to it, besides a vowel. */
    private const val GIVEN = "RSTLNE"
    private const val EXTRA = 3
    private val TO_SOLVE = 30.seconds

    /** How often the wheel goes around at least. In more turns its pins pass too fast for it to be heard slowing down. */
    private const val TURNS = 1

    internal val wheel = PileId("wheel")
    internal val spin = Move.Say("Spin", at = listOf(wheel))
    internal val buy = Move.Say("Buy a vowel")
    internal val pick = Move.Say("Pick a vowel")
    internal val toSolve = Move.Say("Solve")
    internal val neverMind = Move.Say("Never mind")

    internal fun call(letter: Char) = Move.Say("$letter")

    /** Only what is missing from [line] is typed. */
    internal fun solve(line: String) = line.count { it == '_' }.let { Move.Write("Solve it", it, it, blanks = line) }

    override fun howToPlay(rules: Rules) = paragraphs(
        "Solve the puzzle on the board. You're told only what it's about and how long each word is. There are ${rules[puzzlesOption]} puzzles, each a round of its own, and then a bonus round.",
        "On your turn, spin the wheel and call a consonant. You earn what you spun for each time it's in the puzzle, and go again. If it isn't there, your turn is over.",
        "You can buy a vowel for ${VOWEL_PRICE.dollars} of what you've earned in this round. Once only vowels are left, they're free.",
        "Bankrupt takes everything you've earned in this round, and your turn. Lose a Turn takes only your turn.",
        "Think you know it? Solve it on your turn, by typing the letters that are missing. You keep what you've earned in this round, ${LEAST_WON.dollars} at the least, and nobody else does. If you're wrong, your turn is over.",
        "After the last puzzle, whoever has the most plays the bonus round, or of those who tie, whoever solved a puzzle last. They spin for a prize that nobody sees, and get the letters ${GIVEN.toList().joinToString()}. They pick 3 more consonants and a vowel, and have ${TO_SOLVE.inWholeSeconds} seconds to solve it, with as many tries as they like.",
        "The most money wins.",
    )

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
                spin.then { spinning() }.takeUnless { isFree },
                (if (isFree) pick else buy).then { copy(phase = Phase.BUYING) }.takeIf { hidden.any(VOWELS::contains) && earned[turn.index] >= price },
                toSolve.then { copy(phase = Phase.SOLVING) },
            )
            phase == Phase.CALLING || phase == Phase.BUYING -> callable().map { letter -> call(letter).then { if (isBonus) picking(letter) else calling(letter) } } + listOfNotNull(neverMind.then { copy(phase = Phase.DECIDING) }.takeIf { phase == Phase.BUYING })
            phase == Phase.SOLVING -> listOfNotNull(solve(line).then { solving(it.line) }, neverMind.then { copy(phase = Phase.DECIDING) }.takeUnless { isBonus })
            else -> emptyList()
        }
    }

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

    private fun WheelState.landed(): WheelState = when (wedges[stop].words) {
        BANKRUPT -> copy(earned = earned.with(turn, 0)).passed("is bankrupt.", Sound.BUST)
        LOSE_A_TURN -> passed("loses a turn.")
        else -> if (isBonus) copy(called = GIVEN.toSet()).told().turning(GIVEN) else copy(phase = Phase.CALLING, notice = Notice("spins ${spun.dollars}. Call a consonant.", turn))
    }

    private fun WheelState.calling(letter: Char): WheelState {
        val count = puzzle.board.count { it == letter }
        val isBought = letter in VOWELS
        val paid = if (isBought) -price else spun * count
        val now = copy(called = called + letter, earned = earned.with(turn, earned[turn.index] + paid))
        val told = if (count == 1) "There is one" else "There are $count"

        return if (count == 0) now.passed("calls $letter. There is none.") else now.copy(notice = Notice("calls $letter. $told${if (isBought) "." else ", for ${paid.dollars}."}", turn)).turning("$letter")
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
        else -> passed("is wrong.").run { if (line.length > 30) this else copy(notice = Notice("It isn't $line. ${turn.named} is up.")) }
    }

    private fun WheelState.solved(): WheelState {
        val won = if (isBonus) prize else maxOf(earned[turn.index], LEAST_WON)

        return copy(kept = kept.with(turn, kept[turn.index] + won), solvers = solvers + turn).over("${turn.named} solves it, and wins ${won.dollars}!", Sound.CHEER)
    }

    private fun WheelState.over(said: String, sound: Sound) = copy(phase = Phase.OVER, shown = puzzle.board.indicesOf { it != ' ' }, lit = emptyList(), notice = Notice(said, sound = sound))

    private fun WheelState.passed(said: String, sound: Sound? = null) = copy(turn = next, phase = Phase.DECIDING, notice = Notice("${turn.named} $said ${next.named} is up.", sound = sound))

    /** The next puzzle, which is started by the seat after the one that started this, or the bonus round for whoever leads, if they are tied for that the one of them who solved one last. */
    private fun WheelState.nextRound(): WheelState {
        val isLast = number + 1 == puzzles.lastIndex
        val leaders = ending(this).places.first()
        val (up, said) = when {
            !isLast -> Seat((starter.index + 1) % kept.size) to "starts the next round"
            leaders.size > 1 -> solvers.last(leaders::contains) to "wins the tie by solving last, and plays the bonus round"
            else -> leaders.single() to "plays the bonus round"
        }

        return WheelState(seed, puzzles, prize, number + 1, up, kept, solvers = solvers, stop = stop, spins = spins, notice = Notice(said, up))
    }
}
