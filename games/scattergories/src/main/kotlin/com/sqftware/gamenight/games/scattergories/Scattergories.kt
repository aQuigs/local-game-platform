package com.sqftware.gamenight.games.scattergories

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

enum class Stage {
    ROLL,

    /** For everyone to see the letter. */
    ROLLED,
    WRITE,

    /** What everyone has for a category is read out, one after another. */
    READ,
    VOTE,

    /** Everyone has their own sheet back, with what each line scored. */
    MARKED,
    OVER,
}

/** What [seat] wrote on a [line], as something to vote on. */
@Serializable
data class Entry(val seat: Seat, val line: Int)

/** Why an answer scores nothing: the app's own reasons, unless a vote says that it counts, or that vote. */
enum class Fault(val said: String) {
    EMPTY("nothing"),
    LETTER("wrong letter"),
    AGAIN("used already"),
    SAME("same as another"),
    VOTED_OUT("voted out"),
}

@Serializable
data class ScattergoriesState(
    val rules: Rules,
    /** The list of each round, or the one that every round has, as a playoff has the last. */
    val lists: List<List<Category>>,
    /** For each round, and for a playoff. */
    val letters: List<Char>,
    val scores: Scores,
    val roller: Seat,
    val sheets: List<List<String>>,
    /** Counted from 0, as the lines of a list. */
    val round: Int = 0,
    val stage: Stage = Stage.ROLL,
    /** Who need not have until time is up. */
    val done: Set<Seat> = emptySet(),
    /** The line that is read out. */
    val at: Int = 0,
    val doubted: Entry? = null,
    val votes: Map<Seat, Boolean> = emptyMap(),
    /** Whether each answer that was voted on counts, or null where the vote left that as it was. */
    val verdicts: Map<Entry, Boolean?> = emptyMap(),
    /** What the last vote came to, until the next category, or the last round. */
    val told: Notice? = null,
    /** Once those who tie for the most play it off, what each of them has scored in that. */
    val playoff: Map<Seat, Int> = emptyMap(),
) {
    val seats get() = seats(sheets.size)
    val list get() = lists.getOrElse(round) { lists.last() }
    val letter get() = letters[round]
    val isLastLine get() = at == Category.PER_LIST - 1

    /** Everyone who writes this round. */
    val writers get() = seats.filter { playoff.isEmpty() || it in playoff }
    val isEveryoneDone get() = stage == Stage.WRITE && done.containsAll(writers)

    // Asked for again and again as a table shows them, and no other until the next state
    private val answers by lazy { writers.flatMap { seat -> list.indices.map { Entry(seat, it) } }.associateWith { Answer(text(it)) } }
    private val faults by lazy { answers.keys.associateWith(::judged) }

    fun text(entry: Entry) = sheets[entry.seat.index][entry.line].trim()

    /** What everyone wrote on a [line], of which there may be nothing. */
    fun entries(line: Int) = writers.map { Entry(it, line) }

    fun faultOf(entry: Entry): Fault? = faults[entry]

    private fun judged(entry: Entry): Fault? = when {
        text(entry).isEmpty() -> Fault.EMPTY
        verdicts[entry] == true -> null
        verdicts[entry] == false -> Fault.VOTED_OUT
        !answers.getValue(entry).starts(letter) -> Fault.LETTER
        (0 until entry.line).any { isLike(entry, entry.copy(line = it)) } -> Fault.AGAIN
        others(entry).isNotEmpty() -> Fault.SAME
        else -> null
    }

    /** Whoever has the same as this, but for one that a vote let count. */
    fun others(entry: Entry): List<Seat> = entries(entry.line).filter { it.seat != entry.seat && verdicts[it] != true && isLike(entry, it) }.map { it.seat }

    fun worth(entry: Entry): Int = when {
        faultOf(entry) != null -> 0
        rules[Scattergories.alliteration] && list[entry.line].isName -> answers.getValue(entry).wordsWith(letter).coerceAtLeast(1)
        else -> 1
    }

    /** What [seat] has from the first so many [lines] of this round. */
    fun points(seat: Seat, lines: Int = Category.PER_LIST) = if (seat in writers) (0 until lines).sumOf { worth(Entry(seat, it)) } else 0

    private fun isLike(one: Entry, other: Entry) = answers.getValue(one).isLike(answers.getValue(other))
}

/** Everyone writes something for each category that starts with the letter rolled, against the clock, and what nobody else has scores. */
object Scattergories : Stocked<ScattergoriesState> {
    val rounds = RuleOption.Pick("scattergories.rounds", "Rounds", choices = listOf(1, 2, 3, 4, 5), default = 3)
    val time = listOf(120, 150, 180, 240).let { choices -> RuleOption.Pick("scattergories.time", "Time to write", choices, default = 180, words = choices.associateWith(::clock)) }
    val newLists = RuleOption.Switch("scattergories.newLists", "New list each round", default = false)
    val alliteration = RuleOption.Switch("scattergories.alliteration", "Alliteration points", default = false)

    /** Those that a list of twelve has answers for. */
    internal const val LETTERS = "ABCDEFGHIJKLMNOPRSTW"

