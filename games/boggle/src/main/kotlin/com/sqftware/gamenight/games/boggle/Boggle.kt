package com.sqftware.gamenight.games.boggle

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.LetterDie
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.signed
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.written
import com.sqftware.gamenight.words.LetterGrid
import com.sqftware.gamenight.words.WordList
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

@Serializable
data class BoggleState(
    val rules: Rules,
    val scores: Scores,
    val seed: Long,
    /** Who shakes the tray this round. */
    val shaker: Seat,
    /** How often it has been shaken, in every round so far. */
    val shakes: Int = 0,
    /** Whether that was in this round too. */
    val isShaken: Boolean = false,
    /** What the dice show, once the lid is off. */
    val tray: List<LetterDie> = emptyList(),
    val found: Map<Seat, List<String>> = emptyMap(),
    /** Who need not have until time is up. */
    val done: Set<Seat> = emptySet(),
    /** What each wrote that is no word, every time it did, where the rules have it told at once. */
    val slips: Map<Seat, List<String>> = emptyMap(),
    /** Those who did nothing since the last of theirs. */
    val slipping: Set<Seat> = emptySet(),
    /** Whose time was up before the others', for what their slips cost them of it. */
    val out: Set<Seat> = emptySet(),
    /** Once time is up, all that was found, in the order it is read out. */
    val finds: List<Find>? = null,
    /** How far that has come, by two for each word: it comes up, and then it is judged. */
    val beats: Int = 0,
    /** The longest that nobody found. */
    val missed: String? = null,
    val round: Int = 1,
    val isOver: Boolean = false,
)

/** A [word] that was written down, and [by] whom. It counts only if it [isReal] and nobody else has it. */
@Serializable
data class Find(val word: String, val by: List<Seat>, val isReal: Boolean) {
    val counts get() = isReal && by.size == 1

    /** What it brings each who found it, or less than nothing where [rules] take points off for it. */
    fun worth(rules: Rules) = if (!isReal) -rules[Boggle.penaltyOption] else if (!counts) 0 else when (word.length) {
        3, 4 -> 1
        5 -> 2
        6 -> 3
        7 -> 5
        else -> 11
    }
}

/** Boggle: everyone looks for words among the same letter dice until the sand runs out, and those that only one of them found count. */
object Boggle : Game<BoggleState> {
    private val TIME = 3.minutes
    internal const val ONE_ROUND = 0

    /** About how long all the words of a round take to read out, but that none goes by too fast or too slowly to follow. */
    private val READING = 60.seconds
    private val BEAT = 400.milliseconds..1100.milliseconds

    /** How much longer it takes for time to be up, and for a jeer to be read. */
    private val PAUSE = 900.milliseconds

    /** What is said to whoever wrote down what is no word. */
    private val JEERS = listOf("Nice try, %s!", "Bless you, %s!", "In what language?", "%s made that up!", "Use it in a sentence, %s.", "The dictionary says no.", "That's just letters, %s.", "So close to a word!", "An A for effort, %s.", "Sure it is, %s.")

    /** As sold since 1987. */
    private val DICE = "AAEEGN ABBJOO ACHOPS AFFKPS AOOTTW CIMOTU DEILRX DELRVY DISTTY EEGHNW EEINSU EHRTVW EIOSST ELRTTY HIMNUQ HLNNRZ".split(' ')

    val pointsOption = RuleOption.Pick("boggle.points", "Points to win", choices = listOf(ONE_ROUND, 50, 100), default = 50, words = mapOf(ONE_ROUND to "One round"))
    val realOption = RuleOption.Switch("boggle.real", "Only real words", default = false, before = Before.As(false))
    val secondsOption = RuleOption.Pick("boggle.seconds", "Seconds lost for a made-up word", choices = listOf(0, 5, 10, 15), default = 0, words = mapOf(0 to "None"), before = Before.As(0))
    val penaltyOption = RuleOption.Pick("boggle.penalty", "Points lost for a made-up word", choices = listOf(0, 1, 2, 3), default = 0, words = mapOf(0 to "None"), onlyWith = { !it[realOption] })
    val uprightOption = RuleOption.Switch("boggle.upright", "Letters right side up", default = false)

