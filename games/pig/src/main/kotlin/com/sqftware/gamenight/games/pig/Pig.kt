package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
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

data class PigState(
    /** Feeds each roll and moves on with every use, so a replay rolls the same dice. */
    val seed: Long,
    val scores: Scores,
    val target: Int,
    val turn: Seat,
    val dice: List<Die>,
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

/** Pig: in turn, each seat rolls for as long as it dares, and holds to keep what it rolled. A 1 loses it all. */
object Pig : Game<PigState> {
    val targetOption = RuleOption.Pick("pig.target", "Points to win", choices = listOf(50, 100), default = 100)
    val twoDiceOption = RuleOption.Switch("pig.twoDice", "Two dice", default = false)

    override val name = "Pig"
    override val players = 2..8
    override val options = listOf(targetOption, twoDiceOption)
    override val medium = PieceKind.DIE
    override val hasHands = false
    override val isPassedAround = true

    val dice = PileId("dice")

    internal val hold = Move.Say("Hold")

    override fun howToPlay(rules: Rules): List<String> {
        val two = rules[twoDiceOption]

        return listOf(
            "Be the first to ${rules[targetOption]} points.",
            "On your turn, roll ${if (two) "both dice" else "the die"} as many times as you like. Each roll adds what you roll to your points for the turn.",
            "But if you roll a 1${if (two) " on either die" else ""}, you lose all your points for the turn, and it's the next player's turn." +
                if (two) " Roll two 1s, and you lose your whole score too." else "",
            "Hold before that happens, and your points for the turn are added to your score.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): PigState {
        val random = Random(seed)
        val first = seats(players).random(random)
        val dice = List(if (rules[twoDiceOption]) 2 else 1) { Die(Die.faces.last) }

        return PigState(random.nextLong(), seats(players).associate { setOf(it) to 0 }, rules[targetOption], first, dice, dice.map { 0 }, Notice("rolls first", first))
    }

    override fun choices(state: PigState, seat: Seat): List<Choice<PigState>> {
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
    override fun onward(state: PigState): PigState? = if (state.isRolling) state.counted() else null

    override fun waitingOn(state: PigState, able: Set<Seat>) = if (state.isRolling) setOf(state.turn) else able

    override fun outcome(state: PigState): Outcome? = if (state.scores.values.any { it >= state.target }) state.scores.outcome() else null

    override fun view(state: PigState, seat: Seat): TableView {
        // Until a turn's first roll, the last turn's dice still lie there
        val faded = if (state.isRolled) emptySet() else state.dice.indices.toSet()
        val pile = PileView(dice, "", PileLayout.ROW, state.dice, kind = PieceKind.DIE, faded = faded, rolls = state.rolls, tally = if (state.points > 0) "+${state.points}" else "")

        return TableView(listOf(pile), outcome(state)?.lastWord() ?: state.said, listOf(Fact("First to", "${state.target}")) + state.scores.facts())
    }

    private val PigState.score get() = scores.getValue(setOf(turn))

    private val PigState.isEnough get() = score + points >= target

    private fun PigState.rolled(): PigState {
        val random = Random(seed)

        return copy(
            seed = random.nextLong(),
            dice = dice.map { Die(Die.faces.random(random)) },
            rolls = rolls.map { it + 1 },
            isRolling = true,
            said = Notice("is rolling", turn),
        )
    }

    private fun PigState.counted(): PigState {
        val faces = dice.map { it.face }

        return when (faces.count { it == 1 }) {
            0 -> copy(points = points + faces.sum(), isRolling = false, said = Notice("rolls ${if (faces.size == 1) "a " else ""}${faces.joinToString(" and ")}", turn))
            1 -> passed(0, Notice("rolls a 1${if (points > 0) " and loses $points" else ""}", turn, Sound.BUST))
            else -> passed(-score, Notice("rolls two 1s and loses everything", turn, Sound.BUST))
        }
    }

    private fun PigState.held(): PigState = passed(points, Notice("holds and scores $points", turn))

    private fun PigState.passed(scored: Int, said: Notice): PigState = copy(
        scores = scores.adding { if (turn in it) scored else 0 },
        turn = Seat((turn.index + 1) % scores.size),
        points = 0,
        isRolling = false,
        said = said,
    )
}