    /** The longest answer that a line of the sheet has room for. */
    internal const val LONGEST = 26

    /** For whoever is to roll, who may have put their phone down or be gone. */
    private val TO_ROLL = 20.seconds
    private val TO_VOTE = 30.seconds
    private val TO_READ = 3.seconds
    private val PER_ANSWER = 1500.milliseconds

    override val name = "Scattergories"
    override val overview = "One letter, twelve categories, and a timer. Come up with answers that start with the letter, and that nobody else will think of."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = ScattergoriesState.serializer()
    override val wire = 184
    override val players = 2..12
    override val usualMost = 6
    override val options = listOf(rounds, time, newLists, alliteration)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false
    // So is a line, which may be on its way as its player is done, or no longer
    override val movesStandAlone = true

    override fun howToPlay(rules: Rules) = lessons(rules)

    val die = PileId("die")

    // Each round's own, for what a screen has of the last not to be written on it
    fun sheet(state: ScattergoriesState, seat: Seat) = PileId("sheet${state.round}", seat)

    /** Each line's own, for a tap on one not to doubt what comes up in its place. */
    fun answers(line: Int) = PileId("answers$line")

    val roll = Move.Roll(die)
    val stop = Move.Say("I'm done")
    val back = Move.Say("Back")
    val finish = Move.Say("Finish")
    val counts = Move.Say("It counts")
    val fails = Move.Say("It doesn't")

    fun fill(state: ScattergoriesState, seat: Seat) = Move.Fill(sheet(state, seat), Category.PER_LIST, LONGEST)

    /** By its [place] among what everyone wrote, under the category, which comes first. */
    fun doubt(line: Int, place: Int) = Move.PointAt(answers(line), place + 1)

