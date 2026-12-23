package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Vector3
import java.util.EnumMap

/** The parts of the trap that move in a launch, in the order that they first do. The helping hand stands on the rod that knocks it up. */
internal enum class Part { SIGN, BOOT, BUCKET, MARBLE, HAND, THING, SECOND_MARBLE, BOARD, DIVER, POST, CAGE }

/**
 * Where a part has the point it turns about, and how it is turned from standing straight, in radians: first leaned to the left as its player sees it, then
 * tipped away from them.
 */
internal data class Pose(val at: Vector3, val tip: Double = 0.0, val lean: Double = 0.0)

/** How a part moves: the frame of its first pose, and one for each from there on. Before and after, it stands as in the first and the last. */
internal class Track(val from: Int, val poses: List<Pose>) {
    operator fun get(frame: Int) = poses[(frame - from).coerceIn(poses.indices)]
}

/** A launch as it is watched, with only what moves in it. */
internal class Film(val tracks: Map<Part, Track>) {
    val frames = tracks.values.maxOfOrNull { it.from + it.poses.size } ?: 0

    companion object {
        const val FRAMES_A_SECOND = 30
    }
}

/** What a launch is filmed on as it is worked out, step by step. */
internal class Reel {
    private class Take(val from: Int, val poses: MutableList<Pose> = mutableListOf())

    private val takes = EnumMap<Part, Take>(Part::class.java)

    /** Shows a [part] at a [step], where it has stood since the last. */
    fun show(part: Part, step: Int, pose: Pose) {
        val take = takes.getOrPut(part) { Take(step) }
        while (take.from + take.poses.size < step) take.poses += take.poses.last()
        take.poses += pose
    }

    fun develop() = Film(
        takes.mapValues { (_, take) ->
            val first = (take.from + EACH - 1) / EACH
            val shown = (first * EACH until take.from + take.poses.size step EACH).map { take.poses[it - take.from] }
            Track(first, shown + take.poses.last())
        },
    )

    private companion object {
        /** How many steps a frame lasts. */
        const val EACH = (1 / STEP / Film.FRAMES_A_SECOND + 0.5).toInt()
    }
}
