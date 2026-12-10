package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class LuckState(
    /** Feeds each roll and moves on with every use, so a replay rolls the same. */
    val seed: Long,
    val rules: Rules,
    val scores: Scores,
    val turn: Seat,
    val dice: List<Piece>,
    /** How often each die has been rolled in this game. */
    val rolls: List<Int>,
    val said: Notice,
    /** Rolled in this turn and not yet held. */
    val points: Int = 0,
    /** Whether the dice were rolled and are yet to come to anything. */
    val isRolling: Boolean = false,
) {
    /** Whether the dice were rolled in this turn. */
    val isRolled get() = isRolling || points > 0
}

/** What a roll comes to, and how that is [said] of who rolled it. */
sealed interface Roll {
    val said: String

    data class Scores(val points: Int, override val said: String) : Roll

    data class LosesTurn(override val said: String) : Roll

    data class LosesAll(override val said: String) : Roll
}

/** A game in which each seat in turn rolls for as long as it dares, and holds to keep what it rolled, unless a bad roll loses it all first. */
abstract class PushYourLuck(key: String, private val kind: PieceKind, hold: String, private val held: String) : Game<LuckState> {
    val targetOption = RuleOption.Pick("$key.target", "Points to win", choices = listOf(50, 100), default = 100)

    final override val players = 2..8
    final override val medium = PieceKind.DIE
    final override val hasHands = false
    final override val isPassedAround = true

    val dice = PileId("dice")

    internal val hold = Move.Say(hold)

    /** As they lie before the first roll. */
    protected abstract fun unrolled(rules: Rules): List<Piece>

    protected abstract fun roll(rules: Rules, random: Random): List<Piece>

    internal abstract fun count(dice: List<Piece>): Roll

    override fun start(players: Int, rules: Rules, seed: Long): LuckState {
        val random = Random(seed)
        val first = seats(players).random(random)
        val dice = unrolled(rules)

        return LuckState(random.nextLong(), rules, seats(players).associate { setOf(it) to 0 }, first, dice, dice.map { 0 }, Notice("rolls first", first))
    }

    override fun choices(state: LuckState, seat: Seat): List<Choice<LuckState>> {
        val roll = Move.Roll(dice).then { state.rolled() }
        val held = hold.then { state.held() }

        return when {
            seat != state.turn -> emptyList()
            !state.isRolled -> listOf(roll)
            state.isEnough -> listOf(held)
            else -> listOf(held, roll)
        }
    }

    /** What a roll comes to, which nobody is to be told before the dice are still. */
    override fun onward(state: LuckState): LuckState? = if (state.isRolling) state.counted() else null

    override fun waitingOn(state: LuckState, able: Set<Seat>) = if (state.isRolling) setOf(state.turn) else able

    override fun outcome(state: LuckState): Outcome? = if (state.scores.values.any { it >= state.target }) state.scores.outcome() else null

    override fun view(state: LuckState, seat: Seat): TableView {
        // Until a turn's first roll, the last turn's dice still lie there
        val faded = if (state.isRolled) emptySet() else state.dice.indices.toSet()
        val pile = PileView(dice, "", PileLayout.ROW, state.dice, kind = kind, faded = faded, rolls = state.rolls, tally = if (state.points > 0) "+${state.points}" else "")

        return TableView(listOf(pile), outcome(state)?.lastWord() ?: state.said, listOf(Fact("First to", "${state.target}")) + state.scores.facts())
    }

    private val LuckState.target get() = rules[targetOption]

    private val LuckState.score get() = scores.getValue(setOf(turn))

    private val LuckState.isEnough get() = score + points >= target

    private fun LuckState.rolled(): LuckState {
        val random = Random(seed)

        return copy(seed = random.nextLong(), dice = roll(rules, random), rolls = rolls.map { it + 1 }, isRolling = true, said = Notice("is rolling", turn))
    }

    private fun LuckState.counted(): LuckState = when (val roll = count(dice)) {
        is Roll.Scores -> copy(points = points + roll.points, isRolling = false, said = Notice(roll.said, turn))
        is Roll.LosesTurn -> passed(0, Notice("${roll.said}${if (points > 0) " and loses $points" else ""}", turn, Sound.BUST))
        is Roll.LosesAll -> passed(-score, Notice("${roll.said} and loses everything", turn, Sound.BUST))
    }

    private fun LuckState.held(): LuckState = passed(points, Notice("$held and scores $points", turn))

    private fun LuckState.passed(scored: Int, said: Notice): LuckState = copy(
        scores = scores.adding { if (turn in it) scored else 0 },
        turn = Seat((turn.index + 1) % scores.size),
        points = 0,
        isRolling = false,
        said = said,
    )
}
