package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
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
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Where the game is: the first four for each question, and the others for a tie. */
enum class Phase {
    /** For everyone to read the question before its answers are shown. */
    READING,
    ANSWERING,

    /** For the right answer to be told, once everyone still in has replied. */
    LOCKED,

    /** For everyone to see it, and who is out. */
    JUDGED,

    /** For everyone to read what there is to put in order. */
    LINING_UP,
    RACING,

    /** For everyone to see the right order, and how fast each was. */
    RANKED,
}

enum class Lifeline(val word: String) { HALVES("50:50"), AUDIENCE("Ask the Audience"), PHONE("Phone a Friend") }

/** An order that was locked in, and how long that took if it is known. */
data class Attempt(val order: String, val took: Duration? = null)

data class MillionaireState(
    /** From the easiest to the hardest. */
    val questions: List<Question>,
    /** What there is to put in order if there is a tie, the one at hand first. */
    val orders: List<Ordering>,
    /** Whether there is only so long for a question. */
    val isTimed: Boolean,
    /** What each seat left with before the question at hand, or null for one that had yet to. */
    val won: List<Int?>,
    val phase: Phase = Phase.READING,
    /** How many questions came before the one at hand. */
    val asked: Int = 0,
    /** What each seat has answered, or null where it walks away. */
    val replies: Map<Seat, Int?> = emptyMap(),
    /** Who has asked to walk away, and is yet to say that it was no slip of the finger. */
    val leaving: Set<Seat> = emptySet(),
    /** The lifelines that each seat has used, and how many questions came before the one that was for. */
    val used: Map<Pair<Seat, Lifeline>, Int> = emptyMap(),
    /** Whom each seat has picked to call. */
    val friends: Map<Seat, Seat> = emptyMap(),
    val attempts: Map<Seat, Attempt> = emptyMap(),
    val isOver: Boolean = false,
    val notice: Notice = Notice("For ${Millionaire.sums.first().dollars}"),
) {
    val question: Question get() = questions[asked]
    val seats: List<Seat> get() = seats(won.size)
    val stillIn: List<Seat> get() = seats.filter { leftWith(it) == null }

    /** Those still in who have yet to reply. */
    val awaited: Set<Seat> get() = stillIn.toSet() - replies.keys

    /** Those who share the most money. */
    val leaders: Set<Seat> get() = placedByHighest(won.size, score = ::money).places.first()

    /** Those who got the order right, the fastest first, and the first of the seats if two were as fast. */
    val ranked: List<Pair<Seat, Attempt>> get() = attempts.filterValues { it.order == orders.first().right }.toList().sortedWith(compareBy({ it.second.took ?: Duration.INFINITE }, { it.first.index }))

    /** What [seat] is out with, or null while it is still in, as everyone is taken to be until the question has been judged. */
    fun leftWith(seat: Seat): Int? = won[seat.index] ?: when {
        phase < Phase.JUDGED || replies[seat] == question.right -> null
        replies[seat] == null -> Millionaire.sumOf(asked)
        else -> Millionaire.sumOf(Millionaire.safe.filter { it <= asked }.maxOrNull() ?: 0)
    }

    fun money(seat: Seat): Int = leftWith(seat) ?: Millionaire.sumOf(if (phase < Phase.JUDGED) asked else asked + 1)

    /** Whether [seat] has used [lifeline] for the question at hand. */
    fun hasHelp(seat: Seat, lifeline: Lifeline) = used[seat to lifeline] == asked

    /** Whom [seat] has called for it. Where there is only one to call, nobody is picked. */
    fun friend(seat: Seat): Seat? = if (hasHelp(seat, Lifeline.PHONE)) friends[seat] ?: (seats - seat).singleOrNull() else null

    fun isDialing(seat: Seat) = hasHelp(seat, Lifeline.PHONE) && friend(seat) == null

    /** Those of the answers that 50:50 has left [seat]. */
    fun answers(seat: Seat): List<Int> = question.answers.indices.filter { !hasHelp(seat, Lifeline.HALVES) || it == question.right || it == question.decoy }
}

/**
 * Who Wants to Be a Millionaire, as it first was on US television, but with everyone in the hot seat at once: each answers the same questions
 * for their own money, and whoever is out answers on as the audience. Until a question is over, nobody is told more of the others than who
 * has replied, but by a lifeline.
 */
object Millionaire : Stocked<MillionaireState> {
    val timedOption = RuleOption.Switch("millionaire.timed", "A clock on each question", default = false)

    override val name = "Who Wants to Be a Millionaire"
    override val players = 2..8
    override val options = listOf(timedOption)
    override val category = GameCategory.SHOWS
    override val inPlay get() = recorded
    override val wire = 66
    override val hasHands = true
    override val takesTurns = false
    // Each locks in an answer on panels of their own, which every seat is shown under the same names
    override val isWatched = false

