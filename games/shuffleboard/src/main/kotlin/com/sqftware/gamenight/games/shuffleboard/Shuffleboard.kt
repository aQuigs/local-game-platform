package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.pow
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sides
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toldAsSpin
import com.sqftware.gamenight.table.unscored
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.written
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** How many disks each side slides in a round. */
internal const val EACH = 4

/** An inch and a foot, in meters. */
internal const val INCH = 0.0254
internal const val FOOT = 12 * INCH

/** Whether three or four each play alone, with a color of disks for everyone, rather than as two sides. It is one rule for every shuffleboard. */
val freeForAll = RuleOption.Switch("shuffleboard.freeForAll", "Free-for-all", default = false)

enum class Step {
    AIM,
    SLIDE,

    /** The disk just slid lies where it stopped, for everyone to see. */
    STOPPED,

    /** All of them have been slid and have stopped, and the round is scored. */
    SCORED,
}

@Serializable
data class ShuffleState(
    val rules: Rules,
    /** The side that slides first this round, of [sides]. */
    val first: Int,
    val scores: Scores,
    /** The side that slid first in the first round, whose disks are of a bed's first color, as those of whoever comes after it are of the next. */
    val opened: Int = first,
    /** The round at whose end the sides were first tied at the target or past it, for a game that is then played on for more than one. */
    val tied: Int? = null,
    val round: Int = 0,
    /** This round's, in the order they are slid in. */
    val disks: List<Slider> = emptyList(),
    /** How many of them have been slid. */
    val slid: Int = 0,
    /** All of them as they lay before the last was slid. */
    val before: List<Slider> = emptyList(),
    val step: Step = Step.AIM,
    /** How far along the bed the disk that slides has come. */
    val along: Double = 0.0,
    val strikes: Int = 0,
    val falls: Int = 0,
    val said: Notice? = null,
) {
    /** In the order they slide in: each a seat alone, or partners. */
    val sides: List<Set<Seat>> get() = scores.keys.toList()

    /** Of [sides], whose disk is slid [nth] in the round. */
    fun side(nth: Int): Int = (first + nth) % sides.size

    val last: Slider get() = disks[slid - 1]

    /** Who slides [side]'s disks this round: partners stand at opposite ends, and each round is slid from the end where the last one stopped. */
    fun shooter(side: Int = side(slid)): Seat = sides[side].let { it.elementAt(round % it.size) }

    /** Which of a bed's colors a [side]'s disks are, and whose disks are of a [color]. */
    fun color(side: Int): Int = (side - opened).mod(sides.size)

    fun sideOf(color: Int): Int = (opened + color) % sides.size

    /** As if these had been [laid] where they are, as the first of the round's that are slid, with the rest where they wait, at a [step] of it. */
    internal fun lying(laid: List<Slider>, step: Step) = copy(disks = laid + disks.drop(laid.size), slid = laid.size, step = step, before = disks)
}

/**
 * Shuffleboard on whatever it is played on: two sides, or up to four players in a [freeForAll], slide [EACH] disks each down a long bed, in turn and from alternate
 * ends, for where they stop, to one of so many points, the middle of these [targets] unless chosen. A finger pushes a disk as a hand or a cue does, and lets it go.
 * What all its disks are slid in is a round, which the game may have [called] something else.
 */
abstract class Shuffleboard(internal val glide: Glide, private val push: Push, targets: List<Int>, private val called: String) : Game<ShuffleState> {
    internal val bed: Lane.Bed = glide.bed

    val targetOption by lazy { RuleOption.Pick("${name.lowercase().filter { it != ' ' }}.target", "Points to win", choices = targets, default = targets[targets.size / 2]) }

    override val options by lazy { listOf(targetOption, freeForAll) }

    /** What whoever slides next is told to do. */
    protected abstract val ask: String

    /** Where the [nth] disk of a round waits, and where one of a [side] is put down once it is next. */
    protected abstract fun ShuffleState.waits(nth: Int, side: Int): Slider

    protected abstract fun ShuffleState.starts(side: Int): Vector

    /** Whether a disk no longer counts where it lies, and is taken off. */
    protected abstract fun isOff(disk: Slider): Boolean

    /** What is said of where the disk just slid lies, once all have stopped. */
    protected abstract fun ShuffleState.lies(): String

