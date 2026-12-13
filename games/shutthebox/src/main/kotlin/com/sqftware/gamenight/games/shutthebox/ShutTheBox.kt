package com.sqftware.gamenight.games.shutthebox

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Flap
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random

/** What a turn has come to. */
enum class Stage {
    ROLLING,

    /** The dice are thrown, and yet to come to anything. */
    THROWN,
    SHUTTING,

    /** A turn is over, and the tiles lie as it left them until the next seat puts them up. */
    OVER,

    /** The game is over, and its winner has been told. */
    DONE,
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
    val turn: Seat get() = turnAt(turns)

    /** What is left to shut of the roll. */
    val left: Int get() = dice.take(thrown).sum() - shut.sum()

    val isShut: Boolean get() = up.isEmpty()

    fun turnAt(turn: Int) = Seat((first.index + turn + turn / players) % players)
}

/** Shut the Box: in turn, each seat shuts tiles that add up to what it rolls, until it cannot. The lowest sum of tiles left up wins. */
object ShutTheBox : Game<ShutTheBoxState> {
    val tilesOption = RuleOption.Pick("shutTheBox.tiles", "Tiles", choices = listOf(9, 10, 12), default = 9)
    val roundsOption = RuleOption.Pick("shutTheBox.rounds", "Rounds", choices = listOf(1, 3, 5), default = 1)

    override val name = "Shut the Box"
    override val players = 1..6
    override val options = listOf(tilesOption, roundsOption)
    override val category = GameCategory.DICE
    override val hasHands = false
    override val isPassedAround = true

    val dice = PileId("dice")

    internal val raise = Move.Say("Raise the tiles")
    internal val rollOne = Move.Say("Roll one")
    internal val rollTwo = Move.Say("Roll two")

    /** One die is enough for any tile up to this. */
    private val ONE = Die.faces.last

    fun tile(number: Int) = PileId("tile$number")

    override fun howToPlay(rules: Rules): List<String> {
        val tiles = rules[tilesOption]
        val rounds = rules[roundsOption]

        return listOf(
            "Shut as many of the $tiles tiles as you can. The numbers still up at the end of your turn are added up, and the lowest score wins. You can also play alone, for as low a score as you can get.",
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
        val said = if (players == 1) Notice("Roll the dice") else Notice("goes first", first)

        return ShutTheBoxState(random.nextLong(), tiles, rules[roundsOption], first, seats(players).associate { setOf(it) to 0 }, (1..tiles).toSet(), said)
    }

    override fun choices(state: ShutTheBoxState, seat: Seat): List<Choice<ShutTheBoxState>> = when {
        seat != state.turn || state.stage == Stage.DONE -> emptyList()
        state.stage == Stage.OVER -> listOf(raise.then { state.raised() })
        state.stage == Stage.ROLLING -> state.rollings()
        state.left == 0 -> state.raisings() + state.rollings()
        else -> state.raisings() + state.shuttings()
    }

    /** What a roll comes to, which nobody is to be told before the dice are still, and who has won, which comes after how the last turn ended. */
    override fun onward(state: ShutTheBoxState): ShutTheBoxState? = when {
        state.stage == Stage.OVER -> ending(state)?.let { state.copy(stage = Stage.DONE, said = state.lastWord(it)) }
        state.stage != Stage.THROWN -> null
        state.up.canMake(state.left) -> state.copy(stage = Stage.SHUTTING, said = Notice("rolls ${state.left} to shut", state.turn))
        else -> state.stuck()
    }

    override fun waitingOn(state: ShutTheBoxState, able: Set<Seat>) = if (state.stage == Stage.THROWN) setOf(state.turn) else able

    override fun outcome(state: ShutTheBoxState) = ending(state).takeIf { state.stage == Stage.DONE }

    private fun ending(state: ShutTheBoxState): Outcome? = when {
        state.rounds == 1 && state.isShut -> wonBy(setOf(state.turnAt(state.turns - 1)), state.players)
        state.turns == state.rounds * state.players -> state.scores.outcome(lowestWins = true)
        else -> null
    }

    override val stats: Stats<ShutTheBoxState> = Stats(
        count("Rolls") { seat -> this.seat == seat && starts { it.stage == Stage.THROWN } },
        sum("Tiles shut") { seat -> if (isTurnOver && before.turn == seat) after.tiles - after.up.size else 0 },
        count("Boxes shut") { seat -> isTurnOver && before.turn == seat && after.isShut },
        rounds = Rounds("round", points = ShutTheBoxState::scores) { isTurnOver && (after.turns % after.players == 0 || ending(after) != null) },
    )

    private val Change<ShutTheBoxState>.isTurnOver get() = after.turns > before.turns

    private fun ShutTheBoxState.lastWord(ending: Outcome): Notice {
        val total = scores.values.first()

        return if (players == 1 && total == 0) Notice("You shut the box!", sound = Sound.CHEER) else ending.lastWord(with = "a score of $total")
    }

    override fun view(state: ShutTheBoxState, seat: Seat): TableView {
        val tiles = (1..state.tiles).map { number ->
            PileView(tile(number), "Tile $number", PileLayout.STACK, listOf(Flap(number, number in state.up)), PilePlace.Cell(number - 1, 0), kind = PieceKind.FLAP)
        }
        // One that was left out of the roll
        val dice = PileView(
            dice,
            "",
            PileLayout.ROW,
            state.dice.map(::Die),
            PilePlace.Cell(0, 1),
            kind = PieceKind.DIE,
            faded = state.dice.indices.filterTo(mutableSetOf()) { state.stage != Stage.ROLLING && it >= state.thrown },
            rolls = state.rolls,
            tally = if (state.stage == Stage.SHUTTING && state.left > 0) "${state.left}" else "",
        )
        val round = Fact("Round", "${state.turns / state.players + 1} of ${state.rounds}").takeIf { state.rounds > 1 && state.turns < state.rounds * state.players }
        // To have scored nothing yet would look like the best there is
        val scores = state.scores.facts().map { fact -> if ((0 until state.turns).any { state.turnAt(it) in fact.seats }) fact else fact.copy(value = "–") }

        return TableView(tiles + dice, state.said, listOfNotNull(round) + scores)
    }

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

        return if (after.isShut) after.over(Notice("shuts the box!", turn)) else after
    }

    private fun ShutTheBoxState.stuck() = over(Notice("rolls $left, is stuck, and scores ${up.sum()}", turn, Sound.BUST))

    private fun ShutTheBoxState.over(said: Notice) = copy(turns = turns + 1, stage = Stage.OVER, scores = scores.adding { if (turn in it) up.sum() else 0 }, said = said)

    private fun ShutTheBoxState.raised() = copy(stage = Stage.ROLLING, up = (1..tiles).toSet(), shut = emptySet(), said = Notice("raises the tiles", turn))
}

/** Whether any of these add up to [sum]. */
internal fun Set<Int>.canMake(sum: Int): Boolean = sum == 0 || any { it <= sum && filterTo(mutableSetOf()) { other -> other > it }.canMake(sum - it) }
