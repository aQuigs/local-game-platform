package com.sqftware.gamenight.games.shutthebox

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Flap
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** What a turn has come to. */
enum class Stage {
    ROLLING,

    /** The dice are thrown, and yet to come to anything. */
    THROWN,
    SHUTTING,

    /** There is nothing more to shut, and the next turn is yet to start. */
    OVER,
}

data class ShutTheBoxState(
    /** Feeds each roll and moves on with every use, so a replay rolls the same dice. */
    val seed: Long,
    val tiles: Int,
    val rounds: Int,
    val first: Seat,
    val scores: Scores,
    /** The tiles that are still up. */
    val up: Set<Int>,
    val said: Notice,
    /** How many turns are over. */
    val turns: Int = 0,
    val stage: Stage = Stage.ROLLING,
    /** The tiles shut since the dice were rolled. */
    val shut: Set<Int> = emptySet(),
    val dice: List<Int> = listOf(6, 6),
    /** How often each die has been rolled in this game. */
    val rolls: List<Int> = listOf(0, 0),
    /** How many of the dice were last rolled. */
    val thrown: Int = 2,
) {
    val players: Int get() = scores.size

    /** Another seat starts each round. */
    val turn: Seat get() = Seat((first.index + turns + turns / players) % players)

    /** What is left to shut of the roll. */
    val left: Int get() = dice.take(thrown).sum() - shut.sum()

    val isShut: Boolean get() = up.isEmpty()
}

/** Shut the Box: in turn, each seat shuts tiles that add up to what it rolls, until it cannot. The lowest sum of tiles left up wins. */
object ShutTheBox : Game<ShutTheBoxState> {
    val tilesOption = RuleOption.Pick("shutTheBox.tiles", "Tiles", choices = listOf(9, 10, 12), default = 9)
    val roundsOption = RuleOption.Pick("shutTheBox.rounds", "Rounds", choices = listOf(1, 3, 5), default = 1)

    override val name = "Shut the Box"
    override val players = 2..6
    override val options = listOf(tilesOption, roundsOption)
    override val medium = PieceKind.DIE
    override val hasHands = false
    override val isPassedAround = true

    val dice = PileId("dice")

    internal val rollOne = Move.Say("Roll one")
    internal val rollTwo = Move.Say("Roll two")

    /** One die is enough for any tile up to this. */
    private val ONE = Die.faces.last

    fun tile(number: Int) = PileId("tile$number")

