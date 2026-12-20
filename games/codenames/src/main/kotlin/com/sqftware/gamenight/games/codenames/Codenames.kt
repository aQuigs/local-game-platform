package com.sqftware.gamenight.games.codenames

import com.sqftware.gamenight.table.Agent
import com.sqftware.gamenight.table.Badge
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

enum class Team(val agent: Agent, val word: String, val sign: String) {
    RED(Agent.RED, "Red", "🔴"),
    BLUE(Agent.BLUE, "Blue", "🔵"),
    ;

    val other: Team get() = entries[1 - ordinal]
}

private val Agent.team get() = Team.entries.find { it.agent == this }

/** What the table waits for. */
sealed interface Stage {
    /** For each team to have the spymaster it wants. */
    data object Leading : Stage

    /** For its spymaster to think of a clue, and say how many words it fits. */
    data object Clue : Stage

    /** For the spymaster to type it, or to say it aloud. One that they typed may have been refused. */
    data class Wording(val clue: Int?, val isRefused: Boolean = false) : Stage

    /** For the team to guess by a clue for so many words, or where [clue] is null for any number of them, and by its [word] unless that was said aloud. They have [guessed] so many times by it, and do so at least once. */
    data class Guessing(val clue: Int?, val word: String? = null, val guessed: Int = 0) : Stage {
        /** How many more times they may, or null if as often as they like: a clue for no words tells them only what to avoid. */
        val left: Int? get() = clue?.takeIf { it > 0 }?.let { it + 1 - guessed }
    }

    /** For everyone to see whose the word [at] that place is, which was guessed [during] a turn. */
    data class Touched(val at: Int, val during: Guessing) : Stage

    /** For everyone to see why, and then the key. */
    data class Won(val by: Team, val isKeyShown: Boolean = false) : Stage
}

data class CodenamesState(
    /** In rows, and whose each of them is. */
    val words: List<String>,
    val key: List<Agent>,
    val turn: Team,
    /** Those of each team, the spymaster first. */
    val teams: Map<Team, List<Seat>>,
    val stage: Stage = Stage.Leading,
    /** The places of the words that have been guessed, in turn. */
    val covered: List<Int> = emptyList(),
    val notice: Notice? = null,
)

/** Codenames: each team finds its own words among those on the table, by clues that its spymaster gives. */
object Codenames : Game<CodenamesState> {
    override val name = "Codenames"
    // The first to show what is typed over a board
    override val wire = 62
    override val players = 4..10
    override val category = GameCategory.SOCIAL
    override val inPlay = MidGame(25, deal = 17)
    override val hasHands = true
    override val takesTurns = false
    override val options = emptyList<RuleOption<*>>()

    private const val ACROSS = 5
    private const val SPYMASTER = "🕵️"

    /** Of the team that starts, which has one more to find than the other. */
    private const val FIRST = 9
    private const val BYSTANDERS = 7

    internal val lead = Move.Say("Be spymaster")
    internal val begin = Move.Say("Start")
    internal val zero = Move.Say("Zero")
    internal val unlimited = Move.Say("Unlimited")
    internal val back = Move.Say("Back")
    internal val aloud = Move.Say("Say it aloud")
    internal val give = Move.Write("Give clue", least = 1, most = 20)
    internal val stop = Move.Say("Stop")

    internal fun clue(count: Int) = Move.Say("Clue for $count", bid = Bid(count))

    internal fun word(at: Int) = PileId("word$at")

    internal fun stack(agent: Agent) = PileId("tokens${agent.ordinal}")

    override fun howToPlay(rules: Rules) = paragraphs(
        "There are two teams, each with a spymaster $SPYMASTER. Until one of the two starts, anyone else can be spymaster for their team instead.",
        "Some of the words on the table are red, and some are blue. Only the spymasters can peek at which. Find all of your team's words first.",
        "If you're the spymaster, think of a one-word clue that fits as many of your words as you can, like “river”. Choose how many it fits, then type it, or say it aloud if you're all in one room. Tap Zero if it fits none, to warn them off some, or Unlimited to send them back for words they missed too. Don't use any word on the table, or part of one. Say nothing else, and keep a straight face!",
        "The rest of the team talks it over. Tap a word, and guess it. If it's yours, you may guess again, up to one more than the number, or as often as you like after Zero or Unlimited. You can stop after the first.",
        "If it's a bystander's, or the other team's, your turn is over. If it's the assassin, your team loses!",
    )

