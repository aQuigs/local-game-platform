package com.sqftware.gamenight.games.jeopardy

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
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
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.isAnswer
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** What a clue has come to. */
enum class Phase {
    /** For one to be picked. */
    PICKING,

    /** For whoever is to answer it to say how much it is for, before they see it. */
    WAGERING,

    /** For everyone to read it. */
    READING,
    BUZZING,
    ANSWERING,

    /** For the answers to the last clue to be shown, one after another. */
    OPENING,

    /** For everyone to see what was right, and to say if an answer was that the app took for wrong. */
    SHOWN,

    /** The game is over, and its winner has been told. */
    DONE,
}

/** What [seat] answered, which is nothing if its time ran out, for a [stake] that it won or lost. */
@Serializable
data class Reply(val seat: Seat, val said: String, val stake: Int, val isRight: Boolean) {
    val worth: Int get() = if (isRight) stake else -stake
}

@Serializable
data class JeopardyState(
    /** The categories of each round, and which of its clues are Daily Doubles. */
    val boards: List<List<Category>>,
    val doubles: List<Set<Int>>,
    val last: Category,
    /** Who picked the clue at hand, or is to. */
    val picker: Seat,
    /** What each seat had before that clue. */
    val before: List<Int>,
    /** Counted from 0, with the last clue for the one after all [boards]. */
    val round: Int = 0,
    val gone: Set<Int> = emptySet(),
    /** The clue at hand: those of each category follow one another. */
    val at: Int = 0,
    val phase: Phase = Phase.PICKING,
    /** Those who have yet to wager, or to answer. */
    val asked: Set<Seat> = emptySet(),
    val wagers: Map<Seat, Int> = emptyMap(),
    /** Who has just named a wager that they can't make. */
    val refused: Set<Seat> = emptySet(),
    /** What was answered to the last clue and is yet to be shown. */
    val sealed: Map<Seat, String> = emptyMap(),
    /** Whose of those everyone reads now, before they hear whether it is right. */
    val read: Seat? = null,
    val replies: List<Reply> = emptyList(),
    /** Whether everyone has had time to say that an answer was right, so that a quick tap does not cost them it. */
    val isSettled: Boolean = false,
    val notice: Notice,
) {
    val isLast: Boolean get() = round == boards.size
    val isDailyDouble: Boolean get() = !isLast && at in doubles[round]
    val category: Category get() = if (isLast) last else boards[round][at / Category.DEEP]
    val clue: Clue get() = category.clues[if (isLast) 0 else at % Category.DEEP]

    /** Those who play for the last clue, whoever has the least first. */
    val finalists: List<Seat> get() = seats(before.size).filter { before[it.index] > 0 }.sortedBy { before[it.index] }

    /** The replies that count: once one is right there would have been no more, but to the last clue everyone's does. */
    val counted: List<Reply> by lazy { replies.indexOfFirst { it.isRight }.let { right -> if (isLast || right < 0) replies else replies.take(right + 1) } }

    /** Those of them that the app took for wrong. */
    val disputed: List<Reply> get() = counted.filterNot { it.isRight }

    /** Who picks the next clue. */
    val next: Seat get() = counted.lastOrNull()?.takeIf { it.isRight }?.seat ?: picker

    /** What each seat has, with the clue at hand. */
    val scores: List<Int> by lazy { before.mapIndexed { seat, sum -> sum + counted.filter { it.seat.index == seat }.sumOf { it.worth } } }

    fun valueOf(clue: Int): Int = (clue % Category.DEEP + 1) * LOWEST * (round + 1)
}

/** What the first clue of a category is for, in the first round. */
private const val LOWEST = 200

/** Jeopardy!, as on US television, but that answers are typed, need not be put as questions, and can be overruled by the others. */
object Jeopardy : Stocked<JeopardyState> {
    val roundsOption = RuleOption.Pick("jeopardy.rounds", "Game", choices = listOf(1, 2), default = 2, words = mapOf(1 to "Short", 2 to "Full"))

    override val name = "Jeopardy!"
    override val overview = "The clue is the answer, and you reply with the question. Pick a category, buzz in first, and bet big on a Daily Double."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = JeopardyState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(roundsOption)
    override val category = GameCategory.SHOWS
    override val inPlay get() = recorded
    override val wire = 65
    override val hasHands = false
    override val takesTurns = false

    private const val CATEGORIES = 6

    /** How many Daily Doubles there are in each round. */
    private val DOUBLES = listOf(1, 2)
    private const val LEAST_WAGER = 5

    /** Every clue of a round. */
    internal val clues = 0 until CATEGORIES * Category.DEEP

