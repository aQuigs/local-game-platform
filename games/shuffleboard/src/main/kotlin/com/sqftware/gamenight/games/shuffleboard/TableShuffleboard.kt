package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.with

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
object TableShuffleboard : Shuffleboard(
    // Its makers set a table a hundredth of an inch hollow across, so that a weight slid along a side drifts some 6 inches toward the middle
    Glide(Lane.Bed.TABLE, slowing = 0.28, springs = 0.85, grips = 0.12, heavyAt = 0.0095, hollow = 0.00025),
    Push(medium = 1.68, hardest = 3.0, byHand = true),
    targets = listOf(7, 15, 21),
    called = "round",
) {
    override val name = "Table Shuffleboard"
    override val overview = "The long wooden table at the bar. Slide your weights down the sand, as close to the far edge as you dare, and knock the others off."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val inPlay = MidGame(7, deal = 5)
    override val wire = 234
    override val ask = "Push your weight and let go before the foul line"

    override fun howToPlay(rules: Rules) = howToPlayAtATable(rules)

    // In a line up the gutter, the next one nearest whoever slides it
    override fun ShuffleState.waits(nth: Int, side: Int) = Slider(side, Vector(bed.half + bed.gutter / 2, 0.42 + nth * 0.068), turned = nth * 2.4, down = bed.deep)

    override fun ShuffleState.starts(side: Int) = Vector(0.0, 0.32)

    override fun isOff(disk: Slider) = disk.down > 0

    /** Whether the weight just slid lies on the table, yet scores nothing, so it has not cleared the far foul line. */
    private val ShuffleState.isShort get() = last.down == 0.0 && worth(last) == 0

    override fun ShuffleState.lies() = when (val points = worth(last)) {
        HANGER -> "leaves a weight hanging over the end"
        0 -> if (isShort) "is short of the foul line, so the weight comes off" else "puts a weight in the gutter"
        else -> "puts a weight on the $points"
    }

    override fun ShuffleState.cleared() = if (isShort) disks.with(slid - 1, waits(slid - 1, last.side)) else disks

    override fun ShuffleState.scored(): ShuffleState {
        val scorers = scoring(disks)
        val side = scorers.firstOrNull()?.side ?: return copy(first = 1 - first, said = nobodyScores)
        val points = scorers.map(::worth)

        return copy(scores = scores.adding { if (it == sides[side]) points.sum() else 0 }, first = side, said = Notice("scores ${added(points)}", shooter(side)))
    }

    override fun outcome(state: ShuffleState): Outcome? = if (state.step == Step.SCORED) state.scores.outcomeAt(state.rules[targetOption]) else null

    override val counted = listOf<Stat<ShuffleState>>(
        sum("Hangers") { seat -> scoredBy(seat).count { worth(it) == HANGER } },
        sum("Weights on the 3") { seat -> scoredBy(seat).count { worth(it) == 3 } },
    )
}
