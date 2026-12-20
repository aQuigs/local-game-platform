package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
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
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What the table does now. */
enum class Phase {
    /** Everyone answers questions about themselves. */
    ABOUT,

    /** They read what to do, take the challenge, and then talk about how it went. */
    BRIEFING,
    CHALLENGE,
    TALK,

    /** Those still in answer questions about the Mole, and their thumbprints come up one by one. */
    QUIZ,
    PRINTS,

    /** Only one is left with the Mole, who is unmasked, then what was right in the last quiz is told, and then the money is counted. */
    UNMASKING,
    CONFESSING,
    MONEY,
    DONE,
}

data class MoleState(
    val seed: Long,
    val players: Int,
    val mole: Seat,
    val traits: List<Trait>,
    /** The challenges in the order that they come, and those that have, where the last may be under way. */
    val kinds: List<Kind>,
    val challenges: List<Challenge> = emptyList(),
    /** What everyone answered about themselves before the time was up, in the order of the traits. */
    val about: Map<Seat, List<Int>> = seats(players).associateWith { emptyList() },
    val phase: Phase = Phase.ABOUT,
    val ready: Set<Seat> = emptySet(),
    /** Who is safe from the next quiz. */
    val safe: Seat? = null,
    /** Those that have been, where the last may be under way. */
    val quizzes: List<Quiz> = emptyList(),
    /** Whose thumbprints come up after it and who of them goes home, from whoever knew the least, and how many times the screen has changed since the first came up, or since the Mole was unmasked. */
    val prints: List<Seat> = emptyList(),
    val leaving: List<Seat> = emptyList(),
    val shown: Int = 0,
    /** From the first to go home. */
    val out: List<Seat> = emptyList(),
    val notice: Notice? = null,
) {
    val left: List<Seat> get() = seats(players) - out.toSet()

    /** The one who is last against the Mole. */
    val last: Seat get() = left.first { it != mole }

    private val over get() = challenges.filter { it.isOver }
    val kept: Int get() = over.sumOf { it.cost }
    val pot: Int get() = over.size * WORTH - kept

    /** What the quizzes in which enough of them knew the Mole are worth. */
    val bonus: Int get() = quizzes.count { it.isFound(mole) } * BONUS
    val isWon: Boolean get() = pot + bonus > kept
}

/** What every quiz adds to the pot in which more than half of the others name the Mole, which nobody hears of until the end. */
internal const val BONUS = 5_000

/** The Mole, as it was on American television from 2001: challenges fill a pot while one player is secretly there to ruin them, and whoever knows the least about that one goes home. */
object TheMole : Stocked<MoleState> {
    override val name = "The Mole"
    override val players = 4..10
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.SHOWS
    override val inPlay = MidGame(30, deal = 1)
    override val wire = 70
    override val hasHands = true
    override val takesTurns = false
    // Each answers questions of their own, which every seat is shown under the same names, so what they agree on would tell when the slowest answered
    override val isWatched = false

    /** How many things everyone is asked about themselves, and how many questions a quiz has. */
    internal const val TRAITS = 5
    private const val QUESTIONS = 5

    private const val MOST_QUIZZES = 5

    /** How many thumbprints may turn out green before the one that doesn't. */
    private const val GREENS = 4

    /** Not the same word, or a late tap on the one would do for the other. */
    internal val iAmReady = Move.Say("Ready")
    internal val moveOn = Move.Say("Move on")

    internal fun answer(question: Int, index: Int) = PileId("answer$question-$index")

    override fun howToPlay(rules: Rules) = paragraphs(
        "One of you is the Mole, who secretly ruins the challenges. Everyone else tries to work out who that is, and to be the last one standing. Peek at your journal to see whether you're the Mole, and never show it to anyone.",
        "First, answer ${TRAITS.inWords} quick questions about yourself before the time is up. The quizzes ask what the Mole answered, so find out what everyone said. You may lie about yours out loud.",
        "Then come the challenges. Each can put ${WORTH.dollars} in the pot, and every mistake gives some of that to the Mole. The table tells you what to do, and what a mistake costs, before each one starts. Each has a time limit. In Order shows no clock, but it ends after 2 minutes. Anyone can make a mistake, so it may have been the Mole, or not.",
        "After each challenge, talk about who went wrong. It goes on once more than half of those still in are ready.",
        "From the second challenge on, a quiz follows: ${QUESTIONS.inWords} questions about the Mole. Answer them for whoever you think it is. Any that you don't answer in time are guessed for you. Then your thumbprints come up one by one. Green is safe, and red goes home. That's whoever knew the least, and if that's a tie, whoever finished later. The Mole takes the quiz too, but never goes home.",
        "If you've gone home, you still play the challenges. Everyone knows that you aren't the Mole, and you come out ahead of the Mole if the pot wins.",
        "Once only one player is left with the Mole, the Mole is unmasked, and you see what was right in the last quiz. Each quiz in which more than half of the others named the Mole adds ${BONUS.dollars} to the pot. If the pot is then more than what the Mole has, the last one standing wins. If not, the Mole wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): MoleState {
        val random = Random(seed)
        val rounds = quizzesFor(players) + 1
        val (offer, others) = Kind.entries.shuffled(random).partition { it == Kind.THE_OFFER }
        // By turns, so that none is played twice in a row
        val kinds = List(rounds - 1) { others[it % others.size] }

        return MoleState(
            random.nextLong(),
            players,
            mole = seats(players).random(random),
            traits = Trait.all.drawn(TRAITS, random, had) { it.ofYou },
            // Not before the last quiz, which would then be foregone
            kinds = random.nextInt(rounds - 1).let { kinds.take(it) + offer + kinds.drop(it) },
            notice = Notice("One of you is the Mole. Peek at your journal!"),
        )
    }