    override val name = "Boggle"
    override val overview = "Shake the tray of letter dice and hunt for words in it before the sand runs out. Only words that nobody else found score."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = BoggleState.serializer()
    override val wire = 281
    override val players = 1..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(pointsOption, realOption, secondsOption, penaltyOption, uprightOption)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false
    override val movesStandAlone = true

    override fun howToPlay(rules: Rules) = lessons(rules)

    val tray = PileId("tray")
    val paper = PileId("paper")
    val readOut = PileId("shown")

    val shake = Move.Say("Shake")
    val lift = Move.Say("Lift the lid")
    val write = Move.Write("Write it", least = 3, most = DICE.size + 1)
    val finish = Move.Say("Finish")

    /** By its place on its player's own list. */
    fun remove(at: Int) = Move.PointAt(paper, at, "Remove")

    override fun start(players: Int, rules: Rules, seed: Long) = BoggleState(rules, seats(players).associate { setOf(it) to 0 }, seed, shaker = Seat(seed.mod(players)))

    override fun choices(state: BoggleState, seat: Seat): List<Choice<BoggleState>> = when {
        state.isEveryoneDone || seat in state.out -> emptyList()
        state.isLooking -> state.looking(seat)
        state.finds != null -> listOf((if (state.isWon) finish else nextRound).together { state.goingOn() })
        seat != state.shaker -> emptyList()
        else -> listOfNotNull(
            shake.then { state.copy(shakes = state.shakes + 1, isShaken = true) },
            if (state.isShaken) lift.then { state.copy(tray = state.shaken()) } else null,
        )
    }

    override fun isStudied(state: BoggleState) = true

    override fun isContested(state: BoggleState) = false

    /** Whoever is done may still find another, but nobody waits for that. */
    override fun waitingOn(state: BoggleState, able: Set<Seat>) = able - state.done

    override fun onward(state: BoggleState) = state.reading?.let { state.copy(beats = state.beats + 1) }

    override fun pause(state: BoggleState): Duration {
        val beat = (READING / (2 * state.finds.orEmpty().size)).coerceIn(BEAT)

        return if (state.beats == 0 || state.jeered != null) beat + PAUSE else beat
    }

    /** Up at once when everyone is done, and by itself: what nobody found takes too long to look for as a button is pressed. */
    override fun timer(state: BoggleState) = if (state.isEveryoneDone) Duration.ZERO else if (state.isLooking) TIME else null

    override fun showsTimer(state: BoggleState) = !state.isEveryoneDone

    override fun showsTimerTo(state: BoggleState, seat: Seat) = seat !in state.out

    override fun timeLost(state: BoggleState, seat: Seat) = state.rules[secondsOption].seconds * state.slips[seat].orEmpty().distinct().size

    override fun timeUp(state: BoggleState) = state.copy(done = emptySet(), slipping = emptySet(), out = emptySet(), finds = state.finds(), missed = state.missed())

    override fun timeUpFor(state: BoggleState, seat: Seat) = state.copy(out = state.out + seat)

    /** As the time of the others starts over, so does that of whoever had none left, or it is up again at once where it only stood still. */
    override fun resumed(state: BoggleState) = state.copy(out = emptySet())

    override fun view(state: BoggleState, seat: Seat): TableView {
        val shown = state.reading?.strip(state.isJudged, state.rules) ?: state.missed?.let { Phrase(it, if (state.isAlone) "You missed this one" else "Everyone missed this one", Paper.BLUE) }
        val crossed = state.judged.filterNot { it.counts }.map { it.word } + state.slips[seat].orEmpty()

        return TableView(
            listOfNotNull(
                PileView(tray, "Tray", PileLayout.ROW, state.tray.ifEmpty { DICE.map { null } }, kind = PieceKind.LETTER_DIE, rolls = DICE.map { state.shakes }, tally = shown?.words.orEmpty()),
                PileView(paper, "Words", PileLayout.ROW, state.paper(seat).map { Written(it, isCrossed = it in crossed) }, kind = PieceKind.PAPER),
                shown?.let { PileView(readOut, "Word", PileLayout.ROW, listOf(it), kind = PieceKind.STRIP) },
            ),
            if (state.isLooking) state.told(seat) else state.told(),
            state.scores.map { (side, score) -> Fact("Points", if (state.finds == null || state.isOver) score.written else "${score.written} (${state.points(side.single()).signed})", side) } + (state.done + state.out).map { Fact("Done", seats = setOf(it)) },
            ask = if (state.isLooking && seat !in state.out) "Find words" else "",
        )
    }