    /** How far along the bed the disks taken off are laid beside it. */
    protected abstract val asideAt: ClosedRange<Double>

    /** Whether a disk that fell into the gutter may stay where it landed. */
    protected abstract fun isAside(disk: Slider): Boolean

    /** Once a round is over: the scores, what is said of them, and which side slides first in the next. */
    protected abstract fun ShuffleState.scored(): ShuffleState

    /** What a game knows of each seat's play, besides its best round and the score after each. */
    protected abstract val counted: List<Stat<ShuffleState>>

    /** What is said of a round in which nobody scores. */
    protected val nobodyScores get() = Notice("Nobody scores this $called")

    override val stats by lazy { Stats(*counted.toTypedArray(), mostScored("Best $called") { it.scores }, rounds = Rounds(called, points = { it.scores }) { isRoundOver }) }

    override val players = 2..4
    override val serializer = ShuffleState.serializer()
    override val category = GameCategory.COORDINATION
    override val hasHands = false

    internal val board = PileId("board")
    internal val shoot = Move.Shoot(board, from = 0, behind = 0)

    override fun start(players: Int, rules: Rules, seed: Long): ShuffleState {
        val sides = if (rules[freeForAll]) seats(players).map(::setOf) else sides(players)

        return ShuffleState(rules, first = Random(seed).nextInt(sides.size), scores = sides.associateWith { 0 }).racked()
    }

    override fun teams(players: Int, rules: Rules) = if (players > 2 && !rules[freeForAll]) Teams(listOf("Team 1", "Team 2"), most = 2) else null

    override fun teamed(state: ShuffleState, teams: List<Int>) = state.copy(scores = unscored(teams)).racked()

    /** With every disk put back for a new round. */
    private fun ShuffleState.racked() = copy(disks = List(EACH * sides.size) { waits(it, side(it)) }, slid = 0, said = Notice("goes first", shooter(first))).aiming()

    /** With the next disk put down to be slid. */
    private fun ShuffleState.aiming() = copy(disks = disks.with(slid, Slider(side(slid), starts(side(slid)))), step = Step.AIM, along = 0.0)

    override fun choices(state: ShuffleState, seat: Seat): List<Choice<ShuffleState>> =
        if (state.step == Step.AIM && seat == state.shooter()) listOf(shoot.then { state.pushed(it) }) else emptyList()

    private fun ShuffleState.pushed(shot: Move.Shoot): ShuffleState {
        val at = bed.letGo(shot.from ?: 0, shot.behind ?: 0)

        return copy(disks = disks.with(slid, push.of(shot, Slider(side(slid), at))), slid = slid + 1, before = disks, step = Step.SLIDE, along = at.y, said = null)
    }

    override fun waitingOn(state: ShuffleState, able: Set<Seat>) = if (state.step == Step.SLIDE) setOf(state.shooter(state.last.side)) else able

    override fun onward(state: ShuffleState) = when (state.step) {
        Step.AIM -> null
        Step.SLIDE -> state.slidOn()
        Step.STOPPED -> if (state.slid < state.disks.size) state.aiming() else state.scored().copy(step = Step.SCORED, along = bed.long)
        Step.SCORED -> state.takeIf { outcome(it) == null }?.copy(round = state.round + 1)?.racked()
    }

    override fun pause(state: ShuffleState) = when (state.step) {
        Step.SLIDE -> TICK.seconds
        Step.STOPPED -> 1.5.seconds
        else -> 4.seconds
    }

    /** With every disk going on for a tick, those that wait too, which one may slide back into. */
    private fun ShuffleState.slidOn(): ShuffleState {
        val slide = glide.slid(disks)
        val now = copy(disks = slide.disks, strikes = strikes + slide.strikes, falls = falls + slide.falls)
        val on = now.copy(along = maxOf(along, minOf(now.last.at.y, bed.long)))

        return if (on.disks.any { it.isMoving }) on else on.stopped()
    }

    /** Once all have stopped: what is said of the disk just slid, and of any it knocked off, and those taken off. */
    private fun ShuffleState.stopped(): ShuffleState {
        val off = (0 until slid - 1).count { !isOff(before[it]) && isOff(disks[it]) }
        val knocked = if (off > 0) " and knocks ${if (off == 1) "one" else "$off"} off" else ""

        return copy(disks = cleared(), said = Notice(lies() + knocked, shooter(last.side)), step = Step.STOPPED)
    }