    override fun drew(dealt: MoleState) = dealt.traits.map { it.ofYou }

    override fun choices(state: MoleState, seat: Seat): List<Choice<MoleState>> = with(state) {
        when (phase) {
            Phase.ABOUT -> about.getValue(seat).size.let { at -> traits.getOrNull(at)?.let { trait -> answers(at, trait.answers) { telling(seat, it) } } }.orEmpty()
            Phase.BRIEFING, Phase.TALK -> if (seat in ready + out) emptyList() else listOf((if (phase == Phase.TALK) moveOn else iAmReady).then { gettingReady(seat) })
            Phase.CHALLENGE -> challenges.last().choices(seat).map { choice -> choice.move.then(choice.prompt) { facing(choice.effect(it)) } }
            Phase.QUIZ -> quizzes.last().run { answersOf(seat)?.let { given -> answers(given.size, questions[given.size].answers) { quizzed(answered(seat, it)) } } }.orEmpty()
            else -> emptyList()
        }
    }

    private fun answers(question: Int, answers: List<String>, chosen: (Int) -> MoleState) =
        answers.indices.map { index -> answer(question, index).let { Move.Flip(it, it) }.then { chosen(index) } }

    override fun onward(state: MoleState): MoleState? = with(state) {
        when (phase) {
            Phase.CHALLENGE -> challenges.last().run { if (isOver) talking() else onward()?.let { facing(it) } }
            Phase.PRINTS -> if (shown < prints.size * 2 - 1) showing(shown + 1) else sendingHome()
            Phase.UNMASKING -> copy(phase = Phase.CONFESSING, shown = 0, notice = Notice("was the Mole!", mole, Sound.CHEER))
            Phase.CONFESSING -> if (shown < quizzes.last().questions.lastIndex) copy(shown = shown + 1) else counting()
            Phase.MONEY -> copy(phase = Phase.DONE)
            else -> null
        }
    }

    override fun pause(state: MoleState) = when (state.phase) {
        Phase.CHALLENGE -> 2.seconds
        Phase.MONEY -> 8.seconds
        Phase.UNMASKING -> 5.seconds
        Phase.CONFESSING -> 4.seconds
        else -> 2.5.seconds
    }

    override fun timer(state: MoleState) = when (state.phase) {
        Phase.ABOUT -> 75.seconds
        Phase.CHALLENGE -> state.challenges.last().run { if (isOver) null else timer }
        Phase.QUIZ -> 90.seconds
        else -> null
    }

    override fun showsTimer(state: MoleState) = state.phase != Phase.CHALLENGE || state.challenges.last().showsTimer

    override fun timeUp(state: MoleState): MoleState = with(state) {
        when (phase) {
            Phase.ABOUT -> briefing()
            Phase.CHALLENGE -> drawing { facing(challenges.last().timeUp(it)) }
            else -> scored()
        }
    }

    override fun outcome(state: MoleState): Outcome? = with(state) {
        if (phase != Phase.DONE) null else Contenders(players, (if (isWon) listOf(mole) + out else out + last).map(::setOf)).outcome
    }

    /** Only the last one standing or the Mole goes home with anything. */
    override fun takings(state: MoleState) = with(state) {
        val (winner, sum) = if (isWon) last to pot + bonus else mole to kept

        Takings(seats(players).map { if (it == winner) sum else 0 })
    }

    override val stats: Stats<MoleState> = Stats(
        sum("Quiz answers right") { seat -> quiz?.rights(seat, after.mole) },
        count("Named the Mole") { seat -> quiz?.names(seat, after.mole) == true },
        sum("Suspected") { seat -> quiz?.run { (finished - seat).count { names(it, seat) } } },
        count("Took the offer") { seat -> starts { it.challenges.lastOrNull()?.safe == seat } },
        rounds = Rounds("challenge", label = "The pot, and what the Mole has", measure = Measure.DOLLARS, points = { state -> mapOf((seats(state.players) - state.mole).toSet() to state.pot, setOf(state.mole) to state.kept) }) { starts { it.phase == Phase.TALK } },
    )

    /** The one that is over with this, if one is. */
    private val Change<MoleState>.quiz get() = after.quizzes.lastOrNull()?.takeIf { before.phase == Phase.QUIZ && after.phase != Phase.QUIZ }

    override fun view(state: MoleState, seat: Seat): TableView = state.view(seat)

