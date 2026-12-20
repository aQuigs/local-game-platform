package com.sqftware.gamenight.games.familyfeud

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.GameCategory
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
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

enum class Family(val word: String, val sign: String) {
    RED("Red", "🔴"),
    BLUE("Blue", "🔵"),
    ;

    val other: Family get() = entries[1 - ordinal]
}

/** What the table waits for. */
enum class Phase {
    /** For everyone to see who is in their family. */
    MEETING,

    /** For everyone to read the survey before anyone can buzz. */
    READING,
    BUZZING,

    /** For the answer of one at the podium. */
    FACING,

    /** For whoever won the podium to play or pass. */
    CHOOSING,
    PLAYING,
    STEALING,

    /** For the survey to say whether the last answer is up there, and then for everyone to see that. */
    HEARD,
    JUDGED,

    /** For the rest of the board to open, and then for the family with the points to say if they are theirs. */
    OPENING,
    SETTLED,

    /** In Fast Money: for someone to go, for them to get ready, and for their answers. */
    PAIRING,
    READY,
    RUSHING,

    /** For those to open, and then for the other family to say if they come to enough. */
    TALLYING,
    ASKED,

    /** The winners have been told. */
    DONE,
}

/** What someone typed, which is nothing if their time ran out, and [at] which place among the answers it is, if any. */
data class Said(val text: String, val at: Int?) {
    /** Whether it may have been right all the same. */
    val isArguable: Boolean get() = at == null && text.isNotEmpty()
}

data class Round(
    /** What was said so far, and by which family. */
    val said: List<Pair<Family, Said>> = emptyList(),
    /** Who is to answer, or to play or pass. */
    val turn: Seat? = null,
    /** The family that plays the board, once that is known. */
    val playing: Family? = null,
    val strikes: Int = 0,
    val bank: Int = 0,
    val open: Set<Int> = emptySet(),
    val winner: Family? = null,
) {
    /** What the family without the points said that was not up there. */
    val missed: List<Said> get() = said.filter { (by, said) -> by == winner?.other && said.isArguable }.map { it.second }
}

data class FastMoney(
    val players: List<Seat> = emptyList(),
    /** What they said, by its place: the first player's answer to each survey, and after those the second's. */
    val said: Map<Int, Said> = emptyMap(),
    /** The surveys that whoever is up has yet to answer, the one at hand first. */
    val left: List<Int> = emptyList(),
    /** How many of the places have opened. */
    val opened: Int = 0,
    val isWon: Boolean = false,
)

data class FeudState(
    val rounds: List<Survey>,
    val finals: List<Survey>,
    /** Each family as it stands in line. */
    val lines: Map<Family, List<Seat>>,
    val phase: Phase = Phase.MEETING,
    val number: Int = 0,
    val scores: Map<Family, Int> = Family.entries.associateWith { 0 },
    val round: Round = Round(),
    val fast: FastMoney = FastMoney(),
    /** Whether what was just typed has been said before, so that its player is to say another. */
    val isAgain: Boolean = false,
    val notice: Notice = Notice("Meet the families"),
) {
    val survey: Survey get() = rounds[number]

    /** The family with the most points, or null while they are even. */
    val ahead: Family? get() = Family.entries.singleOrNull { scores.getValue(it) == scores.values.max() }

    /** What has opened in Fast Money comes to. */
    val total: Int get() = (0 until fast.opened).sumOf(::pointsOf)

    /** Of the answer at a [place] of Fast Money. */
    fun pointsOf(place: Int): Int = fast.said[place]?.at?.let { finals[place % finals.size].answers[it].points } ?: 0

    fun familyOf(seat: Seat): Family = lines.entries.first { seat in it.value }.key

    /** Who stands at the podium for [family], the next of them each round, or after so many more [misses]. */
    fun podium(family: Family, misses: Int = 0): Seat = lines.getValue(family).let { it[(number + misses) % it.size] }

    fun isTyping(seat: Seat): Boolean = when (phase) {
        Phase.FACING, Phase.PLAYING -> seat == round.turn
        Phase.STEALING -> familyOf(seat) != round.playing
        Phase.RUSHING -> seat == fast.players.last()
        else -> false
    }
}