    private val TO_BUZZ = 6.seconds
    private val TO_ANSWER = 20.seconds
    private val TO_ANSWER_ALONE = 30.seconds
    private val TO_ANSWER_LAST = 40.seconds
    private val TO_OVERRULE = 4.seconds

    /** How fast the slowest reader is given time for. */
    private const val LETTERS_A_SECOND = 18

    internal const val DIGITS = "1234567890"
    private const val LONGEST = 40

    internal val screen = PileId("clue")
    internal val buzz = Move.Say("Buzz in", at = listOf(screen))
    internal val answer = Move.Write("Answer", 1, LONGEST, spaced = true, signs = DIGITS)
    internal val nextClue = Move.Say("Next clue")
    internal val finish = Move.Say("Finish")

    internal fun price(clue: Int) = PileId("price$clue")
    internal fun said(seat: Seat) = PileId("said${seat.index}")
    internal fun pick(clue: Int) = Move.Flip(price(clue), price(clue), word = "Pick it")

    /** Says that what [seat] answered was right, with a button too where that [isOnly] one, for which there is always room. */
    internal fun overrule(seat: Seat, isOnly: Boolean = true) = if (isOnly) Move.Say("${seat.named} was right", at = listOf(said(seat))) else Move.Flip(said(seat), said(seat))

    internal fun wager(most: Int) = Move.Write("Wager", 1, "$most".length, signs = DIGITS, letters = false)
    internal fun wagerAll(most: Int) = Move.Say("Wager ${most.dollars}")

    override fun howToPlay(rules: Rules): List<Lesson> {
        val isShort = rules[roundsOption] == 1
        val rounds = if (isShort) "There's one round of $CATEGORIES categories" else "There are two rounds of $CATEGORIES categories"
        val doubles = if (isShort) "One clue is a Daily Double" else "One clue in the first round and two in the second are Daily Doubles"

        return listOf(
            Lesson("Know the answer, and be the first to buzz in. $rounds, with ${Category.DEEP} clues in each. The harder a clue is, the more it's worth${if (isShort) "" else ", and in the second round twice as much. Whoever has the least money picks first there"}."),
            Lesson(
                "On your turn, pick a clue by its category and what it's worth. Everyone gets time to read it. Then the light under it comes on, and the first to buzz in has ${TO_ANSWER.inWholeSeconds} seconds to type an answer.",
                title = "A clue",
                shows = aClue(),
            ),
            Lesson("If you're right, you win what the clue is worth, and pick the next one. If you're wrong or too slow, you lose as much, and the others can buzz in."),
            Lesson("$doubles. Only the player who finds one plays it. Before you see the clue, wager up to what you have, or up to what the round's hardest clues are worth if that's more.", title = "Daily Doubles"),
            Lesson(
                "This is one clue for everyone who has more than $0. You see its category, and have ${TO_ANSWER_LAST.inWholeSeconds} seconds to wager up to all you have. Then you see the clue, and have as long to type an answer. " +
                    "Nobody sees a wager or an answer until they're all in. After that, the most money wins.",
                title = "Final Jeopardy",
            ),
            Lesson("You don't have to answer with a question, and a small slip in spelling is fine. If the app took a right answer for wrong, anyone but the player who gave it can tap it once the clue is over. Then it counts as right.", title = "Answers"),
        )
    }

    private fun aClue(): Illustration {
        val seat = Seat(0)
        // Of clues that count as known to whoever has read How to play
        val board = start(players.first, Rules.DEFAULT, inPlay.seed, had = emptyList()).copy(picker = seat)
        val read = board.picked(clues.first { it !in board.doubles.first() })
        val lit = checkNotNull(onward(read))
        val right = lit.answering(setOf(seat), lit.notice).judged(seat, lit.clue.answers.first())

        fun shown(state: JeopardyState, caption: String) = Scene(TableView(view(state, seat).piles, board = PrintedBoard.STUDIO), caption)

        return Illustration(
            listOf(shown(board, "1. Pick a clue"), shown(read, "2. Read it"), shown(lit, "3. Buzz in"), shown(right, "4. Answer it")),
            "Someone picks a clue from the board. Everyone reads it. Once the light under it is on, the first to buzz in answers, and a right answer wins what the clue is worth.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): JeopardyState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return JeopardyState(
            boards = Category.all.drawn(rules[roundsOption] * CATEGORIES, random, had) { it.title }.chunked(CATEGORIES),
            // Never the first clue of a category, nor two in one
            doubles = DOUBLES.take(rules[roundsOption]).map { many -> (0 until CATEGORIES).shuffled(random).take(many).map { it * Category.DEEP + random.nextInt(1, Category.DEEP) }.toSet() },
            last = Category.lasts.drawn(1, random, had) { it.clues.single().text }.single(),
            picker = first,
            before = List(players) { 0 },
            notice = Notice("picks the first clue", first),
        )
    }

