package com.sqftware.gamenight.games.backgammon

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random

/** What a game is waiting for. */
sealed interface Stage {
    /** Each seat to throw one die, for who goes first. */
    data class Opening(val thrown: Set<Seat> = emptySet()) : Stage

    data object Rolling : Stage

    /** The other seat to accept a double, or give up. */
    data object Doubled : Stage

    /** Checkers to be moved by the dice [left]. [before] is as it was before the last move of this turn, if there has been one. */
    data class Moving(val left: List<Int>, val before: BackgammonState? = null) : Stage

    /** The next game of several. */
    data object Over : Stage
}

/** Where the seat [by] took a checker, all the way. */
data class Trip(val by: Seat, val from: Int, val to: Int, val hits: Boolean) {
    val words get() = if (to == OFF) "$from off" else "${if (from == BAR) "bar" else "$from"} to $to"
}

/** The doubling cube, which only its [owner] may turn, or either seat while it has none. */
data class Cube(val stakes: Int = 1, val owner: Seat? = null)

data class BackgammonState(
    /** Feeds each roll and moves on with every use, so a replay rolls the same dice. */
    val seed: Long,
    val scores: Scores,
    val target: Int,
    val hasCube: Boolean,
    /** Whether there has been the one game without the cube, once a seat was a point short. */
    val crawford: Boolean = false,
    val position: Position = Position.START,
    val stage: Stage = Stage.Opening(),
    val turn: Seat = Seat(0),
    val dice: List<Int> = listOf(1, 1),
    val rolls: List<Int> = listOf(0, 0),
    /** What has been moved since the last roll. */
    val trips: List<Trip> = emptyList(),
    val cube: Cube? = null,
    val said: Notice = Notice("Roll to see who goes first"),
) {
    val left: List<Int> get() = (stage as? Stage.Moving)?.left.orEmpty()

    val isDouble: Boolean get() = dice.distinct().size == 1
}

/**
 * Backgammon: two seats race their checkers around the board in opposite directions by the dice, sending back any that
 * stands alone in their way. The first to bear all of its checkers off wins.
 */
object Backgammon : Game<BackgammonState> {
    val pointsOption = RuleOption.Pick("backgammon.points", "Points to win", choices = listOf(1, 3, 5, 7), default = 1)
    val cubeOption = RuleOption.Switch("backgammon.cube", "Doubling cube", default = false, onlyWith = Chosen(pointsOption) { it > 1 })

