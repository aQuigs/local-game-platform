package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.tieAt
import kotlin.math.abs
import kotlin.math.hypot

private const val FOOT = 0.3048

/** How wide the lines of a court are painted, and how far from the far baseline its dead line lies. */
internal const val LINE = 0.0254
internal const val DEAD_LINE = 13.5 * FOOT

/** The zones of the far triangle and the kitchen behind it, by what a disc wholly in one is worth, and how far each reaches from the far baseline. */
internal val COURT_ZONES = listOf(-10 to 1.5 * FOOT, 7 to 4.5 * FOOT, 8 to 7.5 * FOOT, 10 to 10.5 * FOOT)
private val KITCHEN = COURT_ZONES.first().second
private val TIP = COURT_ZONES.last().second

/** How far the sides of the triangle are from the middle of the court where it meets the kitchen, and those of the kitchen at the baseline. */
private const val SIDE = 2.5 * FOOT
private const val EDGE = 3 * FOOT

/** The colors of the sides, by the one whose disks are yellow, that slid first in the first frame. */
private val COLORS = listOf("yellow", "black")

/** How far in from the side of the far triangle, or of the kitchen behind it, a point so far [across] from the middle and [back] from the far baseline lies. */
private fun inFromSide(across: Double, back: Double): Double {
    val (wide, slope) = if (back < KITCHEN) EDGE - (EDGE - SIDE) * back / KITCHEN to (EDGE - SIDE) / KITCHEN else SIDE * (TIP - back) / (TIP - KITCHEN) to SIDE / (TIP - KITCHEN)

    return (wide - across) / hypot(1.0, slope)
}

/** How far from the far baseline a disc lies, and how far clear of it a line must be for it to touch none. */
private val Slider.back get() = Lane.Bed.COURT.long - at.y
private val clear = Lane.Bed.COURT.radius + LINE / 2

/** The game on a court, with discs of plastic pushed by a cue, by the rules of the National Shuffleboard Association. */
object DeckShuffleboard : Shuffleboard(Glide(Lane.Bed.COURT, slowing = 0.67, springs = 0.8, grips = 0.12), Push(medium = 3.2, hardest = 4.5)) {
    val targetOption = RuleOption.Pick("deckshuffleboard.target", "Points to win", choices = listOf(50, 75, 100), default = 75)

    override val name = "Deck Shuffleboard"
    override val options = listOf(targetOption)
    override val inPlay = MidGame(7, deal = 3)
    override val wire = 232
    override val ask = "Push your disc with the cue and let go"

    override fun howToPlay(rules: Rules) = howToPlayOnACourt(rules)

    /** What a disc is worth where it lies: the zone it is wholly in, touching no line but the triangle in the kitchen, which only parts the sides' discs before they are shot. */
    internal fun worth(disc: Slider): Int {
        val zone = COURT_ZONES.indexOfFirst { (_, reach) -> disc.back < reach }
        if (disc.down > 0 || zone < 0) return 0

        val (points, reach) = COURT_ZONES[zone]
        val from = COURT_ZONES.getOrNull(zone - 1)?.second ?: 0.0
        val across = abs(disc.at.x)
        // The 7s and 8s lie each side of the center line
        val isSplit = points == 7 || points == 8
        val fits = disc.back - from > clear && reach - disc.back > clear && inFromSide(across, disc.back) > clear && (!isSplit || across > clear)

        return if (fits) points else 0
    }

    /** Whether a disc is dead, to be taken off as it stops: one in the alley, one not touching the far dead line, or one wholly past the far baseline. */
    internal fun isDead(disc: Slider) = disc.down > 0 || disc.back - clear > DEAD_LINE || disc.back + clear < 0

    /** Whether partners shoot from either end, who keep the lead for two frames. */
    private val ShuffleState.hasPartners get() = sides.any { it.size > 1 }

    /** Which side leads a [round], which yellow does in the first, and how many more are played after a tie. */
    private fun ShuffleState.leads(round: Int) = opened xor (if (hasPartners) round / 2 else round) % 2
    private val ShuffleState.extra get() = if (hasPartners) 4 else 2

    /** Whether a round is one at whose end the game may be over: not while it is played on after a tie. */
    private fun ShuffleState.mayEnd(round: Int) = tied?.let { (round - it) % extra == 0 } ?: true

