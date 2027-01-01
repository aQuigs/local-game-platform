package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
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
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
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

enum class Phase {
    /** For everyone to read a question, and the first who knows it to buzz in. */
    BUZZING,
    ANSWERING,

    /** For everyone else to pick one of three answers. */
    PICKING,

    /** For everyone to see what was right, and to say if what was typed was too. */
    TOLD,

    /** For whoever's turn it is to spin, or to pass their spins on. */
    READY,

    /** For them to say who gets those spins, where several others have the most money. */
    PASSING,

    /** For them to stop the board. */
    RUNNING,

    /** For everyone to see what they got, or for them to pick where the light goes. */
    LANDED,

    /** The game is over, and its winner has been told. */
    DONE,
}

/** What a player has: cash and prizes worth so much [money], and spins, those they [earned] and those [passed] to them. */
@Serializable
data class Contestant(val money: Int = 0, val earned: Int = 0, val passed: Int = 0, val whammies: Int = 0) {
    val spins: Int get() = earned + passed
    val isOut: Boolean get() = whammies == PressYourLuck.MOST_WHAMMIES
}

@Serializable
data class LuckState(
    val questions: List<Question>,
    /** Feeds every spin, and the order of the answers. */
    val seed: Long,
    val contestants: List<Contestant>,
    /** Counted from 0, as the questions of both rounds. */
    val round: Int = 0,
    val at: Int = 0,
    val phase: Phase = Phase.BUZZING,
    val buzzer: Seat? = null,
    /** What they typed, which is nothing if their time ran out, and whether others said that it was right though the app did not. */
    val said: String = "",
    val isAccepted: Boolean = false,
    /** The three answers, and who picked which. */
    val answers: List<String> = emptyList(),
    val picks: Map<Seat, Int> = emptyMap(),
    /** Who goes in which order this round, and whose turn it is. */
    val line: List<Seat> = emptyList(),
    val turn: Seat? = null,
    val board: SlideBoard,
    /** What is yet to come up on the board in place of prizes that are won. */
    val spare: List<Slide>,
    val spun: Int = 0,
    /** Where the light has come to, and what a Whammy there took. */
    val landed: Int? = null,
    val taken: Int? = null,
    val notice: Notice,
) {
    val question: Question get() = questions[at]
    val perRound: Int get() = questions.size / Slide.boards.size
    val seats: List<Seat> get() = seats(contestants.size)

    /** Those who a fourth Whammy has not put out of the game. */
    val stillIn: List<Seat> get() = seats.filterNot { this[it].isOut }

    /** Those who have yet to pick an answer. */
    val awaited: Set<Seat> get() = if (phase == Phase.PICKING) stillIn.toSet() - setOfNotNull(buzzer) - picks.keys else emptySet()

    /** Whether what was typed is none of the answers that the app knows, for the others to say if it is right all the same. */
    val isDisputed: Boolean get() = phase == Phase.TOLD && !isAccepted && said in answers && question.known(said) == null

    val slide: Slide? get() = landed?.let { Slide.of(board.slides[it][board.slideAt(it, checkNotNull(board.after))]) }

    /** Where the light may go from there, for whoever stopped it to pick. */
    val ways: List<Int> get() = slide?.goesTo?.takeIf { it.size > 1 }.orEmpty()

    operator fun get(seat: Seat): Contestant = contestants[seat.index]

    fun isRight(answer: Int): Boolean = answers[answer].let { it == question.right.first() || isAccepted && it == said }

    /** What [seat] said or picked, by its place among the answers. */
    fun pickOf(seat: Seat): Int? = if (seat == buzzer) answers.indexOf(said).takeIf { it >= 0 } else picks[seat]

    /** Those who [seat] may pass spins to: whoever has the most of the others still in. */
    fun heirsOf(seat: Seat): List<Seat> = (stillIn - seat).let { others -> others.filter { this[it].money == others.maxOf { other -> this[other].money } } }
}