    override val name = "Backgammon"
    override val wire = 60
    override val players = 2..2
    override val options = listOf(pointsOption, cubeOption, showMoves)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25)
    override val hasHands = false

    val dice = PileId("dice")

    internal val takeBack = Move.Say("Take back")
    internal val done = Move.Say("Done", at = listOf(dice))
    internal val double = Move.Say("Double")
    internal val accept = Move.Say("Accept")
    internal val giveUp = Move.Say("Give up")
    internal val nextGame = Move.Say("Next game")

    private const val QUARTER = 6
    private const val HALF = QUARTER * 2
    private const val FAR = 0
    private const val NEAR = 1

    private val Seat.color get() = PieceColor.entries[index]

    /** The one that [seat] throws for who goes first. */
    fun die(seat: Seat) = PileId("die${seat.index + 1}")

    /** Where [seat] has its checkers with so many points left to go. */
    fun pile(seat: Seat, point: Int): PileId = when (point) {
        OFF -> PileId("off", seat)
        BAR -> PileId("bar", seat)
        else -> PileId("point${if (seat.index == 0) point else across(point)}")
    }

    override fun howToPlay(rules: Rules): List<Lesson> {
        val points = rules[pointsOption]

        return paragraphs(
            "Be the first to move all 15 of your checkers around the board and off it.",
            "Your checkers go along the other player's side of the board, away from the tray, then back along your side to your home, the six points by the tray. The other player's go the opposite way. Points are numbered from each player's own tray, 1 to 24.",
            "Roll one die each to see who goes first. Whoever rolls higher plays both dice. After that, take turns rolling two.",
            "Each die moves a checker as many points as it shows. Both can move the same one. With doubles, you get four moves. Tap a checker, then where it goes. You have to use every die you can.",
            "You can't land where the other player has two or more. If they have only one there, you hit it and it goes to the bar, in the middle.",
            "A checker on the bar starts over from the other player's home, and you can't move any other until it is back in.",
            "Once all your checkers are home, you can move them off the board, into the tray. A die that shows more than you need works only for those with the farthest to go.",
            "You can take your moves back until you tap Done.",
            ("Play until someone has $points points. A game is worth 1. It is worth 2 if the loser has none off yet, which is a gammon, " +
                "and 3 if they also have one on the bar or in the winner's home, which is a backgammon.").takeIf { points > 1 },
            ("Before you roll, you can offer to double what the game is worth. The other player accepts, or gives up the game for what it was worth. Whoever accepted last is the only one who can double next. " +
                "Once someone is a point short of winning, the next game has no doubling.").takeIf { points > 1 && rules[cubeOption] },
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): BackgammonState =
        BackgammonState(seed, seats(players).associate { setOf(it) to 0 }, rules[pointsOption], rules[cubeOption]).setUp()

    /** The next game. One that can win it all for a point has no use for the cube, so a single game never has it. */
    private fun BackgammonState.setUp(): BackgammonState {
        val isCrawford = !crawford && scores.values.any { it == target - 1 }

        return BackgammonState(seed, scores, target, hasCube, crawford || isCrawford, cube = Cube().takeIf { hasCube && !isCrawford })
    }

    override fun choices(state: BackgammonState, seat: Seat): List<Choice<BackgammonState>> = when (val stage = state.stage) {
        is Stage.Opening -> if (seat in stage.thrown) emptyList() else listOf(Move.Roll(die(seat)).then { state.thrown(seat, stage) })
        Stage.Over -> listOf(nextGame.together { state.setUp() })
        Stage.Doubled -> if (seat == state.turn) emptyList() else listOf(giveUp.then { state.wonBy(state.turn) }, accept.then { state.accepted() })
        Stage.Rolling -> if (seat != state.turn) emptyList() else listOfNotNull(double.then { state.offered() }.takeIf { state.canDouble }, Move.Roll(dice).then { state.rolled() })
        is Stage.Moving -> if (seat != state.turn) emptyList() else state.moves(stage)
    }

    /** The roll that starts its next turn, unless it may double the stakes then instead. */
    override fun premoves(state: BackgammonState, seat: Seat): List<Premove> {
        val waits = seat != state.turn && (state.stage == Stage.Rolling || state.stage is Stage.Moving)

        return if (waits && (state.cube == null || state.cube.owner == state.turn)) listOf(Premove(Move.Roll(dice))) else emptyList()
    }

    /** As far as the dice take a checker, whatever is in its way. */
    override fun tries(state: BackgammonState, seat: Seat): List<Try> {
        val stage = state.stage
        if (stage !is Stage.Moving) return emptyList()

        val far = state.left.fold(setOf(0)) { sums, die -> sums + sums.map { it + die } } - 0
        val plays = (1..BAR).filter { state.position[seat, it] > 0 }.flatMap { from ->
            far.map { maxOf(from - it, OFF) }.distinct().map { to ->
                Try(state.playing(from, to)) {
                    when {
                        from != BAR && state.position[seat, BAR] > 0 -> "The checker on the bar goes first"
                        state.trips(from).any { it.first == to } -> "Move it one die at a time"
                        else -> "That can't move there"
                    }
                }
            }
        }

        // In the order their buttons always are
        return plays + listOfNotNull(Try(takeBack).takeIf { stage.before != null }, Try(done) { "There is still a move to make" })
    }

    /** What comes of the first dice, and of dice that no checker can be moved by, once they have been seen. */
    override fun onward(state: BackgammonState): BackgammonState? = when (val stage = state.stage) {
        is Stage.Opening -> if (stage.thrown.size == 2) state.opened() else null
        is Stage.Moving -> if (stage.before == null && state.isStuck) state.passed() else null
        else -> null
    }

    override fun outcome(state: BackgammonState): Outcome? = if (state.scores.values.any { it >= state.target }) state.scores.outcome() else null

    override val stats: Stats<BackgammonState> = Stats(
        // Less those it takes back
        sum("Checkers hit") { seat -> if (this.seat == seat && before.stage is Stage.Moving) after.position[seat.other, BAR] - before.position[seat.other, BAR] else 0 },
        count("Doubles rolled") { seat -> moveOf(seat) == Move.Roll(dice) && after.isDouble },
        count("Stuck turns") { seat -> this.seat == null && before.turn == seat && after.turn != seat && before.stage is Stage.Moving },
        count("Gammons won") { seat -> isGameOver && after.position.farthest(seat) == OFF && after.position[seat.other, OFF] == 0 },
        rounds = Rounds("game", points = BackgammonState::scores) { isGameOver },
    )

    private val Change<BackgammonState>.isGameOver get() = starts { it.stage == Stage.Over }

    override fun view(state: BackgammonState, seat: Seat): TableView {
        val colors = seats(2).map { Fact(it.color.word, seats = setOf(it)) }
        val scores = if (state.target == 1) emptyList() else state.scores.facts()
        val cube = state.cube?.takeIf { outcome(state) == null }?.let { Fact("Cube", "${it.stakes}", setOfNotNull(it.owner)) }

        // A single game is won in words of its own, as with a gammon
        val won = outcome(state)?.takeIf { state.target > 1 }?.lastWord()

        return TableView(state.board(seat) + state.diceShown(), won ?: state.said, colors + scores + listOfNotNull(cube))
    }

    /** The board as it lies in front of [seat], whose home is at the right of the near side. */
    private fun BackgammonState.board(seat: Seat): List<PileView> {
        val reached = trips.map { pile(it.by, it.to) }

        fun cell(owner: Seat, point: Int, label: String, cell: PilePlace.Cell): PileView {
            val id = pile(owner, point)
            val mine = List(position[owner, point]) { Checker(owner.color) }
            val theirs = if (point == OFF || point == BAR) emptyList() else List(position[owner.other, across(point)]) { Checker(owner.other.color) }

            return PileView(id, label, PileLayout.COLUMN, mine + theirs, cell, kind = PieceKind.CHECKER, glow = if (id in reached) mapOf(0 to Glow.MOVED) else emptyMap())
        }

        val points = (1 until BAR).map { point ->
            val (row, along) = if (point <= HALF) NEAR to HALF - point else FAR to point - HALF - 1
            // Past the bar
            val column = if (along < QUARTER) along else along + 1

            cell(seat, point, "Point $point", PilePlace.Cell(column, row, if (point % 2 == 0) Shade.LIGHT else Shade.DARK))
        }
        val others = listOf(seat to NEAR, seat.other to FAR).flatMap { (owner, row) ->
            listOf(cell(owner, BAR, "Bar", PilePlace.Cell(QUARTER, row)), cell(owner, OFF, "Off", PilePlace.Cell(HALF + 1, row)))
        }

        return points + others
    }

    private fun BackgammonState.diceShown(): List<PileView> {
        fun pile(id: PileId, positions: List<Int>, faded: Set<Int>) =
            PileView(id, "", PileLayout.ROW, positions.map { Die(dice[it]) }, kind = PieceKind.DIE, faded = faded, rolls = positions.map { rolls[it] })

        return when (stage) {
            is Stage.Opening -> seats(2).map { seat -> pile(die(seat), listOf(seat.index), if (seat in stage.thrown) emptySet() else setOf(0)) }
            else -> listOf(pile(Backgammon.dice, dice.indices.toList(), dice.indices.filterTo(mutableSetOf()) { isUsed(it) }))
        }
    }

    /** Whether the die at [position] has no move left in it, of the two that each of a double has. */
    private fun BackgammonState.isUsed(position: Int): Boolean = if (isDouble) left.size <= 2 * (1 - position) else dice[position] !in left

    private fun BackgammonState.rolling(positions: Set<Int>): BackgammonState {
        val random = Random(seed)
        val faces = dice.mapIndexed { position, face -> if (position in positions) Die.faces.random(random) else face }

        return copy(seed = random.nextLong(), dice = faces, rolls = rolls.mapIndexed { position, times -> if (position in positions) times + 1 else times })
    }

    private fun BackgammonState.thrown(seat: Seat, opening: Stage.Opening): BackgammonState =
        rolling(setOf(seat.index)).run { copy(stage = Stage.Opening(opening.thrown + seat), said = Notice("rolls a ${dice[seat.index]}", seat)) }

    private fun BackgammonState.opened(): BackgammonState {
        if (isDouble) return copy(stage = Stage.Opening(), said = Notice("It's a tie. Roll again"))

        val first = Seat(dice.indexOf(dice.max()))

        // As they were thrown, in a pile that has yet to be rolled
        return copy(stage = Stage.Moving(dice), turn = first, rolls = listOf(0, 0), said = Notice("goes first", first))
    }

    private fun BackgammonState.rolled(): BackgammonState = rolling(setOf(0, 1)).run {
        val rolled = copy(stage = Stage.Moving(if (isDouble) dice + dice else dice), trips = emptyList())
        val faces = if (isDouble) "double ${dice.first()}s" else dice.joinToString(" and ")

        rolled.copy(said = Notice("rolls $faces${if (rolled.isStuck) ", and can't move" else ""}", turn))
    }

    private val BackgammonState.steps get() = position.steps(turn, left)

    private val BackgammonState.isStuck get() = steps.isEmpty()

    private fun BackgammonState.passed(): BackgammonState = copy(stage = Stage.Rolling, turn = turn.other)

    private fun BackgammonState.moves(moving: Stage.Moving): List<Choice<BackgammonState>> {
        val plays = steps.map { it.from }.distinct().flatMap { from ->
            trips(from).groupBy({ it.first }, { it.second }).mapNotNull { (to, ways) ->
                ways.shortest()?.let { after -> playing(from, to).then { after.takenBackTo(this) } }
            }
        }
        val back = moving.before?.let { before -> takeBack.then { before } }

        return plays + listOfNotNull(back, done.then { passed() }.takeIf { plays.isEmpty() })
    }

    private fun BackgammonState.playing(from: Int, to: Int) = Move.Play(pile(turn, from), listOf(position[turn, from] - 1), pile(turn, to))

    /** Everywhere one checker can come to [from] there, by one die or more, with what each way there comes to. */
    private fun BackgammonState.trips(from: Int): List<Pair<Int, BackgammonState>> = steps.filter { it.from == from }.flatMap { step ->
        stepped(step).let { after -> listOf(step.to to after) + after.trips(step.to) }
    }

    /** The way that takes the fewest dice. Where several would leave the board differently, as by what they hit, their player goes one die at a time. */
    private fun List<BackgammonState>.shortest(): BackgammonState? = groupBy { it.left.size }.maxBy { it.key }.value.distinctBy { it.position }.singleOrNull()

    private fun BackgammonState.takenBackTo(before: BackgammonState) = if (stage is Stage.Moving) copy(stage = stage.copy(before = before)) else this

    private fun BackgammonState.stepped(step: Step): BackgammonState {
        val last = trips.lastOrNull()?.takeIf { it.to == step.from }
        val trip = Trip(turn, last?.from ?: step.from, step.to, hits = last?.hits == true || position.hits(turn, step))
        val went = (if (last == null) trips else trips.dropLast(1)) + trip
        val words = went.joinToString { it.words } + if (went.any { it.hits }) ", and hits!" else ""
        val after = copy(position = position.after(turn, step), stage = Stage.Moving(left - step.die), trips = went, said = Notice("moves $words", turn))

        return if (after.position.farthest(turn) == OFF) after.borneOff() else after
    }

    private fun BackgammonState.borneOff(): BackgammonState = when {
        position[turn.other, OFF] > 0 -> wonBy(turn)
        position.farthest(turn.other) < across(HOME) -> wonBy(turn, worth = 2, " with a gammon")
        else -> wonBy(turn, worth = 3, " with a backgammon")
    }

    private fun BackgammonState.wonBy(winner: Seat, worth: Int = 1, how: String = ""): BackgammonState {
        val points = worth * stakes
        val scored = if (target == 1) "" else if (points == 1) ", for 1 point" else ", for $points points"

        return copy(scores = scores.adding { if (winner in it) points else 0 }, stage = Stage.Over, said = Notice("wins$how$scored", winner))
    }

    private val BackgammonState.canDouble get() = cube != null && cube.owner != turn.other

    private val BackgammonState.stakes get() = cube?.stakes ?: 1

    private fun BackgammonState.offered(): BackgammonState = copy(stage = Stage.Doubled, said = Notice("wants to play for ${stakes * 2}", turn))

    private fun BackgammonState.accepted(): BackgammonState =
        copy(stage = Stage.Rolling, cube = Cube(stakes * 2, owner = turn.other), said = Notice("accepts, so the game is worth ${stakes * 2}", turn.other))
}
