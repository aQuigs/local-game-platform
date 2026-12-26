package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import kotlin.math.abs
import kotlinx.serialization.Serializable

/** How heavy a ball is for a cue, and how much of its speed the tip bounces back with. */
private const val LIGHTER = 6.0 / 19
private const val TIP = 0.75

/** How near a cushion a ball lies that is frozen to it, in meters. */
private const val FROZEN = 0.0005

/** How many object balls a break that sinks none has to drive to a cushion. */
private const val DRIVEN = 4

/** Struck with [cue], level: the farther from its middle, the more of the stroke spins it rather than sends it on. */
internal fun Ball.struckWith(cue: PoolCue): Ball {
    val (aside, above) = cue.aside / 1000.0 to cue.above / 1000.0
    val fast = cue.fast / 1000.0 * (1 + TIP) / (1 + LIGHTER + 2.5 * (aside * aside + above * above))
    val speed = cue.way * fast

    return copy(speed = speed, spins = Vector3(-speed.y * above, speed.x * above, fast * aside) * (2.5 / PoolTable.BALL))
}

private val Ball.isFrozen get() = abs(at.x) > PoolTable.WIDE / 2 - reach() - FROZEN || abs(at.y) > PoolTable.LONG / 2 - reach() - FROZEN

internal fun List<Ball>.frozen(): Set<Int> = filter { it.isFrozen }.map { it.number }.toSet()

private val Vector.isPastLine get() = y > PoolTable.HEAD_STRING

/** What came of a shot so far that the rules ask of it. */
@Serializable
data class Shot(
    /** Those that its player may hit first. */
    val targets: List<Int>,

    /** Whether the cue ball was shot from behind the head string, which it then has to pass, or hit a ball past it. */
    val fromBehind: Boolean,

    /** Those that lie against a cushion, which do not come to one until they have left it. */
    val frozen: Set<Int>,

    /** What the cue ball hit first. */
    val first: Int? = null,
    val sunk: List<Pair<Int, Pocket>> = emptyList(),

    /** The object balls that came to a cushion, and whether any ball did after that first hit. */
    val railed: Set<Int> = emptySet(),
    val hasRailed: Boolean = false,
    val hasPassed: Boolean = false,
) {
    val isScratched: Boolean get() = sunk.any { it.first == 0 }

    /** The object balls that fell, in order. */
    val made: List<Int> get() = sunk.map { it.first } - 0

    internal fun on(roll: Roll): Shot = roll.met.fold(this) { shot, meeting -> shot.on(meeting) }.run {
        copy(frozen = frozen intersect roll.balls.frozen(), hasPassed = hasPassed || first == null && roll.balls.any { it.number == 0 && it.at.isPastLine })
    }

    private fun on(meeting: Meeting): Shot = when (meeting) {
        is Meeting.WithCueBall -> if (first != null) this else copy(first = meeting.ball, hasPassed = hasPassed || meeting.isPastLine)
        is Meeting.WithCushion -> if (meeting.ball in frozen) this else copy(hasRailed = hasRailed || first != null, railed = if (meeting.ball == 0) railed else railed + meeting.ball)
        is Meeting.WithPocket -> copy(sunk = sunk + (meeting.ball to meeting.pocket))
    }

    /** What it hit first instead of what it had to, if it did. */
    internal val miss: String? get() = if (first in targets) null else if (first == null) "hits no ball" else "hits the $first first"

    internal val scratch: String? get() = if (isScratched) "scratches" else null

    /** What is weak about it as a break, if anything. */
    internal val weakness: String? get() = if (made.isEmpty() && railed.size < DRIVEN) "drives fewer than four balls to a cushion" else null

    /** What its player did wrong by [rules], if anything. */
    internal fun foul(rules: Rules): String? = when {
        scratch != null -> scratch
        miss != null -> "fouls: $miss".takeIf { rules[Pool.missOption] }
        fromBehind && !hasPassed -> "fouls: doesn't pass the line"
        !hasRailed && made.isEmpty() && rules[Pool.cushionOption] -> "fouls: drives no ball to a cushion"
        else -> null
    }
}
