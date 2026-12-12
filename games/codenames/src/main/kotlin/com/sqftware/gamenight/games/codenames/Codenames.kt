package com.sqftware.gamenight.games.codenames

import com.sqftware.gamenight.table.Agent
import com.sqftware.gamenight.table.Badge
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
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
    /** For everyone to be on the team they want. */
    data object Teaming : Stage

    data object Clue : Stage

    /** For the team to guess by a clue for so many words, or where [clue] is null for any number of them. They have [guessed] so many times by it, and do so at least once. */
    data class Guessing(val clue: Int?, val guessed: Int = 0) : Stage {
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
    val stage: Stage = Stage.Teaming,
    /** The places of the words that have been guessed, in turn. */
    val covered: List<Int> = emptyList(),
    val notice: Notice? = null,
)

/** Codenames: each team finds its own words among those on the table, by clues that its spymaster says out loud. */
object Codenames : Game<CodenamesState> {
    override val name = "Codenames"
    override val wire = 48
    override val players = 4..10
    override val medium = PieceKind.CARD
    override val hasHands = true
    override val takesTurns = false
    override val options = emptyList<RuleOption<*>>()

    private const val ACROSS = 5
    private const val SPYMASTER = "🕵️"

    /** Of the team that starts, which has one more to find than the other. */
    private const val FIRST = 9
    private const val BYSTANDERS = 7

    internal val switch = Move.Say("Switch teams")
    internal val lead = Move.Say("Be spymaster")
    internal val begin = Move.Say("Start")
    internal val stop = Move.Say("Stop")
    /** As narrow as the numbers, for all of them to fit in a line on a phone. */
    internal val unlimited = Move.Say("∞")

    internal fun word(at: Int) = PileId("word$at")

    internal fun stack(agent: Agent) = PileId("tokens${agent.ordinal}")

    override fun howToPlay(rules: Rules) = listOf(
        "There are two teams, each with a spymaster $SPYMASTER. Switch until you like yours, then a spymaster starts.",
        "Some of the words on the table are red, and some are blue. Only the spymasters can peek at which. Find all of your team's words first.",
        "If you're the spymaster, say a one-word clue out loud that fits as many of your words as you can, like “river”, and tap how many it fits. Tap 0 if it fits none, to warn them off some, or tap ∞ to send them back for words they missed too. Don't say any word on the table, or part of one. Say nothing else, and keep a straight face!",
        "The rest of the team talks it over. Tap a word, and guess it. If it's yours, you may guess again, up to one more than the number, or as often as you like after 0 or ∞. You can stop after the first.",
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
            // The same from game to game, but for the spymasters
            teams,
            notice = Notice("Pick your teams"),
        )
    }

    override fun choices(state: CodenamesState, seat: Seat): List<Choice<CodenamesState>> = with(state) {
        val team = teamOf(seat)
        val isSpymaster = seat == spymaster(team)

        when (stage) {
            Stage.Teaming -> listOfNotNull(
                switch.then { copy(teams = mapOf(team to teams.getValue(team) - seat, team.other to teams.getValue(team.other) + seat)) },
                lead.then { copy(teams = teams + (team to listOf(seat) + (teams.getValue(team) - seat))) }.takeUnless { isSpymaster },
                begin.then { copy(stage = Stage.Clue, notice = Notice("${turn.word} starts")) }.takeIf { isSpymaster && teams.values.all { it.size > 1 } },
            )

            Stage.Clue if team == turn && isSpymaster -> (0..left(turn.agent)).map { count -> Move.Say("$count").then { clued(count) } } + unlimited.then { clued(null) }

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

    override fun outcome(state: CodenamesState) = with(state) { (stage as? Stage.Won)?.takeIf { it.isKeyShown }?.run { Outcome(listOf(by, by.other).map { teams.getValue(it).toSet() }) } }

    override fun view(state: CodenamesState, seat: Seat): TableView = with(state) {
        val isOver = stage is Stage.Won && stage.isKeyShown
        val canPeek = !isOver && stage != Stage.Teaming && seat == spymaster(teamOf(seat))

        val grid = words.indices.map { at ->
            fun lying(agent: Agent?) = listOfNotNull(Badge(words[at], agent), cover(at))
            val shown = lying(key[at].takeIf { isOver })

            pile(word(at), words[at], shown, PilePlace.Cell(at % ACROSS, at / ACROSS, Shade.BARE)).copy(
                faded = if (stage is Stage.Touched && stage.at != at) shown.indices.toSet() else emptySet(),
                secret = if (canPeek) lying(key[at]) else emptyList(),
            )
        }
        val stacks = Agent.entries.map { agent -> pile(stack(agent), agent.team?.word.orEmpty(), stacked(agent).take(left(agent))) }

        TableView(grid + stacks, notice, facts, ask = ask)
    }

    private fun pile(id: PileId, label: String, pieces: List<Piece>, place: PilePlace = PilePlace.AtSeat) =
        PileView(id, label, PileLayout.STACK, pieces, place, kind = PieceKind.BADGE)

    /** All the cards there are to cover words of [agent]'s, from the bottom. */
    private fun CodenamesState.stacked(agent: Agent) = List(key.count { it == agent }) { PictureCard(agent.ordinal * 2 + it % 2, agent.name.lowercase()) }

    /** What covers the word [at] a place, if anything. */
    private fun CodenamesState.cover(at: Int) = stacked(key[at]).reversed().getOrNull(covered.filter { key[it] == key[at] }.indexOf(at))

    private val CodenamesState.facts: List<Fact>
        get() = teams.flatMap { (team, members) -> members.map { Fact("${if (it == members.first()) SPYMASTER else ""}${team.sign} ${team.word}", seats = setOf(it)) } } + when (stage) {
            Stage.Teaming -> listOf(Fact("${turn.word} starts"))
            is Stage.Guessing -> listOfNotNull(Fact("${turn.word}'s turn"), Fact("Clue", stage.clue?.toString() ?: "unlimited"), stage.left?.let { Fact("Guesses left", "$it") })
            is Stage.Won -> emptyList()
            else -> listOf(Fact("${turn.word}'s turn"))
        }

    private val CodenamesState.ask
        get() = when (stage) {
            Stage.Teaming -> "Pick a team"
            Stage.Clue -> "Say a clue for…"
            is Stage.Guessing -> "Guess a word"
            else -> ""
        }

    private fun CodenamesState.teamOf(seat: Seat) = teams.entries.first { seat in it.value }.key

    private fun CodenamesState.spymaster(team: Team) = teams.getValue(team).firstOrNull()

    /** How many words of [agent]'s are yet to be found. */
    private fun CodenamesState.left(agent: Agent) = key.count { it == agent } - covered.count { key[it] == agent }

    private fun CodenamesState.clued(count: Int?) = copy(
        stage = Stage.Guessing(count),
        notice = Notice(if (count == null) "gives an unlimited clue" else "gives a clue for $count", spymaster(turn)),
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
