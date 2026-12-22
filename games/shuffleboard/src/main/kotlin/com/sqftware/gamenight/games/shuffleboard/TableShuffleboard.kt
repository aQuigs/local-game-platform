package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.with

private const val INCH = 0.0254

/** How far each zone reaches from the end of the table, in meters, and what a weight all the way over its line is worth. One that hangs over the end is a hanger. */
internal val ZONES = listOf(3 to 6 * INCH, 2 to 12 * INCH, 1 to Lane.Bed.TABLE.limit)
internal const val HANGER = 4

/** What a weight is worth where it lies. */
internal fun worth(weight: Slider): Int = Lane.Bed.TABLE.run {
    val left = long - weight.at.y

    when {
        weight.down > 0 -> 0
        left < radius -> HANGER
        else -> ZONES.firstOrNull { (_, reach) -> left + radius < reach }?.first ?: 0
    }
}

/** The weights that score: those of one side that lie nearer the end than all of the other's. */
internal fun scoring(weights: List<Slider>): List<Slider> {
    val inZones = weights.filter { worth(it) > 0 }.sortedByDescending { it.at.y }

    return inZones.takeWhile { it.side == inZones.first().side }
}

/** The game on a table, with weights of steel, by the rules of the Table Shuffleboard Association. */
object TableShuffleboard : Shuffleboard(Glide(Lane.Bed.TABLE, slowing = 0.28, springs = 0.85, grips = 0.12), Push(medium = 1.68, hardest = 3.0)) {
    val targetOption = RuleOption.Pick("tableshuffleboard.target", "Points to win", choices = listOf(7, 15, 21), default = 15)

    override val name = "Table Shuffleboard"
    override val options = listOf(targetOption)
    override val inPlay = MidGame(7, deal = 5)
    override val wire = 231
    override val ask = "Push your weight and let go before the foul line"

    override fun howToPlay(rules: Rules) = howToPlayAtATable(rules)

    // In a line up the gutter, the next one nearest whoever slides it
    override fun waits(nth: Int, side: Int) = Slider(side, Vector(bed.half + bed.gutter / 2, 0.42 + nth * 0.068), turned = nth * 2.4, down = bed.deep)

    override fun starts(side: Int) = Vector(0.0, 0.32)

    override fun ShuffleState.stopped(): ShuffleState {
        // Any on the table that scores nothing has not cleared the far foul line
        val isShort = last.down == 0.0 && worth(last) == 0
        val off = (0 until slid - 1).count { before[it].down == 0.0 && disks[it].down > 0 }
        val lies = when (val points = worth(last)) {
            HANGER -> "leaves a weight hanging over the end"
            0 -> if (isShort) "is short of the foul line, so the weight comes off" else "puts a weight in the gutter"
            else -> "puts a weight on the $points"
        }
        val knocked = if (off > 0) " and knocks ${if (off == 1) "one" else "$off"} off" else ""

        return copy(disks = if (isShort) disks.with(slid - 1, waits(slid - 1, last.side)) else disks, said = Notice(lies + knocked, shooter(last.side)))
    }

    override fun ShuffleState.scored(): ShuffleState {
        val counted = scoring(disks)
        val side = counted.firstOrNull()?.side ?: return copy(first = 1 - first, said = Notice("Nobody scores this round"))
        val points = counted.map(::worth)
        val sum = if (points.size > 1) points.joinToString(" + ") + " = " else ""

        return copy(scores = scores.adding { if (it == sides[side]) points.sum() else 0 }, first = side, said = Notice("scores $sum${points.sum()}", shooter(side)))
    }

    override fun outcome(state: ShuffleState): Outcome? = if (state.step == Step.SCORED) state.scores.outcomeAt(state.rules[targetOption]) else null

    override val stats: Stats<ShuffleState> = Stats(
        sum("Hangers") { seat -> scoredBy(seat).count { worth(it) == HANGER } },
        sum("Weights on the 3") { seat -> scoredBy(seat).count { worth(it) == 3 } },
        mostScored("Best round") { it.scores },
        rounds = Rounds("round", points = { it.scores }) { isRoundOver },
    )

    private val Change<ShuffleState>.isRoundOver get() = before.step != Step.SCORED && after.step == Step.SCORED

    /** The weights of [seat]'s that lie on the table as a round that it slid them in is over. */
    private fun Change<ShuffleState>.scoredBy(seat: Seat): List<Slider> = if (isRoundOver) after.disks.filter { after.shooter(it.side) == seat } else emptyList()
}
