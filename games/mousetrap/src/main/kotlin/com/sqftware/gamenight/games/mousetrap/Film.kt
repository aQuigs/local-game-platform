package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.Clacked
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.Way
import java.util.EnumMap
import kotlin.math.roundToInt

/**
 * Where a part has the point it turns about, and how it is turned from standing straight, in radians: first leaned to the left as its player sees it, then
 * tipped away from them.
 */
internal data class Pose(val at: Vector3, val tip: Double = 0.0, val lean: Double = 0.0)

/** What a launch is filmed on as it is worked out, step by step. */
internal class Reel {
    private class Take(val from: Int, val poses: MutableList<Pose> = mutableListOf(), var rolls: IntRange? = null)

    private val takes = EnumMap<MovingPart, Take>(MovingPart::class.java)
    private val heard = mutableListOf<Clacked>()

    /** Shows a [part] at a [step], where it has stood since the last, and as it [rolls] on something. */
    fun show(part: MovingPart, step: Int, pose: Pose, rolls: Boolean = false) {
        val take = takes.getOrPut(part) { Take(step) }
        while (take.from + take.poses.size < step) take.poses += take.poses.last()
        take.poses += pose
        if (rolls) take.rolls = (take.rolls?.first ?: step)..step
    }

    /** Has a [clack] heard at a [step], as [loud] a part of its loudest. Two that come as one to the ear are one. */
    fun hear(clack: Clack, step: Int, loud: Double = 1.0) {
        val now = Clacked(clack, (step * STEP * 1000).roundToInt(), (loud * 100).roundToInt().coerceIn(1, 100))
        val same = heard.indexOfLast { it.clack == clack && now.at - it.at in 0..AS_ONE }

        if (same < 0) heard += now else heard[same] = heard[same].let { it.copy(loud = maxOf(it.loud, now.loud)) }
    }

    /** All of it as the screens are told of it, with only what moves. */
    fun develop() = ChainReaction(takes.mapValues { (_, take) -> take.developed() }, heard.sortedBy { it.at })

    private fun Take.developed(): Way {
        // From the last frame that it still waits in, since it is seen as in its first until then
        val first = from / EACH
        val shown = (first * EACH until from + poses.size step EACH).map { poses[(it - from).coerceAtLeast(0)] } + poses.last()
        fun each(unit: Double, of: (Pose) -> Double) = shown.map { (of(it) * unit).roundToInt() }.let { if (it.distinct().size == 1) it.take(1) else it }

        return Way(
            first, shown.size, each(HUNDREDTHS) { it.at.x }, each(HUNDREDTHS) { it.at.z }, each(HUNDREDTHS) { -it.at.y }, each(THOUSANDTHS) { it.tip }, each(THOUSANDTHS) { it.lean },
            rolls?.let { listOf(it.first / EACH - first, it.last / EACH - first) }.orEmpty(),
        )
    }

    private companion object {
        /** How many steps a frame lasts. */
        const val EACH = (1 / STEP / ChainReaction.FRAMES + 0.5).toInt()

        /** How many milliseconds apart two sounds are not told apart. */
        const val AS_ONE = 15

        const val HUNDREDTHS = 100.0
        const val THOUSANDTHS = 1000.0
    }
}