    override fun howToPlay(rules: Rules): List<String> {
        val tiles = rules[tilesOption]
        val rounds = rules[roundsOption]

        return listOf(
            "Shut as many of the $tiles tiles as you can. The numbers still up at the end of your turn are added up, and the lowest score wins.",
            "On your turn, roll both dice, then tap tiles that add up to exactly what you rolled. With an 8, you could shut the 8, the 1 and 7, the 1, 2 and 5, and so on.",
            "Then roll again. Until you do, you can tap a tile you just shut to put it back up.",
            "Once every tile above $ONE is shut, you can roll one die or two.",
            "Your turn ends when no tiles add up to what you rolled.",
            if (rounds == 1) "Shut every tile, and you win on the spot." else "Play $rounds rounds. The lowest total wins. Shut every tile, and you score nothing for that turn.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): ShutTheBoxState {
        val random = Random(seed)
        val first = seats(players).random(random)
        val tiles = rules[tilesOption]

        return ShutTheBoxState(random.nextLong(), tiles, rules[roundsOption], first, seats(players).associate { setOf(it) to 0 }, (1..tiles).toSet(), Notice("goes first", first))
    }

    override fun choices(state: ShutTheBoxState, seat: Seat): List<Choice<ShutTheBoxState>> = when {
        seat != state.turn -> emptyList()
        state.stage == Stage.ROLLING -> state.rollings()
        state.left == 0 -> state.raisings() + state.rollings()
        else -> state.raisings() + state.shuttings()
    }

    override fun onward(state: ShutTheBoxState): ShutTheBoxState? = when (state.stage) {
        // Nobody is to be told what a roll comes to before the dice are still
        Stage.THROWN -> if (state.up.canMake(state.left)) state.copy(stage = Stage.SHUTTING, said = Notice("rolls ${state.left} to shut", state.turn)) else state.stuck()
        Stage.OVER -> state.passed()
        Stage.ROLLING, Stage.SHUTTING -> null
    }

    override fun outcome(state: ShutTheBoxState): Outcome? = when {
        state.isWonOutright -> Outcome(listOf(setOf(state.turn), seats(state.players).toSet() - state.turn))
        state.turns == state.rounds * state.players -> state.scores.outcome(lowestWins = true)
        else -> null
    }

    override fun view(state: ShutTheBoxState, seat: Seat): TableView {
        val tiles = (1..state.tiles).map { number ->
            PileView(tile(number), "Tile $number", PileLayout.STACK, listOf(Flap(number, number in state.up)), PilePlace.Cell(number - 1, 0), kind = PieceKind.FLAP)
        }
        // Until a turn's first roll, the last turn's dice still lie there
        val unrolled = state.stage == Stage.ROLLING
        val dice = PileView(
            dice,
            "",
            PileLayout.ROW,
            state.dice.map(::Die),
            PilePlace.Cell(0, 1),
            kind = PieceKind.DIE,
            faded = state.dice.indices.filterTo(mutableSetOf()) { unrolled || it >= state.thrown },
            rolls = state.rolls,
            tally = if (state.stage == Stage.SHUTTING && state.left > 0) "${state.left}" else "",
        )
        val round = Fact("Round", "${state.turns / state.players + 1} of ${state.rounds}").takeIf { state.rounds > 1 && state.turns < state.rounds * state.players }
        // To have scored nothing yet would look like the best there is
        val scores = state.scores.facts().filter { fact -> state.hasPlayed(fact.seats.single()) }

        return TableView(tiles + dice, outcome(state)?.lastWord()?.takeUnless { state.isWonOutright } ?: state.said, listOfNotNull(round) + scores)
    }

    private val ShutTheBoxState.isWonOutright get() = rounds == 1 && stage == Stage.OVER && isShut

    private fun ShutTheBoxState.hasPlayed(seat: Seat) = (0 until turns).any { copy(turns = it).turn == seat } || stage == Stage.OVER && seat == turn

    private fun ShutTheBoxState.rollings(): List<Choice<ShutTheBoxState>> =
        if (up.all { it <= ONE }) listOf(rollOne.then { rolled(1) }, rollTwo.then { rolled(2) }) else listOf(Move.Roll(ShutTheBox.dice).then { rolled(2) })

    private fun ShutTheBoxState.shuttings(): List<Choice<ShutTheBoxState>> = up.filter { it <= left && (up - it).canMake(left - it) }.map { number ->
        Move.Flip(tile(number), tile(number), "Shut the $number").then { shutting(number) }
    }

    /** A seat may think again about what it has shut until it rolls. */
    private fun ShutTheBoxState.raisings(): List<Choice<ShutTheBoxState>> = shut.map { number ->
        Move.Flip(tile(number), tile(number), "Put up the $number").then { copy(up = up + number, shut = shut - number) }
    }

    private fun ShutTheBoxState.rolled(count: Int): ShutTheBoxState {
        val random = Random(seed)

        return copy(
            seed = random.nextLong(),
            dice = dice.mapIndexed { position, face -> if (position < count) Die.faces.random(random) else face },
            rolls = rolls.mapIndexed { position, times -> if (position < count) times + 1 else times },
            thrown = count,
            shut = emptySet(),
            stage = Stage.THROWN,
            said = Notice("is rolling", turn),
        )
    }

    private fun ShutTheBoxState.shutting(number: Int): ShutTheBoxState {
        val after = copy(up = up - number, shut = shut + number)

        return if (after.isShut) after.copy(stage = Stage.OVER, said = Notice("shuts the box${if (rounds == 1) " and wins" else ""}!", turn)) else after
    }

    private fun ShutTheBoxState.stuck(): ShutTheBoxState {
        val score = up.sum()

        return copy(stage = Stage.OVER, scores = scores.adding { if (turn in it) score else 0 }, said = Notice("rolls $left, is stuck, and scores $score", turn))
    }

    private fun ShutTheBoxState.passed(): ShutTheBoxState {
        val next = copy(turns = turns + 1, stage = Stage.ROLLING, up = (1..tiles).toSet(), shut = emptySet())

        // The last turn's tiles stay as they are, for all to see how it ended
        return if (next.turns == rounds * players) copy(turns = next.turns, stage = Stage.ROLLING) else next
    }
}

/** Whether any of these add up to [sum]. */
internal fun Set<Int>.canMake(sum: Int): Boolean = sum == 0 || any { it <= sum && filterTo(mutableSetOf()) { other -> other > it }.canMake(sum - it) }