    override fun drew(dealt: JeopardyState) = dealt.boards.flatten().map { it.title } + dealt.last.clues.single().text

    override fun choices(state: JeopardyState, seat: Seat): List<Choice<JeopardyState>> = with(state) {
        when (phase) {
            Phase.PICKING if seat == picker -> (clues - gone).map { clue -> pick(clue).then { picked(clue) } }
            Phase.WAGERING if seat in asked -> range(seat).last.let { most -> listOf(wager(most).then { wagered(seat, it.text.toInt()) }, wagerAll(most).then { wagered(seat, most) }) }
            Phase.BUZZING if replies.none { it.seat == seat } -> listOf(buzz.then(prompt = at to replies.size) { answering(setOf(seat), Notice("buzzes in", seat, Sound.KNOCK)) })
            Phase.ANSWERING if seat in asked -> listOf(answer.then { if (isLast) sealing(seat, it.text) else judged(seat, it.text) })
            // Going on comes first, for it not to take the place of a button that was there before
            Phase.SHOWN -> listOfNotNull((if (isLast) finish else nextClue).then { onToNext() }.takeIf { isSettled }) +
                disputed.filter { it.seat != seat }.let { others -> others.map { reply -> overrule(reply.seat, isOnly = others.size == 1).then { overruled(reply, by = seat) } } }
            else -> emptyList()
        }
    }

    override fun isStudied(state: JeopardyState) = true

    override fun isContested(state: JeopardyState) = state.phase == Phase.BUZZING

    override fun onward(state: JeopardyState): JeopardyState? = with(state) {
        when (phase) {
            Phase.READING if isLast -> answering(finalists.toSet(), Notice("You have ${TO_ANSWER_LAST.inWholeSeconds} seconds."))
            Phase.READING -> copy(phase = Phase.BUZZING, notice = Notice("Who knows it?"))
            Phase.OPENING -> opening()
            Phase.SHOWN if disputed.isEmpty() -> onToNext()
            else -> null
        }
    }

    override fun pause(state: JeopardyState) = when (state.phase) {
        Phase.READING -> 1.5.seconds + 1.seconds * state.clue.text.length / LETTERS_A_SECOND
        Phase.SHOWN -> TO_OVERRULE
        else -> 3.seconds
    }

    override fun timer(state: JeopardyState) = when (state.phase) {
        Phase.BUZZING -> TO_BUZZ
        Phase.WAGERING -> TO_ANSWER_LAST.takeIf { state.isLast }
        Phase.SHOWN -> TO_OVERRULE.takeIf { !state.isSettled && state.disputed.isNotEmpty() }
        Phase.ANSWERING -> if (state.isLast) TO_ANSWER_LAST else if (state.isDailyDouble) TO_ANSWER_ALONE else TO_ANSWER
        else -> null
    }

    override fun timeUp(state: JeopardyState): JeopardyState = with(state) {
        when {
            phase == Phase.BUZZING -> copy(phase = Phase.SHOWN, notice = Notice(if (replies.isEmpty()) "Nobody buzzes in." else "Nobody else buzzes in.", sound = Sound.TIME_UP))
            phase == Phase.SHOWN -> copy(isSettled = true)
            phase == Phase.WAGERING -> asked.fold(this) { now, seat -> now.wagered(seat, sum = 0) }
            isLast -> copy(phase = Phase.OPENING, asked = emptySet(), notice = Notice("Time's up!", sound = Sound.TIME_UP))
            else -> judged(asked.single(), said = "")
        }
    }

    override fun outcome(state: JeopardyState): Outcome? = if (state.phase == Phase.DONE) ending(state) else null

    override fun takings(state: JeopardyState) = Takings(state.scores.map { it.coerceAtLeast(0) })

    override val stats: Stats<JeopardyState> = Stats(
        sum("Right answers") { seat -> replies(seat).count { it.isRight } },
        sum("Wrong answers") { seat -> replies(seat).count { !it.isRight } },
        count("Daily Doubles") { seat -> this.seat == seat && before.phase == Phase.PICKING && after.phase == Phase.WAGERING },
        most("Biggest wager", Measure.DOLLARS) { seat -> after.wagers[seat] },
        fewest("Lowest point", Measure.DOLLARS) { seat -> if (isClueOver) after.scores[seat.index] else null },
        rounds = Rounds("clue", label = "Money after each clue", measure = Measure.DOLLARS, points = { state -> state.scores.withIndex().associate { (seat, sum) -> setOf(Seat(seat)) to sum } }) { isClueOver },
    )