    /** On from [line]. Each is another move, so that two players who go on at once skip nothing. */
    fun goOn(line: Int) = Move.Say(if (line == Category.PER_LIST - 1) "See the scores" else "Next: ${line + 2} of ${Category.PER_LIST}")

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): ScattergoriesState {
        val random = Random(seed)
        val lists = Category.lists.drawn(if (rules[newLists]) rules[rounds] else 1, random, had) { it.first().asks }

        return ScattergoriesState(rules, lists, LETTERS.toList().shuffled(random).take(rules[rounds] + 1), seats(players).associate { setOf(it) to 0 }, seats(players).random(random), blank(players))
    }

    override fun drew(dealt: ScattergoriesState) = dealt.lists.map { it.first().asks }

    override fun choices(state: ScattergoriesState, seat: Seat): List<Choice<ScattergoriesState>> = with(state) {
        when (stage) {
            Stage.ROLL -> if (seat != roller) emptyList() else listOf(roll.then { rolled() })
            Stage.WRITE -> if (seat !in writers) emptyList() else listOf(fill(this, seat).then(prompt = round) { writing(seat, it) }) + if (seat in done) emptyList() else listOf(stop.then { copy(done = done + seat) })
            Stage.READ -> entries(at).withIndex().filter { (_, entry) -> entry !in verdicts && text(entry).isNotEmpty() }.map { (place, entry) -> doubt(at, place).then { copy(stage = Stage.VOTE, doubted = entry, votes = emptyMap()) } } +
                goOn(at).then { goingOn() } + if (at == 0) emptyList() else listOf(back.then { copy(at = at - 1, told = null) })
            Stage.VOTE -> if (seat in votes) emptyList() else listOf(counts to true, fails to false).map { (say, vote) -> say.then { copy(votes = votes + (seat to vote)).unlessOpen() } }
            Stage.MARKED -> listOf(back.then { copy(stage = Stage.READ, told = null) }, scored().let { after -> (if (after.stage == Stage.OVER) finish else nextRound).together { after } })
            Stage.ROLLED, Stage.OVER -> emptyList()
        }
    }

    /** What is read out goes on by itself. */
    override fun waitingOn(state: ScattergoriesState, able: Set<Seat>) = if (state.stage == Stage.READ) emptySet() else able - state.done

    override fun isStudied(state: ScattergoriesState) = true

    /** Nobody races to write. */
    override fun isContested(state: ScattergoriesState) = false

    override fun onward(state: ScattergoriesState) = if (state.stage == Stage.ROLLED) state.copy(stage = Stage.WRITE) else null

    override fun pause(state: ScattergoriesState) = 2.seconds

    /** Up at once when everyone is done, for what they had written by then to get here all the same. */
    override fun timer(state: ScattergoriesState): Duration? = when (state.stage) {
        Stage.ROLL -> TO_ROLL
        Stage.WRITE -> if (state.isEveryoneDone) Duration.ZERO else state.rules[time].seconds
        Stage.READ -> TO_READ + PER_ANSWER * state.entries(state.at).count { state.text(it).isNotEmpty() }
        Stage.VOTE -> TO_VOTE
        else -> null
    }

    override fun timerFrom(state: ScattergoriesState): Any = listOf(state.stage, state.at, state.verdicts.size)

    override fun showsTimer(state: ScattergoriesState) = state.stage != Stage.ROLL && !state.isEveryoneDone

    override fun timeUp(state: ScattergoriesState): ScattergoriesState = when (state.stage) {
        Stage.ROLL -> state.rolled()
        Stage.WRITE -> state.reading()
        Stage.READ -> state.goingOn()
        else -> state.settled()
    }

    override fun view(state: ScattergoriesState, seat: Seat): TableView = state.view(seat)

    /** With what there is to answer, where each seat has a sheet of its own. */
    override fun watched(state: ScattergoriesState, alike: TableView): TableView = if (state.hasSheets) alike.copy(piles = listOf(state.blank())) else alike

    override fun outcome(state: ScattergoriesState): Outcome? = if (state.stage == Stage.OVER) state.placed() else null

    override val stats: Stats<ScattergoriesState> = Stats(
        sum("Answers written") { seat -> if (isScored) before.mine(seat).count { before.text(it).isNotEmpty() } else 0 },
        sum("Answers that count") { seat -> if (isScored) before.mine(seat).count { before.worth(it) > 0 } else 0 },
        sum("Same as another's") { seat -> if (isScored) before.mine(seat).count { before.faultOf(it) == Fault.SAME } else 0 },
        sum("Voted out") { seat -> if (isScored) before.mine(seat).count { before.faultOf(it) == Fault.VOTED_OUT } else 0 },
        mostScored("Best round", ScattergoriesState::scores),
        rounds = Rounds("round", points = ScattergoriesState::scores) { isScored },
    )

    private val Change<ScattergoriesState>.isScored get() = before.stage == Stage.MARKED && after.stage != Stage.READ && after.stage != Stage.MARKED

    private fun ScattergoriesState.mine(seat: Seat) = if (seat in writers) list.indices.map { Entry(seat, it) } else emptyList()

    private fun blank(players: Int) = List(players) { List(Category.PER_LIST) { "" } }

    private fun ScattergoriesState.rolled() = copy(stage = Stage.ROLLED, told = null)

    /** Whoever was done is not after all, for the time not to be up while they write, unless it is. */
    private fun ScattergoriesState.writing(seat: Seat, made: Move.Fill) =
        if (made.text == sheets[seat.index][made.line]) this
        else copy(sheets = sheets.with(seat, sheets[seat.index].toMutableList().also { it[made.line] = made.text }), done = if (isEveryoneDone) done else done - seat)

    private fun ScattergoriesState.reading() = copy(stage = Stage.READ, done = emptySet(), at = 0, told = Notice("Pencils down!", sound = Sound.TIME_UP))

    private fun ScattergoriesState.goingOn() = if (isLastLine) copy(stage = Stage.MARKED, told = null) else copy(at = at + 1, told = null)

    /** Settled as soon as whoever has yet to vote cannot change it, all of them one way or all the other. */
    private fun ScattergoriesState.unlessOpen() =
        if (listOf(true, false).map { vote -> verdict(seats.associateWith { votes[it] ?: vote }) }.distinct().size == 1) settled() else this

    /** Whether what is in doubt counts by these [votes], or null where they leave it as it was. In a tie, whoever wrote it has no vote after all. */
    private fun ScattergoriesState.verdict(votes: Map<Seat, Boolean>): Boolean? =
        listOf(votes, votes - checkNotNull(doubted).seat).map { cast -> cast.values.count { it } * 2 - cast.size }.firstOrNull { it != 0 }?.let { it > 0 }

    private fun ScattergoriesState.settled(): ScattergoriesState {
        val entry = checkNotNull(doubted)
        val verdict = verdict(votes)
        val now = copy(stage = Stage.READ, doubted = null, votes = emptyMap(), verdicts = verdicts + (entry to verdict))
        val isIn = now.faultOf(entry) == null
        val how = if (isIn) if (verdict == null) "still counts" else "counts" else if (verdict == null) "is still out" else "is out"

        return now.copy(told = Notice("“${text(entry)}” $how", sound = if (isIn) Sound.CLICK else Sound.BUST))
    }

    /** On to the next round, or once all of them have been, for those who tie for the most, one more. */
    private fun ScattergoriesState.scored(): ScattergoriesState {
        if (playoff.isNotEmpty()) return copy(playoff = playoff.mapValues { points(it.key) }, stage = Stage.OVER, told = null)

        val now = copy(scores = scores.adding { points(it.single()) }, told = null)
        val ahead = now.scores.filterValues { it == now.scores.values.max() }.keys.flatten()

        return when {
            round + 1 < rules[rounds] -> now.next()
            ahead.size > 1 -> now.copy(playoff = ahead.associateWith { 0 }, told = Notice("${ahead.named} tie, so they play it off")).next()
            else -> now.copy(stage = Stage.OVER)
        }
    }

    private fun ScattergoriesState.next() =
        copy(round = round + 1, stage = Stage.ROLL, roller = seats.inTurnAfter(roller).first { it in writers }, sheets = blank(sheets.size), verdicts = emptyMap())
}

internal fun ScattergoriesState.placed(): Outcome = placedByHighest(sheets.size, Tiebreaker("playoff") { playoff[it] ?: 0 }) { scores.getValue(setOf(it)) }