    /** What each right answer comes to, and after how many of them that can't be lost again. */
    internal val sums = listOf(100, 200, 300, 500, 1_000, 2_000, 4_000, 8_000, 16_000, 32_000, 64_000, 125_000, 250_000, 500_000, 1_000_000)
    internal val safe = setOf(5, 10)

    /** How many orders are dealt, for those that nobody gets right. */
    private const val ORDERS = 4

    private val TO_ORDER = 20.seconds

    /** Where a final answer goes, and a lifeline. A touch there does it too, so it is far from them all. */
    internal val seat = PileId("seat")
    internal val walk = Move.Say("Walk away")
    internal val walkForSure = Move.Say("Yes, walk away")
    internal val stay = Move.Say("Keep playing")

    internal fun answer(at: Int) = PileId("answer$at")
    internal fun pile(lifeline: Lifeline) = PileId(lifeline.name)

    internal val lockIn = Move.Write("Lock in", LETTERS.length, LETTERS.length, blanks = "____", signs = LETTERS, letters = false, at = LETTERS.indices.map(::answer))
    internal fun final(at: Int) = Move.Play(answer(at), listOf(0), seat, word = "Final answer")
    internal fun use(lifeline: Lifeline) = Move.Play(pile(lifeline), listOf(0), seat, word = lifeline.word)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Everyone answers the same ${sums.size} questions at the same time, each for their own money. Every question is harder than the last and worth more, from ${sums.first().dollars} to ${sums.last().dollars}.",
        "Tap an answer, and make it final. Nobody sees it until everyone still in has answered. If you're right, you go on. If you're wrong, you're out with nothing, " +
            "but with ${safe.joinToString(" or ") { sums[it - 1].dollars }} once you've got that far. You can also walk away with what you have, instead of answering." +
            if (rules[timedOption]) " You have ${clock(1).inWholeSeconds} seconds for each of the first questions, then ${clock(6).inWholeSeconds}, and ${clock(11).inWholeSeconds} for the last. When your time is up, you walk away." else "",
        "Once you're out, you're the audience. Keep answering: it wins you nothing, but the others may ask what you say. Help them, or bluff!",
        "You have three lifelines, each for one use, and only you see what they show. 50:50 takes away two wrong answers. Ask the Audience shows how everyone else's answers split. " +
            "Phone a Friend shows what one of them answers. If they're still thinking, wait for them, or answer anyway.",
        "The most money wins. A tie for first place goes to the fastest finger: tap four answers in the order you're asked for, and lock them in. Tap one again to take it back, and any after it.",
    )

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): MillionaireState {
        val random = Random(seed)

        return MillionaireState(
            questions = sums.indices.map { at -> Written.questions.filter { it.level == at + 1 }.drawn(1, random, had) { it.ask }.single().asked(random) },
            orders = Written.orders.drawn(ORDERS, random, had) { it.ask }.map { it.ordering(random) },
            isTimed = rules[timedOption],
            won = List(players) { null },
        )
    }

    override fun drew(dealt: MillionaireState) = dealt.questions.map { it.ask } + dealt.orders.map { it.ask }

    override fun choices(state: MillionaireState, seat: Seat): List<Choice<MillionaireState>> = with(state) {
        when {
            phase == Phase.RACING && seat in leaders - attempts.keys -> listOf(lockIn.then(prompt = orders.first()) { lockedIn(seat, it.text) })
            phase != Phase.ANSWERING || seat in replies -> emptyList()
            seat in leaving -> listOf(walkForSure.then { replied(seat, null) }, stay.then { copy(leaving = leaving - seat) })
            isDialing(seat) -> (seats - seat).map { friend -> Move.Point(friend).then { copy(friends = friends + (seat to friend)) } }
            else -> answers(seat).map { at -> final(at).then { replied(seat, at) } } + if (seat !in stillIn) emptyList() else
                Lifeline.entries.filter { seat to it !in used }.map { lifeline -> use(lifeline).then { copy(used = used + ((seat to lifeline) to asked)) } } +
                    listOfNotNull(walk.then { copy(leaving = leaving + seat) }.takeIf { asked > 0 })
        }
    }

    /** Never the audience, since they need not say anything. */
    override fun waitingOn(state: MillionaireState, able: Set<Seat>) = if (state.phase == Phase.ANSWERING) state.awaited else able

    override fun isContested(state: MillionaireState) = state.phase == Phase.RACING

    override fun clocked(state: MillionaireState, seat: Seat, took: Duration) = state.copy(attempts = state.attempts + (seat to state.attempts.getValue(seat).copy(took = took)))

    override fun onward(state: MillionaireState): MillionaireState? = with(state) {
        when (phase) {
            Phase.READING -> copy(phase = Phase.ANSWERING)
            Phase.LOCKED -> copy(phase = Phase.JUDGED)
            Phase.JUDGED -> when {
                stillIn.isNotEmpty() && asked < sums.lastIndex ->
                    copy(won = seats.map(::leftWith), phase = Phase.READING, asked = asked + 1, replies = emptyMap(), notice = Notice("For ${sums[asked + 1].dollars}"))
                leaders.size == 1 -> over()
                else -> copy(phase = Phase.LINING_UP, notice = Notice("It's a tie for first place! Who's the fastest?"))
            }
            Phase.LINING_UP -> copy(phase = Phase.RACING)
            Phase.RANKED -> if (ranked.isNotEmpty() || orders.size == 1) over() else copy(phase = Phase.LINING_UP, orders = orders.drop(1), attempts = emptyMap(), notice = Notice("Nobody got it. Here's another."))
            else -> null
        }
    }

    override fun pause(state: MillionaireState): Duration = when (state.phase) {
        // Longer as it comes to more
        Phase.LOCKED -> (1 + state.asked / 5).seconds
        // Longer where someone has just left
        Phase.JUDGED -> if (state.seats.map(state::leftWith) == state.won) 3.seconds else 5.seconds
        Phase.RANKED -> 5.seconds
        else -> 4.seconds
    }

    override fun timer(state: MillionaireState): Duration? = when (state.phase) {
        Phase.RACING -> TO_ORDER
        Phase.ANSWERING -> clock(state.asked + 1).takeIf { state.isTimed }
        else -> null
    }

    override fun timeUp(state: MillionaireState): MillionaireState =
        if (state.phase == Phase.RACING) state.ranked() else state.copy(replies = state.replies + state.awaited.associateWith { null }).locked(Notice("Time's up.", sound = Sound.TIME_UP))

    /** How long there is for the question numbered [number]. */
    private fun clock(number: Int) = (if (number <= 5) 15 else if (number <= 10) 30 else 45).seconds

    override fun outcome(state: MillionaireState): Outcome? = if (state.isOver) ending(state) else null

    override fun takings(state: MillionaireState) = Takings(state.seats.map(state::money))

    override val stats: Stats<MillionaireState> = Stats(
        count("Right answers") { seat -> isJudgedFor(seat) && after.replies[seat] == after.question.right },
        count("Lifelines used") { seat -> (after.used - before.used.keys).keys.any { (user) -> user == seat } },
        sum("Phoned as a friend") { seat -> (after.seats - seat).count { after.friend(it) == seat && before.friend(it) != seat } },
        sum("Money lost", Measure.DOLLARS) { seat -> if (isJudgedFor(seat)) sumOf(after.asked) - (after.leftWith(seat) ?: sumOf(after.asked)) else 0 },
        rounds = Rounds("question", label = "Money after each question", measure = Measure.DOLLARS, points = { state -> state.seats.associate { setOf(it) to state.money(it) } }) { isJudged },
    )

    private val Change<MillionaireState>.isJudged get() = starts { it.phase == Phase.JUDGED }

    /** Whether this judged what [seat] answered while still in, and not as the audience. */
    private fun Change<MillionaireState>.isJudgedFor(seat: Seat) = isJudged && after.won[seat.index] == null

    // Whether an answer is right, or what a lifeline leaves, only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: MillionaireState, seat: Seat): TableView = state.view(seat)

    internal fun sumOf(rights: Int): Int = if (rights == 0) 0 else sums[rights - 1]

    private fun ending(state: MillionaireState): Outcome {
        val fastest = state.ranked.firstOrNull()?.first

        return placedByHighest(state.won.size, Tiebreaker("fastest finger") { if (it == fastest) 1 else 0 }, score = state::money)
    }

    private fun MillionaireState.over() = copy(isOver = true, notice = ending(this).lastWord())

    private fun MillionaireState.replied(seat: Seat, answer: Int?): MillionaireState {
        val now = copy(replies = replies + (seat to answer))

        return if (now.awaited.isEmpty()) now.locked(Notice("All the answers are in.")) else now
    }

    private fun MillionaireState.locked(notice: Notice) = copy(phase = Phase.LOCKED, leaving = emptySet(), notice = notice)

    private fun MillionaireState.lockedIn(seat: Seat, order: String): MillionaireState {
        val now = copy(attempts = attempts + (seat to Attempt(order)))

        return if (now.attempts.size == leaders.size) now.ranked() else now
    }

    private fun MillionaireState.ranked() = copy(phase = Phase.RANKED, notice = Notice("The right order is ${orders.first().right.toList().joinToString()}."))
}