/** Family Feud, as on US television: two families guess what 100 people said, and the winners play Fast Money. */
object FamilyFeud : Stocked<FeudState> {
    override val name = "Family Feud"
    override val players = 4..10
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.SHOWS
    override val inPlay get() = recorded
    override val wire = 67
    override val hasHands = false
    override val takesTurns = false

    /** How many times its points each round is worth. */
    internal val times = listOf(1, 1, 2, 3)
    internal const val STRIKES = 3
    internal const val ENOUGH = 200

    /** In dollars, for the whole family: what Fast Money wins, or each of its points where it is not won. */
    private const val FAST_PRIZE = 20_000
    private const val FAST_POINT = 5

    /** As little as anyone could call close to that. */
    private const val CLOSE = 150
    private const val GOAL = 300
    private const val FAST = 5

    private val TO_ANSWER = 20.seconds
    private val TO_AGREE = 30.seconds
    private val RUSHES = listOf(50.seconds, 60.seconds)

    internal val asked = PileId("question")
    internal val begin = Move.Say("Start")
    internal val buzz = Move.Say("Buzz in", at = listOf(asked))
    internal val play = Move.Say("Play")
    internal val pass = Move.Say("Pass")
    internal val answer = Move.Write("Answer", 1, 40, spaced = true, signs = "1234567890")
    internal val keep = Move.Say("Keep the points")
    internal val give = Move.Say("Give them the points")
    internal val goes = listOf(Move.Say("I'll go first"), Move.Say("I'll go second"))
    internal val enough = Move.Say("Close enough!")
    internal val short = Move.Say("That's it")