/** The board of a [round], and what is yet to come up there in place of prizes that are won. */
private fun boardOf(round: Int, seed: Long): Pair<SlideBoard, List<Slide>> {
    val prizes = Slide.prizes[round].shuffled(Random(seed)).iterator()

    return SlideBoard(Slide.boards[round].map { square -> square.map { (it ?: prizes.next()).picture } }) to prizes.asSequence().toList()
}

/** Press Your Luck, as on CBS from 1983 to 1986, but that everyone at the table plays, all pick at once, and the others can say that a typed answer was right. */
object PressYourLuck : Stocked<LuckState> {
    val questionsOption = RuleOption.Pick("pressyourluck.questions", "Questions a round", choices = listOf(3, 4, 5, 6), default = 4)

    override val name = "Press Your Luck"
    override val overview = "Big bucks, no Whammies! Win spins with trivia, then stop the flashing board on cash and prizes, and not on the Whammy."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = LuckState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(questionsOption)
    override val category = GameCategory.SHOWS
    override val inPlay get() = recorded
    override val wire = 166
    override val hasHands = true
    override val takesTurns = false

    const val MOST_WHAMMIES = 4
    internal const val FIRST_SPINS = 3

    private val TO_BUZZ = 6.seconds
    private val TO_ANSWER = 20.seconds
    private val TO_PICK = 15.seconds
    private val TO_ACCEPT = 5.seconds

    /** How fast the slowest reader is given time for. */
    private const val LETTERS_A_SECOND = 18

    internal const val SIGNS = "1234567890"

    internal val asked = PileId("question")
    internal val board = PileId("board")
    internal val buzz = Move.Say("Buzz in", at = listOf(asked))
    internal val answer = Move.Write("Answer", 1, 34, spaced = true, signs = SIGNS)
    internal val spin = Move.Say("Press your luck")
    internal val stay = Move.Say("Keep what I have")
    internal val stop = Move.Press(board)

