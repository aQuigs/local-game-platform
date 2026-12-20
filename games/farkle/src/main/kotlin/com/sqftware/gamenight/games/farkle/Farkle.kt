package com.sqftware.gamenight.games.farkle

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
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
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.choices
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random

enum class Stage {
    /** The dice lie as the last turn left them. */
    STARTING,

    /** The dice are thrown, and yet to come to anything. */
    THROWN,
    KEEPING,

    /** The winner has been told. */
    OVER,
}

data class FarkleState(
    /** Feeds each roll and moves on with every use, so a replay rolls the same dice. */
    val seed: Long,
    val rules: Rules,
    val scores: Scores,
    val turn: Seat,
    val said: Notice,
    /** The dice last rolled. */
    val loose: List<Int> = Die.faces.toList(),
    /** Those kept since all six were last rolled. */
    val kept: List<Int> = emptyList(),
    /** What was kept in this turn, which is yet to be banked. */
    val points: Int = 0,
    val stage: Stage = Stage.STARTING,
    /** In this game. */
    val rolls: Int = 0,
    /** Who was first to reach the target, after whom each of the others has one more turn. */
    val leader: Seat? = null,
)

/** Farkle: in turn, each seat rolls six dice, keeps some that score and rolls the rest for as long as it dares, and banks what it has before a roll scores nothing. */
object Farkle : Game<FarkleState> {
    val targetOption = RuleOption.Pick("farkle.target", "Points to win", choices = listOf(5_000, 10_000), default = 10_000)
    val openingOption = RuleOption.Pick("farkle.opening", "Points to get on the board", choices = listOf(0, 500, 1_000), default = 500, words = mapOf(0 to "Any"))
    val onesOption = RuleOption.Pick("farkle.ones", "Three 1s score", choices = listOf(300, 1_000), default = 300)

    override val name = "Farkle"
    override val players = 2..8
    override val options = listOf(targetOption, openingOption, onesOption)
    override val category = GameCategory.DICE
    override val inPlay = MidGame(25, deal = 2)
    override val hasHands = false
    override val isPassedAround = true
    override val wire = 146

    val dice = PileId("dice")
    val kept = PileId("kept")

    internal val roll = Move.Roll(dice)

    private const val ALL = 6

    override fun howToPlay(rules: Rules): List<Lesson> {
        val target = rules[targetOption].grouped
        val opening = rules[openingOption]

        return paragraphs(
            "Have the most points once someone has reached $target.",
            "On your turn, roll the six dice. All that score start out picked, and a tap puts one back. Keep at least one and roll the rest, as many times as you like. What you keep adds to your points for the turn.",
            "A 1 scores 100 and a 5 scores 50. Other numbers only score in sets: three of a kind score 100 times their number, but three 1s score ${rules[onesOption].grouped}. Four, five or six of a kind, a straight, three pairs and two triplets score more.",
            "A set has to come in one roll. A 5 you kept earlier and two more from this roll are only single 5s.",
            "If all six dice score, you have hot dice: keep them all, and you can roll all six again.",
            "But if nothing you roll scores, that's a Farkle: you lose all your points for the turn, and it's the next player's turn.",
            "Bank before that happens, and your points for the turn are added to your score, with everything that scores in your last roll.",
            "The first time you bank, you need at least ${opening.grouped} points from that turn.".takeIf { opening > 0 },
            "Once someone reaches $target, everyone else has one last turn to beat them.",
        )
    }

    override fun worths(rules: Rules): List<Worth> = rules.scoring.worths