    /** Each a move of its own, or a second tap would answer the next one too. */
    internal fun answer(number: Int) = answer.copy(word = "Answer ${number + 1}")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Two families guess what 100 people said in a survey. The more of them said it, the more points it's worth. The surveys are made up, and the points are our guess at what 100 Americans would say.",
        "One from each family comes to the podium. Whoever buzzes in first answers first. The top answer wins the podium, or else the higher of the two. If neither is up there, the rest of you answer in turn, one family and then the other, and the first answer that's up there wins it. The winner decides: their family plays the board, or passes it to the other.",
        "The family that plays answers one at a time, with ${TO_ANSWER.inWholeSeconds} seconds each. No helping! An answer that isn't up there is a strike.",
        "Find every answer, and the points are yours. But after $STRIKES strikes, the other family can steal them with one answer. They talk it over, and the first of them to send one speaks for them all.",
        "Once the board is open, the family with the points can give them up, if the others said something that should have counted.",
        "There are ${times.size} rounds. Round 3 is worth double, and round 4 triple. The first family to $GOAL wins, or whoever is ahead after the last.",
        "Two of the winners then play Fast Money: $FAST surveys in ${RUSHES[0].inWholeSeconds} seconds for one, and the same $FAST in ${RUSHES[1].inWholeSeconds} for the other, who can't give the same answers. With $ENOUGH points together, they win that too.",
    )

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): FeudState {
        val random = Random(seed)
        val surveys = Survey.all.drawn(times.size + FAST, random, had) { it.ask }

        return FeudState(surveys.take(times.size), surveys.drop(times.size), seats(players).shuffled(random).groupBy { Family.entries[it.index % 2] })
    }

    override fun teams(players: Int, rules: Rules) = Teams(Family.entries.map { it.word }, most = players - 2)

    override fun teamed(state: FeudState, teams: List<Int>) = state.copy(lines = state.lines.values.flatten().groupBy { Family.entries[teams[it.index]] })

    override fun drew(dealt: FeudState) = (dealt.rounds + dealt.finals).map { it.ask }

    override fun choices(state: FeudState, seat: Seat): List<Choice<FeudState>> = with(state) {
        val family = familyOf(seat)

        when (phase) {
            Phase.MEETING -> listOf(begin.then { reading(0) })
            Phase.BUZZING if seat == podium(family) -> listOf(buzz.then(prompt = number) { facing(seat, Notice("buzzes in!", seat, Sound.KNOCK)) })
            Phase.CHOOSING if seat == round.turn -> listOf(play.then { playing(family) }, pass.then { playing(family.other) })
            Phase.SETTLED if family == round.winner -> listOf(keep.then { nextUp() }, give.then { given() })
            Phase.PAIRING if family == ahead && seat !in fast.players -> listOf(goes[fast.players.size].then { going(seat) })
            Phase.RUSHING if isTyping(seat) -> listOfNotNull(
                answer(fast.left.first()).then { rushed(it.text) },
                pass.then { copy(fast = fast.copy(left = fast.left.drop(1) + fast.left.first()), isAgain = false) }.takeIf { fast.left.size > 1 },
            )
            Phase.ASKED if family != ahead -> listOf(short.then { done(isWon = false) }, enough.then { done(isWon = true) })
            else -> if (isTyping(seat)) listOf(answer.then { answered(seat, it.text) }) else emptyList()
        }
    }

    override fun isContested(state: FeudState) = state.phase == Phase.BUZZING

    override fun onward(state: FeudState): FeudState? = with(state) {
        when (phase) {
            Phase.READING -> copy(phase = Phase.BUZZING)
            Phase.HEARD -> judged()
            Phase.JUDGED -> next()
            // From the bottom up
            Phase.OPENING -> (survey.answers.indices - round.open).maxOrNull()?.let { copy(round = round.copy(open = round.open + it)) } ?: copy(phase = Phase.SETTLED)
            Phase.SETTLED -> if (round.missed.isEmpty()) nextUp() else null
            Phase.READY -> copy(phase = Phase.RUSHING)
            Phase.TALLYING -> tallied()
            else -> null
        }
    }

    override fun pause(state: FeudState): Duration = when (state.phase) {
        Phase.READING -> 1500.milliseconds + 1.seconds * state.survey.ask.length / 18
        Phase.HEARD, Phase.OPENING -> 1.seconds
        Phase.TALLYING -> 1500.milliseconds
        Phase.READY -> 3.seconds
        Phase.SETTLED -> 4.seconds
        else -> 2.seconds
    }

    /** No two that follow each other last as long, or the second would have only what the first left of it. */
    override fun timer(state: FeudState): Duration? = when (state.phase) {
        Phase.BUZZING -> 10.seconds
        Phase.FACING, Phase.PLAYING -> TO_ANSWER
        Phase.CHOOSING -> 15.seconds
        Phase.STEALING, Phase.ASKED -> TO_AGREE
        Phase.SETTLED -> TO_AGREE.takeIf { state.round.missed.isNotEmpty() }
        Phase.PAIRING -> 25.seconds
        Phase.RUSHING -> RUSHES[state.fast.players.lastIndex]
        else -> null
    }

    override fun timeUp(state: FeudState): FeudState = with(state) {
        when (phase) {
            Phase.BUZZING -> won(null)
            Phase.CHOOSING -> playing(familyOf(checkNotNull(round.turn)))
            Phase.SETTLED -> nextUp()
            Phase.PAIRING -> going(lines.getValue(checkNotNull(ahead)).first { it !in fast.players })
            Phase.RUSHING -> rushOver(Notice("Time's up!", sound = Sound.TIME_UP))
            Phase.ASKED -> done(isWon = false)
            else -> copy(round = round.copy(said = round.said + ((round.turn?.let(::familyOf) ?: checkNotNull(round.playing).other) to Said("", at = null)))).judged()
        }
    }

    override fun outcome(state: FeudState): Outcome? = with(state) {
        if (phase != Phase.DONE) null else lines.values.wonBy(ahead?.let(lines::getValue) ?: lines.values.flatten())
    }

    override fun takings(state: FeudState) = with(state) {
        val prize = if (fast.isWon) FAST_PRIZE else total * FAST_POINT

        Takings(seats(lines.values.sumOf { it.size }).map { seat -> familyOf(seat).takeIf { it == ahead }?.let { prize / lines.getValue(it).size } ?: 0 })
    }

    override val stats: Stats<FeudState> = Stats(
        count("Good answers") { seat -> said(seat)?.at != null },
        count("Top answers") { seat -> said(seat)?.at == 0 },
        count("Strikes") { seat -> after.round.strikes > before.round.strikes && before.round.turn == seat },
        count("Podiums won") { seat -> starts { it.phase == Phase.CHOOSING } && after.round.turn == seat },
        count("Steals") { seat -> before.phase == Phase.STEALING && said(seat)?.at != null },
        most("Fast Money") { seat -> after.fast.players.indexOf(seat).takeIf { it >= 0 }?.let { player -> after.finals.indices.sumOf { after.pointsOf(player * after.finals.size + it) } } },
        rounds = Rounds("round", points = { state -> state.lines.entries.associate { (family, line) -> line.toSet() to state.scores.getValue(family) } }) { before.phase == Phase.SETTLED && after.phase != Phase.SETTLED },
    )

    /** What [seat] answers to the survey with this, if it does. */
    private fun Change<FeudState>.said(seat: Seat): Said? = after.round.said.takeIf { this.seat == seat && it.size > before.round.said.size }?.last()?.second

    override fun view(state: FeudState, seat: Seat): TableView = state.view(seat)

    private fun FeudState.reading(number: Int): FeudState {
        val next = copy(phase = Phase.READING, number = number, round = Round())
        val worth = listOf("", "", ", for double points", ", for triple points")[number]

        return next.copy(notice = Notice("Round ${number + 1}$worth: ${next.podium(Family.RED).named} against ${next.podium(Family.BLUE).named}"))
    }

    private fun FeudState.facing(seat: Seat, notice: Notice) = copy(phase = Phase.FACING, round = round.copy(turn = seat), notice = notice)

    private fun FeudState.answered(seat: Seat, text: String): FeudState {
        val at = survey.find(text)

        return if (at in round.open) {
            copy(isAgain = true, notice = Notice("“$text” is up there already."))
        } else {
            copy(phase = Phase.HEARD, round = round.copy(said = round.said + (familyOf(seat) to Said(text, at))), isAgain = false, notice = Notice("says “$text”. Survey says…", seat))
        }
    }

    private fun FeudState.judged(): FeudState {
        val (by, said) = round.said.last()
        val (text, at) = said
        val isTheirs = by == round.playing
        val now = when {
            at == null -> round.copy(strikes = round.strikes + if (isTheirs) 1 else 0)
            round.playing == by.other -> round.copy(open = round.open + at)
            else -> round.copy(open = round.open + at, bank = round.bank + survey.answers[at].points * times[number])
        }
        val told = when {
            at == 0 -> "The top answer!"
            at != null -> "Number ${at + 1}!"
            isTheirs -> "Strike ${now.strikes}!"
            else -> "It isn't up there."
        }

        return copy(phase = Phase.JUDGED, round = now, isAgain = false, notice = Notice(if (text.isEmpty()) "Time's up. $told" else told, sound = if (at == null) Sound.BUST else Sound.CHEER.takeIf { at == 0 }))
    }

    /** Once everyone has seen how the last answer did. */
    private fun FeudState.next(): FeudState {
        val (by, said) = round.said.last()
        val playing = round.playing

        return when {
            playing == null -> faced()
            by != playing -> won(if (said.at == null) playing else by)
            round.open.size == survey.answers.size -> won(playing)
            round.strikes == STRIKES -> copy(phase = Phase.STEALING, round = round.copy(turn = null), notice = Notice("${playing.other.word} can steal. Talk it over!"))
            else -> up(checkNotNull(round.turn))
        }
    }

    /** Once the first two have both missed, whoever is next is right with any answer that is up there. */
    private fun FeudState.faced(): FeudState {
        val best = round.open.minOrNull()
        val isFirst = round.said.size == 1

        return when {
            best == 0 || best != null && !isFirst -> round.said.indexOfFirst { (_, said) -> said.at == best }.let { podium(round.said[it].first, misses = it / 2) }.let { copy(phase = Phase.CHOOSING, round = round.copy(turn = it), notice = Notice("wins the podium. Play or pass?", it)) }
            round.said.size < lines.values.maxOf { it.size } * 2 -> podium(round.said.last().first.other, misses = round.said.size / 2).let { facing(it, Notice(if (best == null) "can win it with any answer" else "can win it with a higher answer", it)) }
            else -> won(null)
        }
    }

    private fun FeudState.playing(family: Family) = copy(round = round.copy(playing = family)).up(podium(family, misses = (round.said.size - 1) / 2))

    /** The one who stands after [last] answers next. */
    private fun FeudState.up(last: Seat): FeudState {
        val line = lines.getValue(familyOf(last))
        val next = line[(line.indexOf(last) + 1) % line.size]

        return copy(phase = Phase.PLAYING, round = round.copy(turn = next), notice = Notice("is up", next))
    }

    private fun FeudState.won(winner: Family?): FeudState {
        val told = if (winner == null) "Nobody scores." else if (winner == round.playing) "${winner.word} wins ${round.bank}!" else "${winner.word} steals ${round.bank}!"

        return copy(phase = Phase.OPENING, scores = scores.paid(winner, round.bank), round = round.copy(turn = null, winner = winner), notice = Notice(told, sound = Sound.CHEER.takeIf { winner != null }))
    }

    private fun Map<Family, Int>.paid(family: Family?, points: Int) = mapValues { (each, score) -> if (each == family) score + points else score }

    /** All that was in the bank goes to the others, who have nothing to argue about then. */
    private fun FeudState.given(): FeudState {
        val winner = checkNotNull(round.winner)

        return copy(scores = scores.paid(winner, -round.bank).paid(winner.other, round.bank), round = round.copy(winner = winner.other, said = emptyList()), notice = Notice("${winner.word} gives ${winner.other.word} the ${round.bank}."))
    }

    private fun FeudState.nextUp(): FeudState = when {
        number < rounds.lastIndex && scores.values.max() < GOAL -> reading(number + 1)
        ahead == null -> done(isWon = false)
        else -> copy(phase = Phase.PAIRING, notice = Notice("${ahead?.word} wins, and plays Fast Money! Who goes first?"))
    }

    private fun FeudState.going(seat: Seat): FeudState {
        val lasts = RUSHES[fast.players.size].inWholeSeconds

        return copy(phase = Phase.READY, fast = fast.copy(players = fast.players + seat, left = finals.indices.toList()), notice = Notice("has $lasts seconds. Get ready!", seat))
    }

    private fun FeudState.rushed(text: String): FeudState {
        val number = fast.left.first()
        val place = fast.players.lastIndex * finals.size + number
        val at = finals[number].find(text)
        val before = fast.said[place - finals.size]
        val now = fast.copy(said = fast.said + (place to Said(text, at)), left = fast.left.drop(1))

        return when {
            before != null && before.at == at && (at != null || before.text.plain == text.plain) -> copy(isAgain = true)
            now.left.isEmpty() -> copy(fast = now).rushOver(Notice("All $FAST answered!"))
            else -> copy(fast = now, isAgain = false)
        }
    }

    private fun FeudState.rushOver(said: Notice): FeudState {
        val isFirst = fast.players.size == 1

        return copy(phase = if (isFirst) Phase.PAIRING else Phase.TALLYING, isAgain = false, notice = said.copy(text = "${said.text} ${if (isFirst) "Who goes second?" else "Survey says…"}"))
    }

    private fun FeudState.tallied(): FeudState {
        val next = copy(fast = fast.copy(opened = fast.opened + 1))
        val isWon = total >= ENOUGH

        return when {
            fast.opened < fast.players.size * finals.size -> next.copy(notice = Notice("${next.total} points", sound = Sound.CHEER.takeIf { !isWon && next.total >= ENOUGH }))
            !isWon && total >= CLOSE && fast.said.values.any { it.isArguable } -> copy(phase = Phase.ASKED, notice = Notice("$total points. ${ahead?.other?.word}, is that close enough?"))
            else -> done(isWon)
        }
    }

    private fun FeudState.done(isWon: Boolean) =
        copy(phase = Phase.DONE, fast = fast.copy(isWon = isWon), notice = Notice(ahead?.let { "${it.word} wins the game${if (isWon) ", and Fast Money too!" else "!"}" } ?: "It's a tie!"))
}