    /** The disks once all have stopped, with any that no longer count laid in the gutter beside the bed, as near where they stopped as [asideAt] has it, clear of any there. */
    private fun ShuffleState.cleared() = disks.indices.fold(disks) { now, index ->
        val disk = now[index]
        if (index >= slid || !isOff(disk) || disk.down > 0 && isAside(disk)) return@fold now

        val x = (if (disk.at.x < 0) -1 else 1) * (bed.half + bed.gutter / 2)
        val near = disk.at.y.coerceIn(asideAt)
        val y = (0..Lane.DISKS).flatMap { listOf(-it, it) }.map { near + it * 2 * bed.radius }
            .firstOrNull { y -> y in asideAt && now.none { it.down > 0 && (it.at - Vector(x, y)).length < 2 * bed.radius } } ?: near

        now.with(index, disk.copy(at = Vector(x, y), speed = Vector.NONE, spins = 0.0, down = bed.deep))
    }

    override fun view(state: ShuffleState, seat: Seat): TableView {
        val isAiming = state.step == Step.AIM
        val lane = Lane(
            bed,
            state.disks.map { Lane.Disk(state.color(it.side), fine(it.at.x), fine(it.at.y), -fine(it.down), it.turn(bed).told, Vector3(0.0, 0.0, it.spins).toldAsSpin) },
            next = state.slid.takeIf { isAiming },
            along = fine(state.along),
            scores = state.sides.indices.map { state.scores.getValue(state.sides[state.sideOf(it)]) },
            strikes = state.strikes,
            falls = state.falls,
        )

        return TableView(
            listOf(PileView(board, name, PileLayout.STACK, listOf(lane), kind = PieceKind.LANE)),
            state.said,
            state.scores.facts(),
            partners = state.sides.firstOrNull { seat in it }.orEmpty() - seat,
            ask = if (isAiming && seat == state.shooter()) ask else "",
            // Nobody pushes by mistake
            holdsTaps = false,
        )
    }
}

private fun fine(meters: Double) = (meters * Lane.FINE).roundToInt()

internal val Change<ShuffleState>.isRoundOver get() = before.step != Step.SCORED && after.step == Step.SCORED

/** Points told as they add up, "7 + 8 − 10 = 5", or "8" alone. */
internal fun added(points: List<Int>): String {
    val terms = points.drop(1).joinToString("") { if (it < 0) " − ${-it}" else " + $it" }

    return if (points.size > 1) "${points.first().written}$terms = ${points.sum().written}" else points.sum().written
}

/** The disks of [seat]'s as a round that it slid them in is over. */
internal fun Change<ShuffleState>.scoredBy(seat: Seat): List<Slider> = if (isRoundOver) after.disks.filter { after.shooter(it.side) == seat } else emptyList()

/**
 * How a finger's push becomes a disk's: one that goes at an ordinary pace sends it off at a [medium] speed, in meters a second, and none faster than the [hardest]. The
 * farther apart fingers are, in how fast and which way they go, the less apart pushes are, as a hand on a real disk is steadier than a finger on glass. One
 * that swings to the right as it lets go turns it clockwise, and one [byHand] spins it besides as fast as the way of the finger turns, which a cue cannot.
 */
class Push(private val medium: Double, private val hardest: Double, private val byHand: Boolean) {
    fun of(shot: Move.Shoot, disk: Slider): Slider {
        val aside = Move.Shoot.radians(shot.toward).let { if (it > PI) it - 2 * PI else it }
        val toward = (aside * STEADIER).coerceIn(-WIDEST, WIDEST)
        val fast = minOf(medium * pow(shot.fast / MEDIUM_FINGER, EVENER), hardest)
        val twisted = if (byHand) Move.Shoot.radians(shot.twist) else 0.0

        return disk.copy(speed = Vector(sin(toward), cos(toward)) * fast, spins = -toward * fast * TURNS - twisted)
    }

    private companion object {
        const val MEDIUM_FINGER = 2_500.0
        const val EVENER = 0.4
        const val STEADIER = 0.3
        const val WIDEST = 0.6
        const val TURNS = 8.0
    }
}