    override fun start(players: Int, rules: Rules, seed: Long): CodenamesState {
        val random = Random(seed)
        val first = Team.entries.random(random)
        val key = List(FIRST) { first.agent } + List(FIRST - 1) { first.other.agent } + List(BYSTANDERS) { Agent.BYSTANDER } + Agent.ASSASSIN
        val teams = seats(players).shuffled(random).groupBy { Team.entries[it.index % 2] }

        return CodenamesState(
            WORDS.shuffled(random).take(key.size),
            key.shuffled(random),
            first,
            teams,
            notice = Notice("Pick your spymasters"),
        )
    }

    override fun teams(players: Int, rules: Rules) = Teams(Team.entries.map { it.word }, most = players - 2)

    // In the order they were shuffled into, for the spymasters to be others each game
    override fun teamed(state: CodenamesState, teams: List<Int>) = state.copy(teams = state.teams.values.flatten().groupBy { Team.entries[teams[it.index]] })

    override fun choices(state: CodenamesState, seat: Seat): List<Choice<CodenamesState>> = with(state) {
        val team = teamOf(seat)
        val isSpymaster = seat == spymaster(team)
        val givesClue = givesClue(seat)

        when (stage) {
            Stage.Leading -> listOfNotNull(
                lead.then { copy(teams = teams + (team to listOf(seat) + (teams.getValue(team) - seat))) }.takeUnless { isSpymaster },
                begin.then { copy(stage = Stage.Clue, notice = Notice("${turn.word} starts")) }.takeIf { isSpymaster },
            )

            Stage.Clue if givesClue -> listOf(zero to 0, unlimited to null).plus((1..left(turn.agent)).map { clue(it) to it }).map { (move, count) -> move.then { copy(stage = Stage.Wording(count)) } }

            is Stage.Wording if givesClue -> listOf(
                back.then { copy(stage = Stage.Clue) },
                aloud.then { clued(stage.clue) },
                give.then { typed(it.text, stage.clue) },
            )

            is Stage.Guessing if team == turn && !isSpymaster -> words.indices.filter { it !in covered }.map { at ->
                Move.Play(word(at), listOf(0), stack(turn.agent), word = "Guess ${words[at]}").then { copy(stage = Stage.Touched(at, stage), notice = Notice("guesses ${words[at]}…", seat)) }
            } + listOfNotNull(stop.then { passed("stops.", seat) }.takeIf { stage.guessed > 0 })

            else -> emptyList()
        }
    }

    override fun onward(state: CodenamesState): CodenamesState? = with(state) {
        when (stage) {
            is Stage.Touched -> copy(covered = covered + stage.at).uncovered(stage.at, stage.during)
            is Stage.Won if !stage.isKeyShown -> copy(stage = stage.copy(isKeyShown = true))
            else -> null
        }
    }

    /** Those who guess while it is seen how that went, so that they are not called to a turn twice. */
    override fun waitingOn(state: CodenamesState, able: Set<Seat>) = with(state) { if (stage is Stage.Touched) teams.getValue(turn).drop(1).toSet() else able }

    override fun pause(state: CodenamesState) = 2.seconds

    override fun outcome(state: CodenamesState) = with(state) { (stage as? Stage.Won)?.takeIf { it.isKeyShown }?.run { teams.values.wonBy(teams.getValue(by)) } }

    override val stats: Stats<CodenamesState> = Stats(
        count("Words found") { seat -> touched(seat) == before.turn.agent },
        count("Other team's words") { seat -> touched(seat) == before.turn.other.agent },
        count("Bystanders") { seat -> touched(seat) == Agent.BYSTANDER },
        count("Assassin") { seat -> touched(seat) == Agent.ASSASSIN },
        most("Best clue") { seat -> (before.stage as? Stage.Touched)?.takeIf { before.givesClue(seat) }?.run { during.guessed + if (before.key[at] == before.turn.agent) 1 else 0 } },
        rounds = Rounds("clue", label = "Words found after each clue", points = { state -> state.teams.entries.associate { (team, members) -> members.toSet() to state.covered.count { state.key[it] == team.agent } } }) {
            after.turn != before.turn || starts { it.stage is Stage.Won }
        },
    )

    /** Whose the word is that [seat] guesses with this, if it does. */
    private fun Change<CodenamesState>.touched(seat: Seat): Agent? = (after.stage as? Stage.Touched)?.takeIf { this.seat == seat }?.let { after.key[it.at] }

    // What a guess turns up, only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: CodenamesState, seat: Seat): TableView = with(state) {
        val isOver = stage is Stage.Won && stage.isKeyShown
        val canPeek = !isOver && stage != Stage.Leading && seat == spymaster(teamOf(seat))

