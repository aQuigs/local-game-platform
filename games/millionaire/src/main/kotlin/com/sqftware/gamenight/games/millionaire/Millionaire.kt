package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What the table waits for. In the first three, for someone to take the hot seat. */
enum class Phase {
    /** For everyone to read what there is to put in order. */
    LINING_UP,
    RACING,

    /** For everyone to see the right order, and how fast each was. */
    RANKED,

    /** For everyone to read the question before its answers are shown. */
    READING,

    /** For an answer, a lifeline or a walk away. */
    ANSWERING,

    /** For who to call. */
    DIALING,

    /** For everyone to hear who is asked for help. Nothing is timed, or a vote would have only what is left for the question. */
    ASKING,
    VOTING,
    ON_PHONE,

    /** For everyone to see what help came to. */
    HELPED,

    /** For the right answer to be told, once one is final. */
    LOCKED,

    /** For everyone to see it. */
    JUDGED,

    /** Its winner has been told. */
    DONE,
}

enum class Lifeline(val word: String) { HALVES("50:50"), AUDIENCE("Ask the Audience"), PHONE("Phone a Friend") }

/** What a lifeline has come to for a question. */
sealed interface Help {
    /** What each friend would answer who has said so. */
    data class Votes(val votes: Map<Seat, Int> = emptyMap()) : Help

    data class Call(val friend: Seat, val answer: Int? = null) : Help
}

/** An order that was locked in, and how long that took if it is known. */
data class Attempt(val order: String, val took: Duration? = null)

data class MillionaireState(
    /** For each turn in the hot seat, from the easiest to the hardest. */
    val ladders: List<List<Question>>,
    /** Those yet to be put in order, the one at hand first. */
    val orders: List<Ordering>,
    /** Who goes next where nobody is the fastest: the first of these who has yet to. */
    val line: List<Seat>,
    /** Whether the hot seat has only so long for a question. */
    val isTimed: Boolean,
    /** Who has been in the hot seat, in turn, and what each has won since they left it. */
    val sat: List<Seat> = emptyList(),
    val won: List<Int?> = line.map { null },
    val phase: Phase = Phase.LINING_UP,
    val attempts: Map<Seat, Attempt> = emptyMap(),
    /** How many questions the hot seat has got right. */
    val rights: Int = 0,
    val used: Set<Lifeline> = emptySet(),
    val isHalved: Boolean = false,
    val help: Help? = null,
    /** The answer that is final. */
    val final: Int? = null,
    val notice: Notice = Notice("Who's the fastest? Put these in order."),
) {
    val isForHotSeat: Boolean get() = phase <= Phase.RANKED
    val hot: Seat get() = sat.last()
    val question: Question get() = ladders[sat.lastIndex].let { it[minOf(rights, it.lastIndex)] }

    /** Those of the answers that 50:50 has left. */
    val answers: List<Int> get() = question.answers.indices.filter { !isHalved || it == question.right || it == question.decoy }
    val yet: List<Seat> get() = line - sat.toSet()

    /** Those who got the order right, the fastest first, and the first of the seats if two were as fast. */
    val ranked: List<Pair<Seat, Attempt>> get() = attempts.filterValues { it.order == orders.first().right }.toList().sortedWith(compareBy({ it.second.took ?: Duration.INFINITE }, { it.first.index }))
}

/** Who Wants to Be a Millionaire, as it first was on US television: everyone has a turn in the hot seat, and the others are the audience and the friends on the phone. */
object Millionaire : Stocked<MillionaireState> {
    val timedOption = RuleOption.Switch("millionaire.timed", "A clock on each question", default = false)

    override val name = "Who Wants to Be a Millionaire"
    override val players = 2..8
    override val options = listOf(timedOption)
    override val medium = PieceKind.PANEL
    override val wire = 66
    override val hasHands = false
    override val takesTurns = false

    /** What each right answer comes to, and after how many of them that can't be lost again. */
    internal val sums = listOf(100, 200, 300, 500, 1_000, 2_000, 4_000, 8_000, 16_000, 32_000, 64_000, 125_000, 250_000, 500_000, 1_000_000)
    internal val safe = setOf(5, 10)

    /** How many orders are dealt besides one for each seat, for those that nobody gets right. */
    private const val SPARES = 3

    private val TO_ORDER = 20.seconds
    private val TO_HELP = 30.seconds

    /** Where a final answer goes, and a lifeline. A touch there does it too, so it is far from them all. */
    internal val seat = PileId("seat")
    internal val walk = Move.Say("Walk away")

    internal fun answer(at: Int) = PileId("answer$at")
    internal fun pile(lifeline: Lifeline) = PileId(lifeline.name)

    internal val lockIn = Move.Write("Lock in", LETTERS.length, LETTERS.length, blanks = "____", signs = LETTERS, letters = false, at = LETTERS.indices.map(::answer))
    internal fun final(at: Int) = Move.Play(answer(at), listOf(0), seat, word = "Final answer")
    internal fun use(lifeline: Lifeline) = Move.Play(pile(lifeline), listOf(0), seat, word = lifeline.word)
    internal fun say(at: Int) = Move.Flip(answer(at), answer(at))

