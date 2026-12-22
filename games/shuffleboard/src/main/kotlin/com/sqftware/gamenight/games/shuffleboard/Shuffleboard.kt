package com.sqftware.gamenight.games.shuffleboard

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
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.sides
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toldAsSpin
import com.sqftware.gamenight.table.unscored
import com.sqftware.gamenight.table.with
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

enum class Step {
    AIM,
    SLIDE,

    /** The disk just slid lies where it stopped, for everyone to see. */
    STOPPED,

    /** All of them have been slid and have stopped, and the round is scored. */
    SCORED,
}

data class ShuffleState(
    val rules: Rules,
    /** The side that slides first this round, of [sides]. */
    val first: Int,
    val scores: Scores,
    /** The side that slid first in the first round, whose disks are of a bed's first color. */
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
    /** The first's and then the second's: a seat alone, or partners. */
    val sides: List<Set<Seat>> get() = scores.keys.toList()

    /** Of [sides], whose disk is slid [nth] in the round. */
    fun side(nth: Int): Int = (first + nth) % 2

    val last: Slider get() = disks[slid - 1]

    /** Who slides [side]'s disks this round: partners stand at opposite ends, and each round is slid from the end where the last one stopped. */
    fun shooter(side: Int = side(slid)): Seat = sides[side].let { it.elementAt(round % it.size) }
}

/**
 * Shuffleboard on whatever it is played on: two sides slide four disks each down a long bed, in turn and from alternate ends, for where they stop. A finger pushes
 * a disk as a hand or a cue does, and lets it go.
 */
abstract class Shuffleboard(private val glide: Glide, private val push: Push) : Game<ShuffleState> {
    internal val bed: Lane.Bed = glide.bed

    /** What whoever slides next is told to do. */
    protected abstract val ask: String

    /** Where the [nth] disk of a round waits, and where one of a [side] is put down once it is next. */
    protected abstract fun ShuffleState.waits(nth: Int, side: Int): Slider

    protected abstract fun ShuffleState.starts(side: Int): Vector

    /** Once all have stopped: what is said of the disk just slid, and any that no longer count taken off. */
    protected abstract fun ShuffleState.stopped(): ShuffleState

    /** Once a round is over: the scores, what is said of them, and which side slides first in the next. */
    protected abstract fun ShuffleState.scored(): ShuffleState

    override val players = 2..4
    override val category = GameCategory.MARBLES
    override val hasHands = false

    internal val board = PileId("board")
    internal val shoot = Move.Shoot(board, from = 0, behind = 0)

    override fun start(players: Int, rules: Rules, seed: Long) = ShuffleState(rules, first = Random(seed).nextInt(2), scores = sides(players).associateWith { 0 }).racked()

    override fun teams(players: Int, rules: Rules) = if (players > 2) Teams(listOf("Team 1", "Team 2"), most = 2) else null

    override fun teamed(state: ShuffleState, teams: List<Int>) = state.copy(scores = unscored(teams)).racked()

    /** With every disk put back for a new round. */
    private fun ShuffleState.racked() = copy(disks = List(Lane.DISKS) { waits(it, side(it)) }, slid = 0, said = Notice("goes first", shooter(first))).aiming()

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
        Step.STOPPED -> if (state.slid < Lane.DISKS) state.aiming() else state.scored().copy(step = Step.SCORED, along = bed.long)
        Step.SCORED -> state.takeIf { outcome(it) == null }?.copy(round = state.round + 1)?.racked()
    }

    override fun pause(state: ShuffleState) = when (state.step) {
        Step.SLIDE -> TICK.seconds
        Step.STOPPED -> 1.5.seconds
        else -> 4.seconds
    }

    /** With all that is slid going on for a tick. Those yet to be slid are not in play. */
    private fun ShuffleState.slidOn(): ShuffleState {
        val slide = glide.slid(disks.take(slid))
        val now = copy(disks = slide.disks + disks.drop(slid), strikes = strikes + slide.strikes, falls = falls + slide.falls)
        val on = now.copy(along = maxOf(along, minOf(now.last.at.y, bed.long)))

        return if (on.disks.any { it.isMoving }) on else on.stopped().copy(step = Step.STOPPED)
    }

    override fun view(state: ShuffleState, seat: Seat): TableView {
        val isAiming = state.step == Step.AIM
        val lane = Lane(
            bed,
            state.disks.map { Lane.Disk(it.side xor state.opened, fine(it.at.x), fine(it.at.y), -fine(it.down), it.turn(bed).told, Vector3(0.0, 0.0, it.spins).toldAsSpin) },
            next = state.slid.takeIf { isAiming },
            along = fine(state.along),
            scores = List(2) { state.scores.getValue(state.sides[it xor state.opened]) },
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

/** The disks of [seat]'s as a round that it slid them in is over. */
internal fun Change<ShuffleState>.scoredBy(seat: Seat): List<Slider> = if (isRoundOver) after.disks.filter { after.shooter(it.side) == seat } else emptyList()

/**
 * How a finger's push becomes a disk's: one that goes at an ordinary pace sends it off at a [medium] speed, in meters a second, and none faster than the [hardest]. The
 * farther apart fingers are, in how fast and which way they go, the less apart pushes are, as a hand on a real disk is steadier than a finger on glass.
 */
class Push(private val medium: Double, private val hardest: Double) {
    fun of(shot: Move.Shoot, disk: Slider): Slider {
        val aside = Move.Shoot.radians(shot.toward).let { if (it > PI) it - 2 * PI else it }
        val toward = (aside * STEADIER).coerceIn(-WIDEST, WIDEST)
        val fast = minOf(medium * (shot.fast / MEDIUM_FINGER).pow(EVENER), hardest)

        // A hand that swings to the right turns it clockwise as it lets go
        return disk.copy(speed = Vector(sin(toward), cos(toward)) * fast, spins = -toward * fast * TURNS)
    }

    private companion object {
        const val MEDIUM_FINGER = 2_500.0
        const val EVENER = 0.4
        const val STEADIER = 0.3
        const val WIDEST = 0.6
        const val TURNS = 8.0
    }
}
