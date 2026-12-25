package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.tieAt
import com.sqftware.gamenight.table.with
import kotlin.math.abs
import kotlin.math.hypot

/** How wide the lines of a court are painted, and how far from the far baseline its dead line lies. */
internal const val LINE = INCH
internal const val DEAD_LINE = 13.5 * FOOT

/** The zones of the far triangle and the kitchen behind it, by what a disc wholly in one is worth, and how far each reaches from the far baseline. */
private val COURT_ZONES = listOf(-10 to 1.5 * FOOT, 7 to 4.5 * FOOT, 8 to 7.5 * FOOT, 10 to 10.5 * FOOT)
private val KITCHEN = COURT_ZONES.first().second
private val TIP = COURT_ZONES.last().second

/** How far the sides of the triangle are from the middle of the court where it meets the kitchen. They go on straight to the baseline, around the kitchen. */
private const val SIDE = 2.5 * FOOT

/** The colors of the sides, from that of the one that slid first in the first frame. */
private val COLORS = listOf("yellow", "black", "red", "blue")

/** How far in from a side of the far triangle, or of the kitchen behind it, a point so far [across] from the middle and [back] from the far baseline lies. */
private fun inFromSide(across: Double, back: Double): Double {
    val slope = SIDE / (TIP - KITCHEN)

    return (slope * (TIP - back) - across) / hypot(1.0, slope)
}

/** What a disc that touches a line scores, by how far inside a zone its middle must be for it to score there, in times as far as a line must be clear of it to touch none, and what How to play [tells] of it. */
enum class OnALine(val word: String, val inside: Int, val tells: String) {
    /** By the rules of the National Shuffleboard Association. */
    NOTHING("Doesn't count", 1, "It must touch no line, though the triangle that parts the kitchen does not count as one."),

    /** The lowest zone it touches, as in table shuffleboard. */
    ALWAYS("Always counts", -1, "One on a line scores the lowest zone it touches."),
    MIDDLE("Middle decides", 0, "One on a line scores the zone its middle lies in."),
}

internal val Rules.onALine get() = OnALine.entries[this[DeckShuffleboard.lineOption]]

/** The game on a court, with discs of plastic pushed by a cue, by the rules of the National Shuffleboard Association. */
object DeckShuffleboard : Shuffleboard(Glide(Lane.Bed.COURT, slowing = 0.67, springs = 0.8, grips = 0.12), Push(medium = 3.2, hardest = 7.0, byHand = false), targets = listOf(50, 75, 100), called = "frame") {
    override val name = "Deck Shuffleboard"
    override val overview = "Shuffleboard as on a cruise ship. Push discs down the court with a cue, land on the high numbers, and knock the other side into 10 off."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val inPlay = MidGame(7, deal = 3)
    override val wire = 274
    override val ask = "Push your disc with the cue and let go"

    val lineOption = RuleOption.Pick("deckshuffleboard.line", "Disc on a line", OnALine.entries.indices.toList(), default = 0, words = OnALine.entries.associate { it.ordinal to it.word })

    override val options by lazy { super.options + lineOption }

    override fun howToPlay(rules: Rules) = howToPlayOnACourt(rules)

    /** How far from the far baseline a disc lies, and how far clear of it a line must be for it to touch none. */
    private val Slider.back get() = bed.long - at.y
    internal val clear = bed.radius + LINE / 2

    /** What a disc is worth where it lies: the lowest zone its middle is far enough inside for what one [on] a line scores. The triangle in the kitchen is no line, since it only parts the sides' discs before they are shot. */
    internal fun worth(disc: Slider, on: OnALine): Int {
        if (disc.down > 0) return 0

        val inside = on.inside * clear
        val across = abs(disc.at.x)

        return COURT_ZONES.mapIndexedNotNull { zone, (points, reach) ->
            val from = COURT_ZONES.getOrNull(zone - 1)?.second ?: 0.0
            // The 7s and 8s lie each side of the center line
            val isSplit = points == 7 || points == 8

            points.takeIf { disc.back - from > inside && reach - disc.back > inside && inFromSide(across, disc.back) > inside && (!isSplit || across >= inside) }
        }.minOrNull() ?: 0
    }

    private fun ShuffleState.worth(disc: Slider) = worth(disc, rules.onALine)

    /** Whether a disc is dead, to be taken off as it stops: one in the alley, one not touching the far dead line, or one wholly past the far baseline. */
    internal fun isDead(disc: Slider) = disc.down > 0 || disc.isShort || disc.isPast

    private val Slider.isShort get() = back - clear > DEAD_LINE
    private val Slider.isPast get() = back + clear < 0