    private val Change<JeopardyState>.isClueOver get() = before.phase == Phase.SHOWN && after.phase != Phase.SHOWN

    /** The answers of [seat] that count, once nobody can overrule them anymore. */
    private fun Change<JeopardyState>.replies(seat: Seat) = if (isClueOver) before.counted.filter { it.seat == seat } else emptyList()

    override fun view(state: JeopardyState, seat: Seat): TableView = state.view(seat)

    private fun ending(state: JeopardyState) = placedByHighest(state.scores.size) { state.scores[it.index] }

    /** What [seat] may wager, which tells no more than what it has. */
    internal fun JeopardyState.range(seat: Seat): IntRange = if (isLast) 0..before[seat.index] else LEAST_WAGER..maxOf(before[seat.index], valueOf(clues.last))

    private fun JeopardyState.picked(clue: Int): JeopardyState {
        val now = copy(at = clue)

        return if (now.isDailyDouble) now.copy(phase = Phase.WAGERING, asked = setOf(picker), notice = Notice("finds a Daily Double!", picker, Sound.CHEER)) else now.reading()
    }

    private fun JeopardyState.reading() = copy(phase = Phase.READING, notice = Notice("Read the clue."))

    private fun JeopardyState.wagered(seat: Seat, sum: Int): JeopardyState {
        if (sum !in range(seat)) return copy(refused = refused + seat)

        val now = copy(wagers = wagers + (seat to sum), asked = asked - seat)

        return if (now.asked.isNotEmpty()) now else if (isLast) now.reading() else now.answering(setOf(seat), Notice("plays for ${sum.dollars}", seat))
    }

    private fun JeopardyState.answering(whom: Set<Seat>, notice: Notice) = copy(phase = Phase.ANSWERING, asked = whom, notice = notice)

    /** With what [seat] has [said], if anything, judged and told. */
    private fun JeopardyState.replied(seat: Seat, said: String): JeopardyState {
        val stake = wagers[seat] ?: valueOf(at)
        val isRight = isAnswer(said, clue.answers)
        val told = if (isRight) "is right, for ${stake.dollars}!" else "${if (said.isEmpty()) "has no answer" else "is wrong"}, and loses ${stake.dollars}"

        return copy(asked = emptySet(), replies = replies + Reply(seat, said, stake, isRight), notice = Notice(told, seat, if (isRight) Sound.CHEER else Sound.BUST))
    }

    private fun JeopardyState.judged(seat: Seat, said: String): JeopardyState = replied(seat, said).run {
        copy(phase = if (replies.last().isRight || isDailyDouble || replies.size == before.size) Phase.SHOWN else Phase.BUZZING)
    }

    private fun JeopardyState.sealing(seat: Seat, said: String): JeopardyState {
        val now = copy(sealed = sealed + (seat to said), asked = asked - seat)

        return if (now.asked.isEmpty()) now.copy(phase = Phase.OPENING, notice = Notice("The answers are in.")) else now
    }

    private fun JeopardyState.opening(): JeopardyState {
        val seat = finalists.getOrNull(replies.size) ?: return copy(phase = Phase.SHOWN, notice = Notice("That's everyone's answer."))
        val said = sealed[seat].orEmpty()

        return if (said.isEmpty() || seat == read) replied(seat, said) else copy(read = seat, notice = Notice("says “$said”", seat))
    }

    private fun JeopardyState.overruled(reply: Reply, by: Seat) =
        copy(replies = replies.map { if (it == reply) it.copy(isRight = true) else it }, notice = Notice("${by.named} says that ${reply.seat.named} is right!", sound = Sound.CHEER))

    /** The next clue to pick, or what there is after the last of them. */
    private fun JeopardyState.onToNext(): JeopardyState {
        val now = JeopardyState(boards, doubles, last, next, scores, round, gone + at, notice = Notice("picks the next clue", next))

        return when {
            now.gone.size < clues.count() -> now
            round < boards.lastIndex -> seats(before.size).filter { scores[it.index] == scores.min() }.let { least ->
                now.copy(picker = least.first(), round = round + 1, gone = emptySet(), notice = Notice("${if (least.size > 1) "is tied for" else "has"} the least, and picks first in the second round", least.first()))
            }
            isLast || now.finalists.isEmpty() -> copy(phase = Phase.DONE, notice = ending(this).lastWord())
            else -> now.copy(round = round + 1, phase = Phase.WAGERING, asked = now.finalists.toSet(), notice = Notice("Final Jeopardy! How much do you wager?", sound = Sound.CHEER))
        }
    }
}
