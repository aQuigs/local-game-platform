package com.sqftware.gamenight.games.catchphrase

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** The two sides, in the colors of their movers. */
enum class Team(val title: String, val sign: String, picture: Int) {
    TEAL("Teal", "🟢", 30),
    PURPLE("Purple", "🟣", 31);

    val mover = Token(picture, title)
    val other get() = entries[1 - ordinal]
}

/** The timer ticks every so many milliseconds, for any of these [seconds], and then faster. */
enum class Pace(val ticks: Int, val seconds: IntRange) {
    SLOW(470, 14..34),
    MEDIUM(295, 8..14),
    FAST(197, 4..12),
}

/** Everyone looks at the board, or the holder of the disc is to press for a word, gets it said, or hears the others' one guess at it. */
enum class Stage { BOARD, READY, CLUES, STEAL }

data class CatchPhraseState(
    val rules: Rules,
    /** Of each seat in turn. */
    val teams: List<Team>,
    val seed: Long,
    /** The team that has the disc. */
    val turn: Team,
    /** How often each has had it, which says whose turn it is to. */
    val held: Map<Team, Int> = Team.entries.associateWith { 0 },
    /** The space that each is on. */
    val spaces: Map<Team, Int> = Team.entries.associateWith { 0 },
    val round: Int = 0,
    /** How many words have been in the window. */
    val words: Int = 0,
    val stage: Stage = Stage.BOARD,
    /** How the timer ticks, while it does. */
    val pace: Pace? = null,
    val said: Notice? = null,
) {
    val holder get() = membersOf(turn).let { it[held.getValue(turn) % it.size] }

    val word get() = WORDS.shuffled(Random(seed))[(words - 1) % WORDS.size].uppercase()

    val hasWinner get() = CatchPhrase.FINISH in spaces.values

    fun teamOf(seat: Seat) = teams[seat.index]

    fun membersOf(team: Team) = seats(teams.size).filter { teamOf(it) == team }
}

/** Catch Phrase: two teams pass a disc back and forth as each gets its word said, and the one left with it when the timer goes off loses the round. */
object CatchPhrase : Game<CatchPhraseState> {
    internal const val FINISH = 7

    val skips = RuleOption.Switch("catchPhrase.skips", "Skip a word", default = false)

    override val name = "Catch Phrase"
    override val players = 4..16
    override val options = listOf(skips)
    override val category = GameCategory.WORDS
    override val inPlay = MidGame(12, deal = 1)
    override val hasHands = true
    // Whoever holds the phone has the disc, and its window is blank until they press for a word
    override val isPeeked = false
    // The first with a timer that only ticks
    override val wire = 75

    override fun howToPlay(rules: Rules) = paragraphs(
        "Get your team to say the word on the disc, then pass it on. Don't be stuck with it when the timer goes off! On one phone, every other player is on your team.",
        "When you have the disc, press its green button for a word. Use any gesture and say almost anything, but don't rhyme with the word, give its first letter, or say any part of it." +
            if (rules[skips]) " If you don't like a word, press again for another." else "",
        "Guess out loud! Once your team says the word, tap \"They got it!\" and the disc goes to the other team.",
        "The timer ticks faster and faster, but nobody knows when it'll go off. The team without the disc then moves ahead a space and gets one guess at the word. If it's right, they move ahead again.",
        "If the other team breaks a rule, touch the timer to stop it. Your team moves ahead a space, and the round is over.",
        "The team that lost the round starts the next one. The first team to reach Finish, $FINISH spaces ahead, wins.",
    )

    internal val button = PileId("button")
    internal val clock = PileId("timer")

    internal fun window(holder: Seat) = PileId("window", holder)
    internal fun space(number: Int) = PileId("space $number")

    internal val press = Move.Say("New word", at = listOf(button))
    internal val gotIt = Move.Say("They got it!")
    internal val ownUp = Move.Say("We broke a rule")
    internal val stop = Move.Say("Stop! Broke a rule", at = listOf(clock))
    internal val guessed = Move.Say("They guessed it")
    internal val missed = Move.Say("They missed")

    override fun start(players: Int, rules: Rules, seed: Long) = CatchPhraseState(rules, List(players) { Team.entries[it % 2] }, seed, Team.entries.random(Random(seed)))

    override fun teams(players: Int, rules: Rules) = Teams(Team.entries.map { it.title }, most = players - 2)

    override fun teamed(state: CatchPhraseState, teams: List<Int>) = state.copy(teams = teams.map(Team.entries::get))

    override fun choices(state: CatchPhraseState, seat: Seat): List<Choice<CatchPhraseState>> {
        val pressing = press.then { state.copy(words = state.words + 1, stage = Stage.CLUES, pace = state.pace ?: Pace.SLOW) }

        return when {
            seat != state.holder -> if (state.pace == null || state.teamOf(seat) == state.turn) emptyList() else listOf(stop.then { state.stopped() })
            state.stage == Stage.READY -> listOf(pressing)
            state.stage == Stage.CLUES -> listOfNotNull(ownUp.then { state.stopped() }, pressing.takeIf { state.rules[skips] }, gotIt.then { state.passed() })
            else -> listOf(guessed.then { state.ahead().ended("${state.turn.other.title} got it") }, missed.then { state.ended("${state.turn.other.title} missed") })
        }
    }