    /** Without the papers, which every seat is shown its own of under the same name, and what is said of what is on them. */
    override fun watched(state: BoggleState, alike: TableView) = alike.copy(piles = alike.piles.filter { it.id != paper }, notice = alike.notice.takeUnless { state.isLooking })

    override fun outcome(state: BoggleState): Outcome? = if (state.isOver) state.scores.outcome() else null

    override val stats: Stats<BoggleState> = Stats(
        sum("Words found") { finds(it).size },
        sum("Words that count") { seat -> finds(seat).count { it.counts } },
        sum("Not words") { seat -> if (starts { it.finds != null }) after.madeUp(seat).size else 0 },
        most("Longest word") { seat -> finds(seat).filter { it.counts }.maxOfOrNull { it.word.length } },
        mostScored("Best round", BoggleState::scores),
        rounds = Rounds("round", points = BoggleState::scores) { starts { it.finds == null || it.isOver } },
    )

    /** All that [seat] found, as the time runs out, if it does. */
    private fun Change<BoggleState>.finds(seat: Seat) = if (starts { it.finds != null }) after.finds.orEmpty().filter { seat in it.by } else emptyList()

    private val BoggleState.seats get() = seats(scores.size)

    private val BoggleState.isAlone get() = scores.size == 1

    private val BoggleState.isLooking get() = tray.isNotEmpty() && finds == null

    private val BoggleState.isEveryoneDone get() = (done + out).size == scores.size

    /** The word that is read out, until all of them have been. */
    private val BoggleState.reading get() = finds?.getOrNull(beats / 2)

    private val BoggleState.isJudged get() = beats % 2 == 1

    /** Those that have been read out and judged. */
    private val BoggleState.judged get() = finds.orEmpty().take((beats + 1) / 2)

    private val BoggleState.jeered get() = reading?.takeIf { isJudged && !it.isReal }

    private val BoggleState.isWon get() = rules[pointsOption].let { it == ONE_ROUND || counted().values.max() >= it }

    private fun BoggleState.shaken(): List<LetterDie> {
        val random = Random(seed + shakes)

        return DICE.shuffled(random).map { die -> LetterDie(die.random(random).let { if (it == 'Q') "QU" else "$it" }, turns = if (rules[uprightOption]) 0 else random.nextInt(4)) }
    }

    private val Rules.tellAtOnce get() = this[realOption] || this[secondsOption] > 0

    /** What [seat] has on its list, and the slip it is told of, which may be there only for as long. */
    private fun BoggleState.paper(seat: Seat) = (found[seat].orEmpty() + listOfNotNull(slipOf(seat))).distinct()

    private fun BoggleState.slipOf(seat: Seat) = if (seat in slipping) slips.getValue(seat).last() else null

    /** All that [seat] wrote that is no word, once time is up. */
    private fun BoggleState.madeUp(seat: Seat) = slips[seat].orEmpty().toSet() + finds.orEmpty().filter { seat in it.by && !it.isReal }.map { it.word }

    /** Words are found faster than a line answers, so each move has a prompt and stands whatever else its player has done since, but for one that would now take off another word. */
    private fun BoggleState.looking(seat: Seat): List<Choice<BoggleState>> =
        found[seat].orEmpty().mapIndexedNotNull { at, word -> if (word in slips[seat].orEmpty()) null else remove(at).then(prompt = word) { removing(seat, word) } } +
            write.then(prompt = round) { writing(seat, it.text) } +
            listOfNotNull(if (seat in done) null else imDone.then(prompt = round) { copy(done = done + seat, slipping = slipping - seat) })