    /** Which half of the kitchen a side's discs wait in, from where they are shot: yellow's on the right at the head, where the first frame is shot from, and on the left at the foot. */
    private fun ShuffleState.half(side: Int) = if ((side == opened) == (round % 2 == 0)) 1.0 else -1.0

    // In a row at the back of the kitchen, beside the triangle that parts the sides
    override fun ShuffleState.waits(nth: Int, side: Int) = Slider(side, Vector(half(side) * (0.17 + nth / 2 * 0.165), 0.1), turned = nth * 2.4)

    override fun ShuffleState.starts(side: Int) = Vector(half(side) * 0.3, 0.3)

    override fun ShuffleState.stopped(): ShuffleState {
        val off = (0 until slid - 1).count { before[it].down == 0.0 && isDead(disks[it]) }
        val lies = when {
            last.back + clear < 0 -> "sends a disc off the end"
            last.down > 0 -> "puts a disc in the alley"
            isDead(last) -> "is short of the dead line, so the disc comes off"
            worth(last) == -10 -> "puts a disc in the 10 off"
            worth(last) > 0 -> "puts a disc on the ${worth(last)}"
            last.back - clear > TIP -> "leaves a disc short of the triangle"
            inFromSide(abs(last.at.x), last.back) < -clear -> "leaves a disc beside the triangle"
            else -> "leaves a disc on a line"
        }
        val knocked = if (off > 0) " and knocks ${if (off == 1) "one" else "$off"} off" else ""

        return copy(disks = disks.mapIndexed { index, disc -> if (index < slid && isDead(disc)) disc.offCourt() else disc }, said = Notice(lies + knocked, shooter(last.side)))
    }

    /** Pushed off the court into the alley beside it, as a dead disc is pulled, but for one that lies there already. */
    private fun Slider.offCourt() = if (down > 0 && abs(at.x) > Lane.Bed.COURT.half) this else Lane.Bed.COURT.run {
        copy(at = Vector((if (at.x < 0) -1 else 1) * (half + gutter / 2), at.y.coerceIn(radius, long - radius)), speed = Vector.NONE, spins = 0.0, down = deep)
    }

    override fun ShuffleState.scored(): ShuffleState {
        val points = sides.indices.map { side -> disks.filter { it.side == side }.map(::worth).filter { it != 0 } }
        val now = scores.adding { side -> points[sides.indexOf(side)].sum() }
        val target = rules[targetOption]
        val after = copy(scores = now, first = leads(round + 1), tied = tied ?: round.takeIf { now.tieAt(target, "") != null })
        val tie = now.tieAt(if (tied == null) target else Int.MIN_VALUE, if (hasPartners) "four frames" else "two frames").takeIf { after.mayEnd(round) }
        val told = sides.indices.sortedBy { it xor opened }.filter { points[it].isNotEmpty() }.map { side -> "${COLORS[side xor opened]} scores ${added(points[side])}" }

        return after.copy(said = tie ?: Notice(if (told.isEmpty()) "Nobody scores this frame" else told.joinToString(" and ").replaceFirstChar { it.uppercase() }))
    }

    override fun outcome(state: ShuffleState): Outcome? = state.takeIf { it.step == Step.SCORED && it.mayEnd(it.round) }?.run {
        // Played on after a tie, the higher score wins, at the target or not
        scores.outcomeAt(if (tied == null) rules[targetOption] else Int.MIN_VALUE)
    }

    override val stats: Stats<ShuffleState> = Stats(
        sum("Discs on the 10") { seat -> scoredBy(seat).count { worth(it) == 10 } },
        sum("Discs in the 10 off") { seat -> scoredBy(seat).count { worth(it) == -10 } },
        mostScored("Best frame") { it.scores },
        rounds = Rounds("frame", points = { it.scores }) { isRoundOver },
    )
}

/** Points told as they add up, "7 + 8 − 10 = 5", or "8" alone. */
private fun added(points: List<Int>): String {
    val terms = points.drop(1).joinToString("") { if (it < 0) " − ${-it}" else " + $it" }

    return if (points.size > 1) "${signed(points.first())}$terms = ${signed(points.sum())}" else signed(points.sum())
}

/** So many points, with a minus sign rather than a hyphen. */
internal fun signed(points: Int) = if (points < 0) "−${-points}" else "$points"