    override fun waitingOn(state: CatchPhraseState, able: Set<Seat>) = able.filterTo(mutableSetOf()) { it == state.holder }

    override fun timer(state: CatchPhraseState) = state.pace?.run { seconds.random(Random(state.seed + state.round * Pace.entries.size + ordinal)).seconds }

    override fun showsTimer(state: CatchPhraseState) = false

    override fun timeUp(state: CatchPhraseState): CatchPhraseState {
        val next = Pace.entries.getOrNull(checkNotNull(state.pace).ordinal + 1)
        val scored = state.ahead()

        return when {
            next != null -> state.copy(pace = next)
            state.stage == Stage.READY || scored.hasWinner -> scored.ended("Time's up", Sound.BUZZER)
            else -> scored.copy(stage = Stage.STEAL, pace = null, said = Notice("Time's up! ${state.turn.other.title} has one guess", sound = Sound.BUZZER))
        }
    }

    override fun onward(state: CatchPhraseState) = if (state.stage == Stage.BOARD) state.copy(stage = Stage.READY, said = null) else null

    override fun pause(state: CatchPhraseState) = 3.seconds

    override fun view(state: CatchPhraseState, seat: Seat): TableView {
        val hasDisc = seat == state.holder && state.stage != Stage.BOARD

        return TableView(
            if (hasDisc) disc(state) else score(state),
            state.said ?: Notice("has the disc", state.holder),
            seats(state.teams.size).map { Fact(state.teamOf(it).sign, seats = setOf(it)) } + Team.entries.map { Fact("${it.sign} ${it.title}", "${state.spaces.getValue(it)} of $FINISH") },
            board = if (hasDisc) PrintedBoard.DISC else PrintedBoard.HORSESHOE,
            ticks = state.pace?.ticks,
        )
    }

    override fun outcome(state: CatchPhraseState) = Team.entries.map(state::membersOf).wonBy(Team.entries.filter { state.spaces[it] == FINISH }.flatMap(state::membersOf))

    override val stats: Stats<CatchPhraseState> = Stats(
        count("Words got across") { seat -> moveOf(seat) == gotIt },
        count("Stuck with it") { seat -> isBuzzed && before.holder == seat },
        count("Rules broken") { seat -> (move == ownUp || move == stop) && before.holder == seat },
        count("Words stolen") { seat -> move == guessed && before.teamOf(seat) == before.turn.other },
        rounds = Rounds("round", label = "Spaces along", points = { state -> Team.entries.associate { state.membersOf(it).toSet() to state.spaces.getValue(it) } }) { after.round > before.round },
        totals = listOf(Total("word") { after.words - before.words }),
    )

    private val Change<CatchPhraseState>.isBuzzed get() = move == null && before.pace != null && after.pace == null

    /** With the next of the team's players to have the disc, for when the team has it again. */
    private fun CatchPhraseState.handedOn() = copy(held = held + (turn to held.getValue(turn) + 1))

    private fun CatchPhraseState.passed() = handedOn().copy(turn = turn.other, stage = Stage.READY).run { copy(said = Notice("It was $word. ${holder.named} has the disc")) }

    /** With the team that is not stuck with the disc a space ahead. */
    private fun CatchPhraseState.ahead() = copy(spaces = spaces + (turn.other to spaces.getValue(turn.other) + 1))

    private fun CatchPhraseState.stopped() = ahead().ended("${turn.title} broke a rule")

    private fun CatchPhraseState.ended(why: String, sound: Sound? = null): CatchPhraseState {
        val told = listOfNotNull(why, "It was $word".takeIf { stage != Stage.READY }, "${turn.other.title} wins!".takeIf { hasWinner })

        return handedOn().copy(round = round + 1, stage = Stage.BOARD, pace = null, said = Notice(told.joinToString(". "), sound = sound))
    }

    private fun disc(state: CatchPhraseState) = listOf(
        Panel(PanelMake.WINDOW, if (state.stage == Stage.READY) "" else state.word).at(bare(26, 41, 65, 9), window(state.holder), "Window"),
        PileView(button, "Green button", PileLayout.STACK, emptyList(), bare(106, 50, 12, 25), kind = PieceKind.PANEL),
    )

    /** The middle of each space of the printed track. */
    private val track = listOf(98 to 30, 94 to 44, 82 to 59, 66 to 66, 46 to 63, 31 to 51, 24 to 33, 24 to 12)

    private fun score(state: CatchPhraseState) = track.mapIndexed { number, (x, y) ->
        val label = if (number == 0) "Start" else if (number == FINISH) "Finish" else "Space $number"

        PileView(space(number), label, PileLayout.SPREAD, Team.entries.filter { state.spaces[it] == number }.map { it.mover }, bare(x - 10, y - 5, 20, 10), kind = PieceKind.TOKEN)
    } + Panel(PanelMake.TIMER).at(bare(40, 81, 40, 41), clock, "Timer")
}