    /** For how many frames in a row a side leads: partners at either end each lead from theirs. */
    private val ShuffleState.lead get() = if (sides.any { it.size > 1 }) 2 else 1

    /** Which side leads a [round], which yellow does in the first. */
    private fun ShuffleState.leads(round: Int) = sideOf(round / lead % sides.size)

    /** How many frames it takes for every side to lead as many. */
    private val ShuffleState.turns get() = sides.size * lead

    /** Whether the game may be over at the end of this frame: not while it is played on after a tie, until every side has led as many. */
    private val ShuffleState.mayEnd get() = tied?.let { (round - it) % turns == 0 } ?: true

    /** The score to reach with more than any other side to win, or any score while ties are played on. */
    private val ShuffleState.goal get() = if (tied == null) rules[targetOption] else Int.MIN_VALUE

    /** Which half of the kitchen a side's discs wait in, from where they are shot: yellow's on the right at the head, where the first frame is shot from, and on the left at the foot, as every other color's. */
    private fun ShuffleState.half(side: Int) = if (color(side) % 2 == round % 2) 1.0 else -1.0

    // Two by two toward the outer corners of the kitchen, so that the next may be drawn back between them, and any third and fourth color's behind those
    override fun ShuffleState.waits(nth: Int, side: Int): Slider {
        val own = nth / sides.size
        val (row, column) = own / 2 + (if (color(side) < 2) 0 else 2) to own % 2

        return Slider(side, Vector(half(side) * (0.5 + column * 0.165), 0.26 - row * 0.165), turned = nth * 2.4)
    }

    override fun ShuffleState.starts(side: Int) = Vector(half(side) * 0.3, 0.3)

    override fun isOff(disk: Slider) = isDead(disk)

    override fun ShuffleState.lies(): String {
        val points = worth(last)

        return when {
            last.isPast -> "sends a disc off the end"
            last.down > 0 -> "puts a disc in the alley"
            last.isShort -> "is short of the dead line, so the disc comes off"
            points == -10 -> "puts a disc in the 10 off"
            points > 0 -> "puts a disc on the $points"
            last.back - clear > TIP -> "leaves a disc short of the triangle"
            inFromSide(abs(last.at.x), last.back) < -clear -> "leaves a disc beside the triangle"
            else -> "leaves a disc on a line"
        }
    }

    // Pulled into the alley beside where it lies, clear of any there already
    override fun ShuffleState.cleared() = disks.indices.fold(disks) { now, index ->
        val disc = now[index]
        if (index >= slid || !isDead(disc) || disc.down > 0 && abs(disc.at.x) > bed.half) return@fold now

        val x = (if (disc.at.x < 0) -1 else 1) * (bed.half + bed.gutter / 2)
        val near = disc.at.y.coerceIn(bed.radius, bed.long - bed.radius)
        val y = (0..Lane.DISKS).flatMap { listOf(-it, it) }.map { near + it * 2 * bed.radius }
            .firstOrNull { y -> y in bed.radius..bed.long - bed.radius && now.none { it.down > 0 && (it.at - Vector(x, y)).length < 2 * bed.radius } } ?: near

        now.with(index, disc.copy(at = Vector(x, y), speed = Vector.NONE, spins = 0.0, down = bed.deep))
    }

    override fun ShuffleState.scored(): ShuffleState {
        val points = sides.indices.map { side -> disks.filter { it.side == side }.map { worth(it) }.filter { it != 0 } }
        val now = scores.adding { side -> points[sides.indexOf(side)].sum() }
        val tie = now.tieAt(goal, "${listOf("two", "three", "four")[turns - 2]} frames")
        val after = copy(scores = now, first = leads(round + 1), tied = tied ?: round.takeIf { tie != null })
        val told = sides.indices.mapNotNull { color -> points[sideOf(color)].takeIf { it.isNotEmpty() }?.let { "${COLORS[color]} scores ${added(it)}" } }

        return after.copy(said = tie?.takeIf { after.mayEnd } ?: if (told.isEmpty()) nobodyScores else Notice(capitalized(told.listed())))
    }

    override fun outcome(state: ShuffleState): Outcome? = state.takeIf { it.step == Step.SCORED && it.mayEnd }?.run { scores.outcomeAt(goal) }

    override val counted = listOf<Stat<ShuffleState>>(
        sum("Discs on the 10") { seat -> scoredBy(seat).count { after.worth(it) == 10 } },
        sum("Discs in the 10 off") { seat -> scoredBy(seat).count { after.worth(it) == -10 } },
    )
}
