package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

internal const val NINE = 9

/** How far a push out has come, which whoever shoots after the break may call: the cue ball then need not hit a thing, and the other player says who shoots from where it stops. */
enum class PushOut { NONE, OFFERED, CALLED, PLAYED }

@Serializable
data class Nine(
    /** How many times in a row each seat has fouled. */
    val fouls: List<Int> = listOf(0, 0),
    val pushOut: PushOut = PushOut.NONE,
) : Kept {
    override val asks get() = if (pushOut == PushOut.PLAYED) "Who shoots?" else null
}

/** Pool in the order of the balls' numbers, by the rules of the World Pool-Billiard Association of 2025. */
object NineBall : Pool<Nine>(Nine()) {
    override val callOption = calling("pool.nine.call", NINE, default = NOTHING)

    val weakOption = RuleOption.Switch("pool.nine.weak", "Weak break is a foul", default = true)
    val pushOption = RuleOption.Switch("pool.nine.push", "Push out after the break", default = true)
    val breakOption = RuleOption.Switch("pool.nine.break", "9 on the break wins", default = true)
    val threeOption = RuleOption.Switch("pool.nine.three", "Three fouls in a row lose", default = true)

    override val name = "9-Ball Pool"
    override val overview = "Every shot has to hit the lowest ball on the table first. Whoever sinks the 9 wins, even early, by knocking another ball into it."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = PoolState.serializer(Nine.serializer())
    override val wire = 278
    override val options = listOf(callOption, lineOption, strayOption, weakOption, pushOption, breakOption, threeOption, missOption, cushionOption)
    // The 1 goes in, then the 2
    override val inPlay = MidGame(7, deal = 36)

    override fun howToPlay(rules: Rules) = howToPlayNineBall(rules)

    /** In a diamond, the 1 in front, the 9 in the middle, on the foot spot, and the rest as they come. */
    override fun racked(seed: Long): List<Ball> {
        val random = Random(seed)
        val rest = (2..8).shuffled(random)

        return (listOf(1) + rest.take(3) + NINE + rest.drop(3)).racked(rows = listOf(1, 2, 3, 2, 1), random, spot = 2)
    }

    private val PoolState<Nine>.isPushingOut get() = kept.pushOut == PushOut.CALLED

    override fun PoolState<Nine>.targets() = if (isPushingOut) left else left.take(1)

    override fun PoolState<Nine>.first() = targets().singleOrNull()

    override fun PoolState<Nine>.calls() = when {
        isPushingOut || rules[callOption] == NOTHING -> emptyList()
        rules[callOption] == ONLY_LAST -> listOf(NINE)
        else -> left
    }

    override fun PoolState<Nine>.missing() = listOf(NINE) - left.toSet()

    override fun PoolState<Nine>.sayings(): List<Choice<PoolState<Nine>>> = when (kept.pushOut) {
        // It cannot be taken back: a second tap on its button would do that unseen, and the shot then be a foul
        PushOut.NONE, PushOut.CALLED -> emptyList()
        PushOut.OFFERED -> listOf(Move.Say("Push out").then { copy(kept = kept.copy(pushOut = PushOut.CALLED), said = Notice("calls a push out", seat)) })
        PushOut.PLAYED -> listOf(
            Move.Say("They shoot").then { handed(seat.other, Notice("hands the shot back", seat), Nine(kept.fouls)) },
            Move.Say("I shoot").then { handed(seat, Notice("takes the shot", seat), Nine(kept.fouls)) },
        )
    }

    override fun PoolState<Nine>.judged(shot: Shot): PoolState<Nine> {
        val foul = if (isPushingOut) shot.scratch else shot.foul(rules) ?: shot.weakness?.takeIf { isBreak && rules[weakOption] }?.let { "fouls: $it" }
        val next = when {
            foul != null -> PushOut.NONE
            isPushingOut -> PushOut.PLAYED
            isBreak && rules[pushOption] -> PushOut.OFFERED
            else -> PushOut.NONE
        }
        val now = Nine(kept.fouls.with(seat, if (foul == null) 0 else kept.fouls[seat.index] + 1), next)
        val spotted = if (NINE in shot.made) ", and the 9 comes back" else ""
        fun on(to: Seat, said: String, inHand: Reach? = null) = handed(to, Notice(said + spotted, seat), now, inHand, foul)

        return when {
            foul != null && rules[threeOption] && now.fouls[seat.index] == MOST_FOULS -> copy(kept = now, winner = seat.other, foul = foul, said = Notice("fouls a third time in a row and loses", seat))
            foul != null -> on(seat.other, foul, Reach.ANYWHERE)
            isPushingOut -> on(seat.other, "pushes out")
            shot.miss != null -> on(seat.other, shot.miss.orEmpty())
            NINE in shot.made && (if (isBreak) rules[breakOption] else isAsCalled(NINE, shot)) -> copy(kept = now, winner = seat, said = Notice("sinks the 9 and wins", seat))
            shot.made.isEmpty() -> handed(seat.other, null, now)
            isBreak -> on(seat, "sinks ${shot.made.told} on the break")
            if (rules[callOption] == EVERY) hasSunkCall(shot) else shot.made != listOf(NINE) -> on(seat, "sinks ${(shot.made - NINE).told}")
            else -> on(seat.other, uncalled(shot))
        }
    }

    override fun PoolState<Nine>.facts() = if (rules[threeOption]) seats(2).map { Fact(COUNTED[kept.fouls[it.index]], seats = setOf(it)) } else emptyList()

    override fun PoolState<Nine>.described() = left.told.ifEmpty { "no balls left" }

    private val List<Int>.told get() = map { "the $it" }.listed()

    override fun PoolState<Nine>.goal() = if (isPushingOut) "Roll the cue ball anywhere" else "Hit the ${left.first()} first"

    private const val MOST_FOULS = 3

    private val COUNTED = listOf("No fouls", "1 foul", "2 fouls in a row, a third loses", "3 fouls in a row")
}
