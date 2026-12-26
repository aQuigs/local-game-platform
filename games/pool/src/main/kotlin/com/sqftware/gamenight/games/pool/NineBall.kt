package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random

internal const val NINE = 9

/** How far a push out has come, which whoever shoots after the break may call: the cue ball then need not hit a thing, and the other player says who shoots from where it stops. */
enum class PushOut { NONE, OFFERED, CALLED, PLAYED }

data class Nine(
    /** How many times in a row each seat has fouled. */
    val fouls: List<Int> = listOf(0, 0),
    val pushOut: PushOut = PushOut.NONE,
) : Kept {
    override val isAsking get() = pushOut == PushOut.PLAYED
}

/** Pool in the order of the balls' numbers, by the rules of the World Pool-Billiard Association of 2025. */
object NineBall : Pool<Nine>(NINE, Nine()) {
    val callOption = calling("pool.nine.call", NINE, default = NOTHING)

    val weakOption = RuleOption.Switch("pool.nine.weak", "Weak break is a foul", default = true)
    val pushOption = RuleOption.Switch("pool.nine.push", "Push out after the break", default = true)
    val breakOption = RuleOption.Switch("pool.nine.break", "9 on the break wins", default = true)
    val threeOption = RuleOption.Switch("pool.nine.three", "Three fouls in a row lose", default = true)

    override val name = "9-Ball Pool"
    override val overview = "Every shot has to hit the lowest ball on the table first. Whoever sinks the 9 wins, even early, by knocking another ball into it."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val wire = 277
    override val options = listOf(callOption, lineOption, weakOption, pushOption, breakOption, threeOption, missOption, cushionOption)
    // The 9 goes in off the 3, with five others left
    override val inPlay = MidGame(21, deal = 11)

    override fun howToPlay(rules: Rules) = howToPlayNineBall(rules)

    /** In a diamond, the 1 in front, the 9 in the middle, on the foot spot, and the rest as they come. */
    override fun racked(seed: Long): List<Ball> {
        val random = Random(seed)
        val rest = (2..8).shuffled(random)

        return (listOf(1) + rest.take(3) + NINE + rest.drop(3)).racked(rows = listOf(1, 2, 3, 2, 1), front = PoolTable.FOOT_SPOT - 2 * BEHIND, random)
    }

    private val PoolState<Nine>.isPushingOut get() = kept.pushOut == PushOut.CALLED

    override fun PoolState<Nine>.targets() = if (isPushingOut) left else left.take(1)

    override fun PoolState<Nine>.first() = targets().singleOrNull()

    override fun PoolState<Nine>.calls() = when (rules[callOption]) {
        EVERY -> left
        ONLY_LAST -> listOf(NINE)
        else -> emptyList()
    }

    override fun PoolState<Nine>.sayings(): List<Choice<PoolState<Nine>>> = when (kept.pushOut) {
        PushOut.NONE -> emptyList()
        PushOut.OFFERED -> listOf(Move.Say("Push out").then { copy(kept = kept.copy(pushOut = PushOut.CALLED), said = Notice("calls a push out", seat)) })
        PushOut.CALLED -> listOf(Move.Say("Don't push out").then { copy(kept = kept.copy(pushOut = PushOut.OFFERED), said = null) })
        PushOut.PLAYED -> listOf(
            Move.Say("They shoot").then { handed(seat.other, Notice("hands the shot back", seat), kept.copy(pushOut = PushOut.NONE)) },
            Move.Say("I shoot").then { handed(seat, Notice("takes the shot", seat), kept.copy(pushOut = PushOut.NONE)) },
        )
    }

    override fun PoolState<Nine>.judged(shot: Shot): PoolState<Nine> {
        val foul = if (isPushingOut) shot.scratch else shot.foul(rules) ?: shot.weakness?.takeIf { isBreak && rules[weakOption] }?.let { "fouls: $it" }
        val now = Nine(
            kept.fouls.with(seat, if (foul == null) 0 else kept.fouls[seat.index] + 1),
            if (foul == null && isPushingOut) PushOut.PLAYED else if (foul == null && isBreak && rules[pushOption]) PushOut.OFFERED else PushOut.NONE,
        )
        val spotted = if (NINE in shot.made) ", and the 9 comes back" else ""

        return when {
            foul != null && rules[threeOption] && now.fouls[seat.index] == MOST_FOULS -> copy(winner = seat.other, foul = foul, said = Notice("fouls a third time in a row and loses", seat))
            foul != null -> handed(seat.other, Notice(foul + spotted, seat), now, Reach.ANYWHERE, foul)
            isPushingOut -> handed(seat.other, Notice("pushes out$spotted", seat), now)
            shot.miss != null -> handed(seat.other, Notice(shot.miss + spotted, seat), now)
            NINE in shot.made && isNineGood(shot) -> copy(winner = seat, said = Notice("sinks the 9 and wins", seat))
            shot.made.isEmpty() -> handed(seat.other, null, now)
            isBreak -> handed(seat, Notice("sinks ${shot.made.size} on the break$spotted", seat), now)
            if (rules[callOption] == EVERY) hasSunkCall(shot) else shot.made != listOf(NINE) -> handed(seat, Notice("sinks ${(shot.made - NINE).told}$spotted", seat), now)
            else -> handed(seat.other, Notice(uncalled(shot), seat), now)
        }
    }

    /** Whether the 9 that a good shot sank wins by it. */
    private fun PoolState<Nine>.isNineGood(shot: Shot) = if (isBreak) rules[breakOption] else rules[callOption] == NOTHING || cue.ball == NINE && hasSunkCall(shot)

    override fun PoolState<Nine>.facts() = if (rules[threeOption]) seats(2).map { Fact("Fouls in a row", COUNTED[kept.fouls[it.index]], setOf(it)) } else emptyList()

    override fun PoolState<Nine>.described() = left.told

    private val List<Int>.told get() = map { "the $it" }.listed()

    override fun PoolState<Nine>.goal() = when {
        isPushingOut -> "Push out: roll the cue ball anywhere"
        rules[threeOption] && kept.fouls[seat.index] == MOST_FOULS - 1 -> "Hit the ${left.first()} first: a third foul in a row loses"
        else -> "Hit the ${left.first()} first"
    }

    private const val MOST_FOULS = 3

    /** In words, as a number beside a name is taken for a score. */
    private val COUNTED = listOf("none", "one", "two", "three")
}