    override fun howToPlay(rules: Rules) = listOf(
        "Everyone gets one turn in the hot seat. To get there, be the fastest: tap the four answers in the order you're asked for, and lock it in. Tap one again to take it back, and any after it.",
        "In the hot seat, answer up to ${sums.size} questions, each harder than the last and worth more, from ${sums.first().dollars} to ${sums.last().dollars}. Tap an answer, and make it final.",
        "If you're wrong, you leave with nothing, but with ${safe.joinToString(" or ") { sums[it - 1].dollars }} once you've got that far. You can also walk away with what you have, instead of answering." +
            if (rules[timedOption]) " You have ${clock(1).inWholeSeconds} seconds for each of the first questions, then ${clock(6).inWholeSeconds}, and ${clock(11).inWholeSeconds} for the last. When your time is up, you walk away." else "",
        "You have three lifelines, each for one use. 50:50 takes away two wrong answers. Ask the Audience has all your friends vote on their own phones. Phone a Friend asks one of them, who has ${TO_HELP.inWholeSeconds} seconds.",
        "When somebody else is in the hot seat, you're their audience and their friend. Help them, or bluff!",
        "The most money wins. If two win the same, whoever was in the hot seat first is ahead.",
    )

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): MillionaireState {
        val random = Random(seed)
        val levels = sums.indices.map { at -> Written.questions.filter { it.level == at + 1 }.drawn(players, random, had) { it.ask }.map { it.asked(random) } }

        return MillionaireState(
            ladders = List(players) { turn -> levels.map { it[turn] } },
            orders = Written.orders.drawn(players - 1 + SPARES, random, had) { it.ask }.map { it.ordering(random) },
            line = seats(players).shuffled(random),
            isTimed = rules[timedOption],
        )
    }

    override fun drew(dealt: MillionaireState) = dealt.ladders.flatten().map { it.ask } + dealt.orders.map { it.ask }

    override fun choices(state: MillionaireState, seat: Seat): List<Choice<MillionaireState>> = with(state) {
        when {
            phase == Phase.RACING && seat in yet && seat !in attempts -> listOf(lockIn.then(prompt = orders.first()) { lockedIn(seat, it.text) })
            isForHotSeat -> emptyList()
            phase == Phase.ANSWERING && seat == hot ->
                answers.map { at -> final(at).then { copy(phase = Phase.LOCKED, final = at, notice = Notice("says ${LETTERS[at]}. Final answer.", hot)) } } +
                    (Lifeline.entries - used).map { lifeline -> use(lifeline).then { using(lifeline) } } +
                    listOfNotNull(walk.then { left() }.takeIf { rights > 0 })
            phase == Phase.VOTING && seat != hot && seat !in votes -> answers.map { at -> say(at).then { voted(seat, at) } }
            phase == Phase.DIALING && seat == hot -> (seats(won.size) - hot).map { friend -> Move.Point(friend).then { calling(friend) } }
            phase == Phase.ON_PHONE && seat == (help as Help.Call).friend -> answers.map { at -> say(at).then { copy(phase = Phase.HELPED, help = help.copy(answer = at), notice = Notice("says it's ${LETTERS[at]}", seat)) } }
            else -> emptyList()
        }
    }

    override fun isContested(state: MillionaireState) = state.phase == Phase.RACING

    override fun clocked(state: MillionaireState, seat: Seat, took: Duration) = state.copy(attempts = state.attempts + (seat to state.attempts.getValue(seat).copy(took = took)))

    override fun onward(state: MillionaireState): MillionaireState? = with(state) {
        when (phase) {
            Phase.LINING_UP -> copy(phase = Phase.RACING)
            Phase.RANKED -> ranked.firstOrNull()?.let { (fastest) -> seated(fastest) } ?: copy(orders = orders.drop(1)).nextUp("Nobody got it.")
            Phase.READING, Phase.HELPED -> copy(phase = Phase.ANSWERING)
            Phase.ASKING -> if (help is Help.Call) copy(phase = Phase.ON_PHONE, notice = Notice("is on the phone", help.friend)) else copy(phase = Phase.VOTING)
            Phase.LOCKED -> when {
                final != question.right -> left()
                rights == sums.lastIndex -> copy(rights = sums.size).left()
                else -> copy(phase = Phase.JUDGED, notice = Notice("That's right, for ${sums[rights].dollars}!", sound = Sound.CHEER))
            }
            Phase.JUDGED -> if (won[hot.index] == null) reading(rights + 1, Notice("For ${sums[rights + 1].dollars}")) else copy(orders = orders.drop(1)).nextUp()
            else -> null
        }
    }

    override fun pause(state: MillionaireState): Duration = when (state.phase) {
        // Longer as it comes to more
        Phase.LOCKED -> (1 + state.rights / 5).seconds
        Phase.JUDGED -> if (state.won[state.hot.index] == null) 2.seconds else 6.seconds
        Phase.LINING_UP, Phase.READING -> 4.seconds
        Phase.RANKED -> 5.seconds
        else -> 2.seconds
    }

    override fun timer(state: MillionaireState): Duration? = when (state.phase) {
        Phase.RACING -> TO_ORDER
        Phase.ANSWERING -> clock(state.rights + 1).takeIf { state.isTimed }
        Phase.VOTING, Phase.ON_PHONE -> TO_HELP
        else -> null
    }

    override fun timeUp(state: MillionaireState): MillionaireState = when (state.phase) {
        Phase.RACING -> state.ranked()
        Phase.VOTING -> state.polled()
        Phase.ON_PHONE -> state.copy(phase = Phase.HELPED, notice = Notice("Time's up on the phone.", sound = Sound.TIME_UP))
        else -> state.left(isTimeUp = true)
    }

    /** How long there is for the question numbered [number]. */
    private fun clock(number: Int) = (if (number <= 5) 15 else if (number <= 10) 30 else 45).seconds

    override fun outcome(state: MillionaireState): Outcome? = if (state.phase == Phase.DONE) ending(state) else null

    override fun view(state: MillionaireState, seat: Seat): TableView = state.view()

    internal fun sumOf(rights: Int): Int = if (rights == 0) 0 else sums[rights - 1]

    private fun ending(state: MillionaireState) = placedByHighest(state.won.size, tied = { -state.sat.indexOf(it) }) { state.won[it.index] ?: 0 }

    private val MillionaireState.votes: Map<Seat, Int> get() = (help as? Help.Votes)?.votes.orEmpty()

    /** Has the next of them race for the hot seat, unless there is only one, or nothing left to put in order. */
    private fun MillionaireState.nextUp(said: String = ""): MillionaireState {
        val racing = copy(phase = Phase.LINING_UP, attempts = emptyMap(), notice = Notice("$said Who's the fastest? Put these in order.".trim()))

        return when {
            yet.isEmpty() -> copy(phase = Phase.DONE, notice = ending(this).lastWord())
            yet.size == 1 || orders.isEmpty() -> seated(yet.first())
            else -> racing
        }
    }

    private fun MillionaireState.seated(seat: Seat) = copy(sat = sat + seat, used = emptySet()).reading(rights = 0, Notice("takes the hot seat!", seat))

    private fun MillionaireState.reading(rights: Int, notice: Notice) =
        copy(phase = Phase.READING, rights = rights, isHalved = false, help = null, final = null, notice = notice)

    private fun MillionaireState.lockedIn(seat: Seat, order: String): MillionaireState {
        val now = copy(attempts = attempts + (seat to Attempt(order)))

        return if (now.attempts.size == yet.size) now.ranked() else now
    }

    private fun MillionaireState.ranked() = copy(phase = Phase.RANKED, notice = Notice("The right order is ${orders.first().right.toList().joinToString()}."))

    private fun MillionaireState.using(lifeline: Lifeline): MillionaireState {
        val now = copy(used = used + lifeline, notice = Notice("uses ${lifeline.word}", hot))

        return when (lifeline) {
            Lifeline.HALVES -> now.copy(phase = Phase.HELPED, isHalved = true)
            Lifeline.AUDIENCE -> now.copy(phase = Phase.ASKING, help = Help.Votes())
            Lifeline.PHONE -> (seats(won.size) - hot).singleOrNull()?.let { now.calling(it) } ?: now.copy(phase = Phase.DIALING)
        }
    }

    private fun MillionaireState.voted(seat: Seat, answer: Int): MillionaireState {
        val now = copy(help = Help.Votes(votes + (seat to answer)))

        return if (now.votes.size == won.size - 1) now.polled() else now
    }

    private fun MillionaireState.polled() = copy(phase = Phase.HELPED, notice = Notice(if (votes.isEmpty()) "Nobody voted." else "The audience has voted."))

    private fun MillionaireState.calling(friend: Seat) = copy(phase = Phase.ASKING, help = Help.Call(friend), notice = Notice("${hot.named} calls ${friend.named}."))

    /** Once the hot seat is wrong, has had enough, or has them all right. */
    private fun MillionaireState.left(isTimeUp: Boolean = false): MillionaireState {
        val isWrong = final != null && rights < sums.size
        val kept = if (isWrong) safe.filter { it <= rights }.maxOrNull() ?: 0 else rights
        val sum = sumOf(kept)
        val notice = when {
            isTimeUp -> Notice("Time's up. ${hot.named} leaves with ${sum.dollars}.", sound = Sound.TIME_UP)
            isWrong -> Notice("It's ${LETTERS[question.right]}. ${hot.named} leaves with ${sum.dollars}.", sound = Sound.BUST)
            kept == sums.size -> Notice("${hot.named} is a millionaire!", sound = Sound.CHEER)
            else -> Notice("${hot.named} walks away with ${sum.dollars}.", sound = if (sum == 0) Sound.BUST else Sound.CHEER)
        }

        return copy(phase = Phase.JUDGED, won = won.with(hot, sum), notice = notice)
    }
}
