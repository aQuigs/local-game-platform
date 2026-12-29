package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.exact.exp
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.Clacked
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.Way
import com.sqftware.gamenight.table.sortedByKey
import kotlin.math.roundToInt

/**
 * Where a part has the point it turns about, and how it is turned from standing straight, in radians: first leaned to the left as its player sees it, then
 * tipped away from them.
 */
internal data class Pose(val at: Vector3, val tip: Double = 0.0, val lean: Double = 0.0)

/**
 * How fast each moment of a launch is seen, of as fast as it goes, for each thing to be seen that would be over in a blink. In all, a launch takes about twice as long as a real one.
 */
internal enum class Moment(val pace: Double) { KICK(0.09), TIP(0.3), STAIRS(0.8), FOOT(0.35), HAND(0.2), ROLL(0.4), HOLE(0.5), FALL(0.22), FLIP(0.2), LAND(0.22), DROP(0.3), REST(1.0) }

/** What a launch is filmed on as it is worked out, step by step, to be seen at the pace of its moments, or as fast as it goes where that [isReal]. */
internal class Reel(private val isReal: Boolean = false) {
    private class Take(val from: Int, val poses: MutableList<Pose> = mutableListOf(), var rolls: IntRange? = null)

    private val takes = mutableMapOf<MovingPart, Take>()
    private val heard = mutableListOf<Triple<Clack, Int, Double>>()
    private val moments = mutableMapOf<Int, Moment>()

    /** Has a [moment] begin, so many [seconds] after a [step]. */
    fun comes(moment: Moment, step: Int, seconds: Double = 0.0) {
        if (!isReal) moments[(step + seconds / STEP).toInt().coerceAtLeast(0)] = moment
    }

    /** Shows a [part] at a [step], where it has stood since the last, and as it [rolls] on something. */
    fun show(part: MovingPart, step: Int, pose: Pose, rolls: Boolean = false) {
        val take = takes.getOrPut(part) { Take(step) }
        while (take.from + take.poses.size < step) take.poses += take.poses.last()
        take.poses += pose
        if (rolls) take.rolls = (take.rolls?.first ?: step)..step
    }

    /** Has a [clack] heard at a [step], as [loud] a part of its loudest. */
    fun hear(clack: Clack, step: Int, loud: Double = 1.0) {
        heard += Triple(clack, step, loud)
    }

    /** All of it as the screens are told of it, with only what moves. */
    fun develop(): ChainReaction {
        val seen = seen(maxOf(takes.values.maxOf { it.from + it.poses.size }, heard.maxOfOrNull { (_, step) -> step + 1 } ?: 0))

        return ChainReaction(takes.sortedByKey().mapValues { (_, take) -> take.developed(seen) }, heard(seen))
    }

    /** In which second each of so many [steps] is seen, by the paces of the moments, which ease into each other. A moment is slowed down to a little before it comes. */
    private fun seen(steps: Int): DoubleArray {
        val seen = DoubleArray(steps + 1)
        val coming = moments.sortedByKey().toList()
        var pace = moments[0]?.pace ?: 1.0

        for (step in 0 until steps) {
            val soon = step + (pace * SOON / STEP).toInt()
            val now = coming.lastOrNull { (from) -> from <= soon }?.second?.pace ?: 1.0
            pace += (now - pace) * (1 - exp(-EASES * STEP / pace))
            seen[step + 1] = seen[step] + STEP / pace
        }

        return seen
    }

    /** Two that come as one to the ear are one. */
    private fun heard(seen: DoubleArray) = heard.sortedBy { (_, step) -> step }.fold(mutableListOf<Clacked>()) { all, (clack, step, loud) ->
        val now = Clacked(clack, (seen[step] * 1000).roundToInt(), (loud * 100).roundToInt().coerceIn(1, 100))
        val same = all.indexOfLast { it.clack == clack && now.at - it.at in 0..AS_ONE }

        all.apply { if (same < 0) this += now else this[same] = this[same].let { it.copy(loud = maxOf(it.loud, now.loud)) } }
    }

    private fun Take.developed(seen: DoubleArray): Way {
        fun frame(step: Int) = (seen[step] * ChainReaction.FRAMES).toInt()

        // From the last frame that it still waits in, since it is seen as in its first until then
        val first = frame(from)
        val last = from + poses.lastIndex
        val shown = (first..frame(last)).map { frame ->
            val step = seen.asList().binarySearch(frame.toDouble() / ChainReaction.FRAMES).let { if (it < 0) -it - 1 else it }
            poses[(step - from).coerceIn(0, poses.lastIndex)]
        } + poses.last()
        fun each(unit: Double, of: (Pose) -> Double) = shown.map { (of(it) * unit).roundToInt() }.let { if (it.distinct().size == 1) it.take(1) else it }

        return Way(
            first, shown.size, each(HUNDREDTHS) { it.at.x }, each(HUNDREDTHS) { it.at.z }, each(HUNDREDTHS) { -it.at.y }, each(THOUSANDTHS) { it.tip }, each(THOUSANDTHS) { it.lean },
            rolls?.let { listOf(frame(it.first) - first, frame(it.last) - first) }.orEmpty(),
        )
    }

    private companion object {
        /** How long before a moment it is slowed down to, in seconds as they are seen, and how soon its pace is there. */
        const val SOON = 0.1
        const val EASES = 11.0

        /** How many milliseconds apart two sounds are not told apart. */
        const val AS_ONE = 15

        const val HUNDREDTHS = 100.0
        const val THOUSANDTHS = 1000.0
    }
}