    internal fun answer(index: Int) = PileId("answer$index")
    internal fun pick(index: Int) = Move.Flip(answer(index), answer(index))
    internal fun goTo(square: Int) = Move.Press(board, button = square + 1)
    internal fun name(seat: Seat) = PileId("name${seat.index}")
    internal fun money(seat: Seat) = PileId("money${seat.index}")
    internal fun passing(spins: Int) = Move.Say("Pass ${spins.spins}")
    internal fun pass(spins: Int, to: Seat) = Move.Say("Pass ${spins.spins} to ${to.named}")
    internal fun give(to: Seat) = Move.Say(to.named, at = listOf(name(to), money(to)))
    internal fun accept(seat: Seat) = Move.Say("${seat.named} was right")

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules[questionsOption])

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): LuckState {
        val random = Random(seed)
        val questions = Question.all.drawn(rules[questionsOption] * Slide.boards.size, random, had) { it.asked }

        val (board, spare) = boardOf(round = 0, random.nextLong())

        return LuckState(questions, random.nextLong(), List(players) { Contestant() }, board = board, spare = spare, notice = Notice("Who knows it?"))
    }

    override fun drew(dealt: LuckState) = dealt.questions.map { it.asked }

    override fun choices(state: LuckState, seat: Seat): List<Choice<LuckState>> = with(state) {
        when (phase) {
            Phase.BUZZING if seat in stillIn -> listOf(buzz.then(prompt = at) { copy(phase = Phase.ANSWERING, buzzer = seat, notice = Notice("buzzes in", seat, Sound.KNOCK)) })
            Phase.ANSWERING if seat == buzzer -> listOf(answer.then { offering(it.text) })
            Phase.PICKING if seat in awaited -> answers.indices.map { index -> pick(index).then { picked(seat, index) } }
            Phase.TOLD if isDisputed && seat != buzzer -> listOf(accept(checkNotNull(buzzer)).then { accepted(seat) })
            Phase.READY if seat == turn -> listOfNotNull(passing(seat).takeIf { this[seat].passed == 0 }, spin.then { spinning(seat) })
            Phase.PASSING if seat == turn -> heirsOf(seat).map { heir -> give(heir).then { passed(seat, heir) } }
            Phase.RUNNING if seat == turn -> listOf(stop.then { stopped(seat, it.after) })
            Phase.LANDED if seat == turn -> ways.map { square -> goTo(square).then { landing(seat, square) } }
            else -> emptyList()
        }
    }

    /** With nobody left to pass spins to, nobody has to take them, and with several, it takes another step to say who does. */
    private fun LuckState.passing(seat: Seat): Choice<LuckState> {
        val left = this[seat].spins
        val heirs = heirsOf(seat)

        return when (heirs.size) {
            0 -> stay.then { with(seat) { copy(earned = 0) }.next(Notice("stops there", seat)) }
            1 -> pass(left, heirs.single()).then { passed(seat, heirs.single()) }
            else -> passing(left).then { copy(phase = Phase.PASSING, notice = Notice("is passing ${left.spins}", seat)) }
        }
    }

    private fun LuckState.passed(seat: Seat, heir: Seat): LuckState = this[seat].spins.let { left ->
        with(seat) { copy(earned = 0) }.with(heir) { copy(passed = passed + left) }.next(Notice("passes ${left.spins} to ${heir.named}", seat))
    }

    /** The first spin of its next turn at the board. */
    override fun premoves(state: LuckState, seat: Seat): List<Premove> = if (state.turn == null || state.turn == seat || state[seat].spins == 0) emptyList() else listOf(Premove(spin))

    override fun isStudied(state: LuckState) = true

    override fun isContested(state: LuckState) = state.phase == Phase.BUZZING

    override fun waitingOn(state: LuckState, able: Set<Seat>) = if (state.phase == Phase.LANDED) setOfNotNull(state.turn) else able

    override fun onward(state: LuckState): LuckState? = with(state) {
        when (phase) {
            Phase.TOLD if !isDisputed -> asking()
            Phase.LANDED -> checkNotNull(slide).goesTo.let { if (ways.isNotEmpty()) null else if (it.isEmpty()) settled() else landing(checkNotNull(turn), it.single()) }
            else -> null
        }
    }

    override fun pause(state: LuckState) = when {
        state.phase == Phase.TOLD -> 4.seconds
        state.taken != null -> 6.seconds
        else -> 2.seconds
    }

    override fun timer(state: LuckState) = when (state.phase) {
        Phase.BUZZING -> TO_BUZZ + 1.seconds * state.question.asked.length / LETTERS_A_SECOND
        Phase.ANSWERING -> TO_ANSWER
        Phase.PICKING -> TO_PICK
        Phase.TOLD -> TO_ACCEPT.takeIf { state.isDisputed }
        Phase.RUNNING -> 1.seconds * SlideBoard.LONGEST / 1_000
        else -> null
    }

    // The light runs by it
    override fun showsTimer(state: LuckState) = state.phase < Phase.TOLD || state.phase == Phase.RUNNING

    /** Its player may have seen where the light went. */
    override fun resumed(state: LuckState) = if (state.phase == Phase.RUNNING) state.running() else state

    override fun timeUp(state: LuckState): LuckState = with(state) {
        when (phase) {
            Phase.BUZZING, Phase.ANSWERING -> offering("")
            Phase.PICKING -> told()
            Phase.RUNNING -> stopped(checkNotNull(turn), SlideBoard.LONGEST)
            else -> asking()
        }
    }

    override fun outcome(state: LuckState): Outcome? = if (state.phase == Phase.DONE) ending(state) else null

    // How many spins or Whammies one had
    override fun meritOf(score: String): Double? = null

    override fun takings(state: LuckState) = Takings(state.contestants.map { it.money })

    override val stats: Stats<LuckState> = Stats(
        count("Right answers") { seat -> before.phase == Phase.TOLD && after.phase != Phase.TOLD && before.run { pickOf(seat)?.let(::isRight) == true } },
        count("Spins") { seat -> before.turn == seat && after.spun > before.spun },
        sum("Whammies") { seat -> after[seat].whammies - before[seat].whammies },
        sum("Lost to Whammies", Measure.DOLLARS) { seat -> if (hasLanded && after.turn == seat) after.taken ?: 0 else 0 },
        most("Best spin", Measure.DOLLARS) { seat -> (after[seat].money - before[seat].money).takeIf { it > 0 } },
        rounds = Rounds("spin", label = "Money after each spin", measure = Measure.DOLLARS, points = { state -> state.seats.associate { setOf(it) to state[it].money } }) { hasLanded && after.slide?.goesTo?.isEmpty() == true },
    )

    private val Change<LuckState>.hasLanded get() = after.landed != null && after.landed != before.landed

    override fun view(state: LuckState, seat: Seat): TableView = state.view(seat)

    internal fun ending(state: LuckState) = placedByHighest(state.contestants.size) { state[it].money }

    internal val Int.spins get() = if (this == 1) "1 spin" else "$this spins"

    private fun LuckState.with(seat: Seat, change: Contestant.() -> Contestant) = copy(contestants = contestants.mapIndexed { index, each -> if (index == seat.index) each.change() else each })

    /** The three answers to pick from: the right one, what the first to buzz in [typed] if that is another, and as many of those made up as there is room for. */
    private fun LuckState.offering(typed: String): LuckState {
        val right = question.right.first()
        val answer = question.known(typed) ?: typed.uppercase()
        val random = Random(seed + at)
        val offered = (listOf(right, answer) + question.wrong.map { it.first() }.shuffled(random)).filter { it.isNotEmpty() }.distinct().take(3).shuffled(random)
        val told = if (buzzer == null) Notice("Nobody buzzes in. What is it?", sound = Sound.TIME_UP) else if (answer.isEmpty()) Notice("has no answer. What is it?", buzzer, Sound.TIME_UP) else Notice("says “$answer”. Is that right?", buzzer)

        return copy(phase = Phase.PICKING, said = answer, answers = offered, notice = told).unlessAllIn()
    }

    private fun LuckState.picked(seat: Seat, index: Int): LuckState = copy(picks = picks + (seat to index)).unlessAllIn()

    private fun LuckState.unlessAllIn(): LuckState = if (awaited.isEmpty()) told() else this

    private fun LuckState.told(): LuckState {
        val now = copy(phase = Phase.TOLD, notice = Notice(if (buzzer != null && said == question.right.first()) "is right!" else "It's ${question.right.first()}.", buzzer.takeIf { said == question.right.first() }))

        return now.rewarded { now.isRight(it) }
    }

    private fun LuckState.accepted(by: Seat): LuckState = copy(isAccepted = true, notice = Notice("says that ${checkNotNull(buzzer).named} is right!", by)).rewarded { answers[it] == said }

    /** With spins for those whose answer [isRight]: more for whoever buzzed in with it. */
    private fun LuckState.rewarded(isRight: (Int) -> Boolean): LuckState =
        seats.filter { pickOf(it)?.let(isRight) == true }.fold(this) { now, seat -> now.with(seat) { copy(earned = earned + if (seat == buzzer) FIRST_SPINS else 1) } }

    /** On to the next question, or to the board after the last of a round. */
    private fun LuckState.asking(): LuckState = copy(at = at + 1, buzzer = null, said = "", isAccepted = false, answers = emptyList(), picks = emptyMap()).run {
        if (at % perRound > 0) return copy(phase = Phase.BUZZING, notice = Notice("Who knows it?"))

        copy(line = seats.sortedWith(if (round == 0) compareBy { this[it].spins } else compareBy({ this[it].money }, { this[it].spins }))).next(Notice("To the Big Board!", sound = Sound.CHEER))
    }

    /**
     * The turn of the first in line with spins, or if nobody has any, the next round. Those who had their turn have none left, unless some were
     * passed to them, which they take at once. Whoever is yet to have theirs takes those passed to them then.
     */
    private fun LuckState.next(told: Notice): LuckState {
        val up = line.firstOrNull { this[it].spins > 0 }
        val now = copy(phase = Phase.READY, turn = up, landed = null, taken = null, board = board.copy(lit = emptyList()), notice = told)

        return when {
            up != null -> now
            round < Slide.boards.lastIndex && stillIn.isNotEmpty() -> boardOf(round + 1, seed).let { (board, spare) -> now.copy(phase = Phase.BUZZING, round = round + 1, board = board, spare = spare, notice = Notice("Round two. Who knows it?")) }
            else -> now.copy(phase = Phase.DONE, notice = ending(this).lastWord())
        }
    }

    /** Those passed go first. */
    private fun LuckState.spinning(seat: Seat): LuckState =
        with(seat) { if (passed > 0) copy(passed = passed - 1) else copy(earned = earned - 1) }.copy(phase = Phase.RUNNING, spun = spun + 1, notice = Notice("presses their luck", seat)).running()

    /** With the light on its way, another each time. */
    private fun LuckState.running(): LuckState = Random(seed).let { copy(seed = it.nextLong(), board = board.copy(seed = it.nextInt(), after = null, lit = emptyList())) }

    /** What its player's own screen had the light on [after] so long is what they get. */
    private fun LuckState.stopped(seat: Seat, after: Int): LuckState = board.stopped(after).let { copy(board = it).landing(seat, it.lit.single()) }

    private fun LuckState.landing(seat: Seat, square: Int): LuckState {
        val now = copy(phase = Phase.LANDED, landed = square, board = board.copy(lit = listOf(square)))
        val slide = checkNotNull(now.slide)

        return when {
            slide.goesTo.size > 1 -> now.copy(board = now.board.copy(lit = slide.goesTo), notice = Notice("hits ${slide.name}. Which square?", seat, Sound.CLICK))
            slide.goesTo.isNotEmpty() -> now.copy(notice = Notice("hits ${slide.name}!", seat, Sound.CLICK))
            slide.isWhammy -> now.whammied(seat)
            else -> now.with(seat) { copy(money = money + slide.worth, earned = earned + if (slide.hasSpin) 1 else 0) }.copy(notice = Notice(slide.told, seat, if (slide.worth < BIG[round]) Sound.CLICK else Sound.CHEER))
        }
    }

    /** What gets a cheer in each round: any of what Big Bucks may bring, and a prize worth as much. */
    private val BIG = listOf(1_000, 3_000)

    private val Slide.told get() = (if (isCash) "gets ${worth.dollars}" else "wins the ${name.replaceFirstChar(Char::lowercase)}, worth ${worth.dollars}") + if (hasSpin) " and a spin" else ""

    /** Their spins are all their own from then on, those that were passed to them too. */
    private fun LuckState.whammied(seat: Seat): LuckState {
        val lost = this[seat].money
        val isLast = this[seat].whammies + 1 == MOST_WHAMMIES

        return with(seat) { Contestant(earned = if (isLast) 0 else spins, whammies = whammies + 1) }.copy(taken = lost, notice = Notice(if (isLast) "hits a fourth Whammy, and is out!" else if (lost > 0) "hits a Whammy, and loses ${lost.dollars}!" else "hits a Whammy!", seat, Sound.BUST))
    }

    /** Once it has been seen: another prize takes the place of one that was won, and whoever it was goes on if they have spins left. */
    private fun LuckState.settled(): LuckState {
        val won = checkNotNull(slide)
        val prize = spare.firstOrNull().takeIf { won in Slide.prizes[round] }
        val now = if (prize == null) this else copy(spare = spare.drop(1), board = board.copy(slides = board.slides.map { square -> square.map { if (it == won.picture) prize.picture else it } }))

        val left = this[checkNotNull(turn)]

        return now.next(Notice(if (left.isOut) "is out" else if (left.spins > 0) "has ${left.spins.spins} left" else "is out of spins", turn))
    }
}