    private fun BoggleState.writing(seat: Seat, word: String): BoggleState {
        val isSlip = rules.tellAtOnce && !isReal(word, LetterGrid(tray))

        return copy(
            found = if (isSlip && rules[realOption]) found else found + (seat to (found[seat].orEmpty() + word).distinct()),
            slips = if (isSlip) slips + (seat to slips[seat].orEmpty() + word) else slips,
            slipping = if (isSlip) slipping + seat else slipping - seat,
        )
    }

    private fun BoggleState.removing(seat: Seat, word: String) = copy(found = found + (seat to found.getValue(seat) - word), slipping = slipping - seat)

    private fun BoggleState.counted() = scores.adding { points(it.single()) }

    private fun BoggleState.goingOn() =
        if (isWon) copy(scores = counted(), isOver = true)
        else BoggleState(rules, counted(), seed, shaker = seats.inTurnAfter(shaker).first(), shakes, round = round + 1)

    /** Everyone's together, from the shortest up, for the best to come last. */
    private fun BoggleState.finds(): List<Find> {
        val grid = LetterGrid(tray)
        val words = found.values.flatten().distinct().sortedWith(compareBy({ it.length }, { it }))

        return words.map { word -> Find(word, seats.filter { word in found[it].orEmpty() }, isReal(word, grid)) }
    }

    private fun isReal(word: String, grid: LetterGrid) = word in WordList && grid.path(word) != null

    private fun BoggleState.missed(): String? {
        val known = found.values.flatten()

        return LetterGrid(tray).words(write.least).firstOrNull { it !in known }
    }

    /** What [seat] has scored this round, from what has been read out of it so far. */
    internal fun BoggleState.points(seat: Seat) = judged.filter { seat in it.by }.sumOf { it.worth(rules) }

    private fun Find.strip(isJudged: Boolean, rules: Rules) = when {
        !isJudged -> Phrase(word, by.named, Paper.YELLOW)
        counts -> Phrase(word, "${by.named}: ${told(worth(rules))}", Paper.GREEN)
        isReal -> Phrase(word, "${by.named} ${if (by.size == 2) "both" else "all"} have it", Paper.WHITE, isCrossed = true)
        else -> Phrase(word, "${by.named}: not a word" + rules[penaltyOption].let { if (it == 0) "" else ", −${told(it)}" }, Paper.RED, isCrossed = true)
    }

    internal fun told(points: Int) = "${Count(points, "point", "points")}"

    private fun BoggleState.told(): Notice? = when {
        isOver -> scores.outcome().lastWord(with = "a score of ${scores.values.first().written}" + if (round > 1) " after $round rounds" else "")
        finds == null -> Notice("shakes the letters", shaker)
        beats == 0 -> Notice("Time's up!" + if (finds.isEmpty()) " Nobody found a word" else "", sound = Sound.TIME_UP)
        reading == null -> Notice(best())
        else -> jeered?.let { Notice("${it.word}? ${JEERS[(seed + round + beats / 2).mod(JEERS.size)].replace("%s", it.by.named)}", sound = Sound.JEER) }
    }

    /** What [seat] alone is told while it looks for words. */
    private fun BoggleState.told(seat: Seat): Notice? = when {
        // It is about to be up for all
        isEveryoneDone -> null
        seat in out -> Notice("Your time is up", sound = Sound.TIME_UP)
        else -> slipOf(seat)?.let { slip ->
            val cost = if (rules[secondsOption] > 0 && slips.getValue(seat).count { it == slip } == 1) ": ${rules[secondsOption]} seconds lost" else ""

            Notice("$slip isn't ${if (slip in WordList) "in the tray" else "a word"}$cost", sound = Sound.KNOCK)
        }
    }

    private fun BoggleState.best(): String {
        val (most, by) = seats.groupBy { points(it) }.maxBy { it.key }

        return when {
            most <= 0 -> "Nobody scores this round"
            isAlone -> "${by.named} scores $most"
            else -> "${by.named} ${if (by.size == 1) "has" else "have"} the most this round: $most"
        }
    }
}