        val grid = words.indices.map { at ->
            fun lying(agent: Agent?) = listOfNotNull(Badge(words[at], agent), cover(at))
            val shown = lying(key[at].takeIf { isOver })

            pile(word(at), words[at], shown, PilePlace.Cell(at % ACROSS, at / ACROSS, Shade.BARE)).copy(
                faded = if (stage is Stage.Touched && stage.at != at) shown.indices.toSet() else emptySet(),
                secret = if (canPeek) lying(key[at]) else emptyList(),
            )
        }
        val stacks = Agent.entries.map { agent -> pile(stack(agent), agent.team?.word.orEmpty(), stacked(agent).take(left(agent))) }

        TableView(grid + stacks, notice, facts, ask = ask(seat), hasKeyboard = stage is Stage.Wording && givesClue(seat))
    }

    private fun pile(id: PileId, label: String, pieces: List<Piece>, place: PilePlace = PilePlace.AtSeat) =
        PileView(id, label, PileLayout.STACK, pieces, place, kind = PieceKind.BADGE)

    /** All the cards there are to cover words of [agent]'s, from the bottom. */
    private fun CodenamesState.stacked(agent: Agent) = List(key.count { it == agent }) { PictureCard(agent.ordinal * 2 + it % 2, agent.name.lowercase()) }

    /** What covers the word [at] a place, if anything. */
    private fun CodenamesState.cover(at: Int) = stacked(key[at]).reversed().getOrNull(covered.filter { key[it] == key[at] }.indexOf(at))

    private val CodenamesState.facts: List<Fact>
        get() = teams.flatMap { (team, members) -> members.map { Fact("${if (it == members.first()) SPYMASTER else ""}${team.sign} ${team.word}", seats = setOf(it)) } } + when (stage) {
            Stage.Leading -> listOf(Fact("${turn.word} starts"))
            is Stage.Guessing -> listOfNotNull(Fact("${turn.word}'s turn"), Fact("Clue", listOfNotNull(stage.word, stage.clue ?: "unlimited").joinToString()), stage.left?.let { Fact("Guesses left", "$it") })
            is Stage.Won -> emptyList()
            else -> listOf(Fact("${turn.word}'s turn"))
        }

    private fun CodenamesState.ask(seat: Seat) = when (stage) {
        Stage.Leading -> "Who's your spymaster?"
        Stage.Clue -> "Clue for…"
        is Stage.Wording if givesClue(seat) -> if (stage.isRefused) "That's on the table" else "Your clue"
        is Stage.Guessing -> "Guess a word"
        else -> ""
    }

    private fun CodenamesState.teamOf(seat: Seat) = teams.entries.first { seat in it.value }.key

    private fun CodenamesState.spymaster(team: Team) = teams.getValue(team).first()

    private fun CodenamesState.givesClue(seat: Seat) = seat == spymaster(turn)

    /** How many words of [agent]'s are yet to be found. */
    private fun CodenamesState.left(agent: Agent) = key.count { it == agent } - covered.count { key[it] == agent }

    /** Nobody may give a word as a clue while it is yet to be guessed. There is no space to type in a name of two words. */
    private fun CodenamesState.typed(text: String, count: Int?) =
        if (words.indices.any { it !in covered && words[it].replace(" ", "").equals(text, ignoreCase = true) }) copy(stage = Stage.Wording(count, isRefused = true))
        else clued(count, text.lowercase().replaceFirstChar(Char::uppercase))

    private fun CodenamesState.clued(count: Int?, word: String? = null) = copy(
        stage = Stage.Guessing(count, word),
        notice = Notice((if (count == null) "gives an unlimited clue" else "gives a clue for $count") + word?.let { ": $it" }.orEmpty(), spymaster(turn)),
    )

    private fun CodenamesState.passed(said: String, seat: Seat? = null) = copy(turn = turn.other, stage = Stage.Clue, notice = Notice("$said ${turn.other.word}'s turn.", seat))

    /** Once it is seen whose the word [at] a place is. */
    private fun CodenamesState.uncovered(at: Int, during: Stage.Guessing): CodenamesState {
        val agent = key[at]
        val winner = if (agent == Agent.ASSASSIN) turn.other else Team.entries.firstOrNull { left(it.agent) == 0 }
        val whose = agent.team?.word?.lowercase() ?: if (agent == Agent.ASSASSIN) "the assassin" else "a bystander"
        val said = "${words[at]} is $whose${if (agent == turn.agent) "!" else "."}"

        return when {
            winner != null -> copy(stage = Stage.Won(winner), notice = Notice("$said ${winner.word} wins!", sound = Sound.BUST.takeIf { agent == Agent.ASSASSIN }))
            agent == turn.agent && during.left != 1 -> copy(stage = during.copy(guessed = during.guessed + 1), notice = Notice(said))
            else -> passed(said)
        }
    }
}