    override fun start(players: Int, rules: Rules, seed: Long): FarkleState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return FarkleState(random.nextLong(), rules, seats(players).associate { setOf(it) to 0 }, first, Notice("rolls first", first))
    }

    override fun choices(state: FarkleState, seat: Seat): List<Choice<FarkleState>> = when {
        seat != state.turn -> emptyList()
        state.stage == Stage.KEEPING -> state.keepings()
        else -> listOf(roll.then { state.rolled(ALL, "is rolling") })
    }

    override fun premoves(state: FarkleState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(roll))

    /** What a roll comes to, which nobody is to be told before the dice are still, and who has won, which comes after how the last turn ended. */
    override fun onward(state: FarkleState): FarkleState? = when {
        state.stage == Stage.THROWN -> state.counted()
        state.stage == Stage.STARTING && state.turn == state.leader -> state.copy(stage = Stage.OVER, said = state.scores.outcome().lastWord())
        else -> null
    }

    override fun waitingOn(state: FarkleState, able: Set<Seat>) = if (state.stage == Stage.THROWN) setOf(state.turn) else able

    override fun outcome(state: FarkleState): Outcome? = if (state.stage == Stage.OVER) state.scores.outcome() else null

    override val stats: Stats<FarkleState> = Stats(
        mostScored("Best turn", FarkleState::scores),
        count("Hot dice") { seat -> before.turn == seat && before.stage == Stage.THROWN && before.isHot },
        count("Farkles") { seat -> farkles(seat) },
        sum("Points lost") { seat -> if (farkles(seat)) before.points else 0 },
        rounds = Rounds("turn", points = FarkleState::scores) { after.turn != before.turn },
    )

    private fun Change<FarkleState>.farkles(seat: Seat) = before.turn == seat && before.stage == Stage.THROWN && after.turn != seat

    // Keeping every die rolls them all again
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.positions?.size != view.pile(dice)?.pieces?.size

    override fun view(state: FarkleState, seat: Seat): TableView {
        val isUnderWay = state.stage == Stage.THROWN || state.stage == Stage.KEEPING
        fun row(id: PileId, dice: List<Int>) = PileView(id, "", PileLayout.SPREAD, dice.map(::orange), kind = PieceKind.DIE, faded = if (isUnderWay) emptySet() else dice.indices.toSet())

        val piles = listOf(
            row(kept, state.kept).copy(tally = if (state.points > 0) "+${state.points.grouped}" else ""),
            row(dice, state.loose).copy(place = PilePlace.InMiddle, rolls = state.loose.map { state.rolls }, picked = if (state.stage == Stage.KEEPING) state.scorers() else emptySet()),
        )
        val goals = listOfNotNull(
            if (state.leader == null) Fact("First to", state.target.grouped) else Fact("Last round, to beat", state.scores.values.max().grouped),
            state.short.takeIf { it > 0 }?.let { Fact("Needs ${it.grouped} more to bank") },
        )

        return TableView(piles, state.said, goals + state.scores.map { (side, score) -> Fact("Score", score.grouped, side) })
    }

    private val Rules.scoring get() = Scoring(get(onesOption))

    private val FarkleState.target get() = rules[targetOption]

    private val FarkleState.score get() = scores.getValue(setOf(turn))

    /** What the turn comes to if it is banked now. */
    private val FarkleState.banking get() = points + if (stage == Stage.KEEPING) hauls().values.maxOf { it.points } else 0

    /** How much more the turn has to come to before it can be banked, if any. */
    private val FarkleState.short get() = if (score > 0) 0 else rules[openingOption] - banking

    /** Whether all the dice last rolled score. */
    private val FarkleState.isHot get() = rules.scoring.of(loose) != null

    /** All that may be kept of the dice last rolled, by their positions. */
    private fun FarkleState.hauls(): Map<List<Int>, Haul> {
        val scoring = rules.scoring

        return loose.choices().mapNotNull { positions -> scoring.of(positions.map(loose::get))?.let { positions to it } }.toMap()
    }

    /** The positions of all the dice last rolled that score, which can always be kept together. */
    private fun FarkleState.scorers(): Set<Int> = hauls().keys.maxBy { it.size }.toSet()

    private fun FarkleState.keepings(): List<Choice<FarkleState>> {
        val bank = Move.Say("Bank ${banking.grouped}").then { copy(points = banking).banked() }

        return listOfNotNull(bank.takeIf { short <= 0 }) + hauls().map { (positions, haul) ->
            val left = (loose.size - positions.size).takeIf { it > 0 } ?: ALL
            val next = if (left == ALL) "all $ALL" else "$left"

            Move.Play(dice, positions, Farkle.kept, word = "Keep ${haul.points.grouped}, roll $next").then {
                copy(kept = kept + positions.map(loose::get).sorted(), points = points + haul.points).rolled(left, "keeps ${haul.points.grouped} and rolls $next ${if (left == 1) "die" else "dice"}")
            }
        }
    }

    private fun FarkleState.rolled(count: Int, said: String): FarkleState {
        val random = Random(seed)

        return copy(seed = random.nextLong(), loose = List(count) { Die.faces.random(random) }, kept = if (count == ALL) emptyList() else kept, rolls = rolls + 1, stage = Stage.THROWN, said = Notice(said, turn))
    }

    private fun FarkleState.counted(): FarkleState {
        val best = hauls().values.maxByOrNull { it.points } ?: return passed(Notice("farkles${if (points > 0) " and loses ${points.grouped}" else ""}", turn, Sound.BUST))
        val said = if (isHot) Notice("has hot dice, worth ${best.points.grouped}", turn, Sound.CHEER) else Notice("rolls ${best.name}, worth ${best.points.grouped}", turn)

        return copy(stage = Stage.KEEPING, said = said)
    }

    private fun FarkleState.banked(): FarkleState {
        val total = score + points
        val isFirst = leader == null && total >= target
        val said = Notice("banks ${points.grouped}${if (isFirst) " and reaches ${total.grouped}! One last turn for everyone else" else ""}", turn)

        return copy(scores = scores.adding { if (turn in it) points else 0 }, leader = if (isFirst) turn else leader).passed(said)
    }

    private fun FarkleState.passed(said: Notice) = copy(turn = Seat((turn.index + 1) % scores.size), points = 0, stage = Stage.STARTING, said = said)
}