    internal fun quizzesFor(players: Int) = (players - 2).coerceAtMost(MOST_QUIZZES)

    private val Int.inWords get() = listOf("no", "one", "two", "three", "four", "five")[this]

    /** The [next] state, in which what is random is new each time. */
    private fun MoleState.drawing(next: MoleState.(Random) -> MoleState): MoleState = Random(seed).let { copy(seed = it.nextLong()).next(it) }

    /** With the one under way as it stands now. */
    private fun MoleState.facing(challenge: Challenge) = copy(challenges = challenges.dropLast(1) + challenge)

    private fun MoleState.telling(seat: Seat, answer: Int): MoleState {
        val next = copy(about = about + (seat to about.getValue(seat) + answer))

        return if (next.about.values.all { it.size == traits.size }) next.briefing() else next
    }

    /** With what there is to know of the next challenge dealt already. */
    private fun MoleState.briefing(): MoleState = drawing { random ->
        val next = kinds[challenges.size].start(seats(players), left, random)

        copy(phase = Phase.BRIEFING, ready = emptySet(), challenges = challenges + next, notice = Notice("Challenge ${challenges.size + 1}: ${next.title}"))
    }

    /** More than half of those still in are enough, so that nobody who is slow or gone holds up the rest. */
    private fun MoleState.gettingReady(seat: Seat): MoleState {
        val next = copy(ready = ready + seat)

        return when {
            next.ready.size * 2 <= left.size -> next
            phase == Phase.BRIEFING -> next.copy(phase = Phase.CHALLENGE, notice = Notice("Go!"))
            challenges.size == 1 -> next.briefing()
            else -> next.drawing { copy(phase = Phase.QUIZ, quizzes = quizzes + quiz(it), notice = Notice("What do you know about the Mole?")) }
        }
    }

    private fun MoleState.talking(): MoleState {
        val challenge = challenges.last()
        val said = if (challenge.cost == 0) Notice("All ${WORTH.dollars} go in the pot!", sound = Sound.CHEER) else Notice("That's ${challenge.cost.dollars} for the Mole")

        return copy(phase = Phase.TALK, ready = emptySet(), safe = safe ?: challenge.safe, notice = said)
    }

    /** Two questions about what has happened and two about what everyone still in said of themselves, as far as there are any, and then the one that matters. Those that tell nobody apart come last, and before them those asked before. */
    private fun MoleState.quiz(random: Random): Quiz {
        val asked = quizzes.flatMap { it.questions }.map { it.about to it.words }

        fun chosen(questions: List<Question>) = questions.shuffled(random).sortedWith(compareBy({ !it.isTelling }, { it.about to it.words in asked }))

        val seen = chosen(challenges.flatMapIndexed { index, each -> each.questions(left).map { it.copy(about = "Challenge ${index + 1}, ${each.title}") } })
        val told = chosen(traits.take(left.minOf { about.getValue(it).size }).mapIndexed { index, trait -> Question(trait.ofTheMole, trait.answers, left.associateWith { about.getValue(it)[index] }, "About the Mole") })
        val some = (seen.take(2) + told.take(2) + seen.drop(2) + told.drop(2)).sortedBy { !it.isTelling }.take(QUESTIONS - 1)

        return Quiz(some + Question.who("Who is the Mole?", left).copy(about = "Last question"), left.associateWith { emptyList() })
    }

    private fun MoleState.quizzed(quiz: Quiz): MoleState = copy(quizzes = quizzes.dropLast(1) + quiz).let { if (quiz.isOver) it.scored() else it }

    /** With thumbprints to come up in any order, until everyone who goes home has. */
    private fun MoleState.scored(): MoleState = drawing { random ->
        val many = if (quizzes.size <= players - 2 - quizzesFor(players)) 2 else 1
        val leaving = quizzes.last().guessed(random).fromTheLowest(left.shuffled(random) - setOfNotNull(mole, safe), mole).take(many)
        val order = left.shuffled(random).dropLastWhile { it !in leaving }

        copy(phase = Phase.PRINTS, leaving = leaving, prints = order - (order - leaving.toSet()).drop(GREENS).toSet(), safe = null).showing(0)
    }

    private fun MoleState.showing(now: Int): MoleState {
        val seat = prints[now / 2]

        return copy(shown = now, notice = if (now % 2 == 0) Notice("Accessing the results of ${seat.named}…") else if (seat in leaving) Notice("is going home", seat, Sound.BUST) else Notice("is safe", seat))
    }

    private fun MoleState.sendingHome(): MoleState {
        val next = copy(out = out + leaving)

        return if (next.left.size > 2) next.briefing() else next.copy(phase = Phase.UNMASKING, notice = Notice("The Mole is…", sound = Sound.KNOCK))
    }

    private fun MoleState.counting() = copy(
        phase = Phase.MONEY,
        notice = if (isWon) Notice("wins ${(pot + bonus).dollars}! The Mole was ${mole.named}.", last, Sound.CHEER) else Notice("was the Mole, and got away with ${kept.dollars}!", mole, Sound.BUST),
    )
}
