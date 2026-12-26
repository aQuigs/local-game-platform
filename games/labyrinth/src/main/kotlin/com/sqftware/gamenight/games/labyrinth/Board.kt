package com.sqftware.gamenight.games.labyrinth

import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.nearest
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

// All in millimeters and seconds
private const val BALL = 6.0
private const val HOLE = 7.5

/** How near the middle of a hole the ball's is when it drops through. */
private const val DROP = 2.5

private const val GRAVITY = 9810.0

/** As fast as a steel ball rolls down a slope that is all slope: five sevenths of what it would fall, as some goes into turning it. */
private const val ROLLING = GRAVITY * 5 / 7

/**
 * Of the steepest the board tilts, which no source gives: about 5 degrees, as with that it takes a ball from rest across the board
 * in under a second. As a slope, so that a tilt is the same on every device: a sine, whose last digit may not be.
 */
private const val STEEPEST = 0.0872

/** What slows it on the level, as a share of its weight, little enough for a small tilt to start it rolling. */
private const val RESISTANCE = 0.004

/** How much of its speed into a wall it keeps as it bounces off. */
private const val BOUNCE = 0.35

/** How fast into a wall it is heard to hit it. */
private const val LOUD = 60.0

/** How far it goes at most between looks at what it runs into, far less than a wall and the ball are thick together, so that it never goes through one. */
private const val STEP = 1.5

/** Faster than a ball goes on any tilt, so that what pulls it into a hole never makes a tick take too many steps. */
private const val FASTEST = 1000.0

/** How near the end of the line it is home. */
private const val HOME = 4.0

/** Each side of the frame, by which way is in from it, and how far along that it is. */
private val FRAME = listOf(Vector(1.0, 0.0) to 0.0, Vector(-1.0, 0.0) to -Maze.WIDE.toDouble(), Vector(0.0, 1.0) to 0.0, Vector(0.0, -1.0) to -Maze.HIGH.toDouble())

/**
 * One seat's board, tilted so far [aside] and [ahead] as a [Move.Tilt] says, and its ball: where it is, how fast it goes and how far [along] the
 * line it has got. It may have dropped through a [hole], by its number among the board's, or be home at the end of the line. [knocks] counts its
 * hits on the walls.
 */
@Serializable
data class Board(
    val at: Vector = Layout.line.start,
    val speed: Vector = Vector.NONE,
    val along: Double = 0.0,
    val aside: Int = 0,
    val ahead: Int = 0,
    val hole: Int? = null,
    val isHome: Boolean = false,
    val knocks: Int = 0,
) {
    val isDone: Boolean get() = hole != null || isHome

    /** What it scores now: the number by the hole it dropped through, or for one that rolls on, the last it passed. */
    val score: Int get() = when {
        isHome -> FINISH
        hole != null -> Layout.scored(Layout.holes[hole], along)
        else -> Layout.passed(along)
    }

    fun tilted(tilt: Move.Tilt): Board = copy(aside = tilt.aside, ahead = tilt.ahead)

    /** As it is [seconds] later, a little at a time, minding only the walls and holes it can reach by then. */
    fun rolled(seconds: Double): Board {
        if (isDone) return this

        val slope = Vector(aside.toDouble(), ahead.toDouble()) * (ROLLING * STEEPEST / Move.Tilt.MOST)
        val reach = (speed.length + ROLLING * seconds) * seconds + STEP
        val walls = Layout.walls.filter { (nearest(it.from, it.to, at).first - at).length < reach + WALL + BALL }
        val holes = Layout.holes.withIndex().filter { (it.value.at - at).length < reach + HOLE }
        val steps = ceil(reach / STEP).toInt()
        var ball = this
        var moved = 0.0

        for (step in 1..steps) {
            val next = ball.step(slope, seconds / steps, walls, holes)
            moved += (next.at - ball.at).length
            ball = next
            if (ball.hole != null) break
        }

        val reached = Layout.line.along(ball.at, along, moved * 1.5 + HOLE)

        return ball.copy(along = reached, isHome = ball.hole == null && reached >= Layout.line.length - HOME)
    }

    private fun step(slope: Vector, seconds: Double, walls: List<Wall>, holes: List<IndexedValue<Hole>>): Board {
        val over = holes.map { (number, hole) -> number to hole.at - at }.filter { it.second.length < HOLE }
        over.firstOrNull { it.second.length < DROP }?.let { (number, way) -> return copy(at = at + way, speed = Vector.NONE, hole = number) }

        // Over the edge of a hole it rolls toward the middle, the more steeply the further in it is
        val drawn = over.fold(slope) { pull, (_, way) -> pull + way.to(ROLLING * (HOLE - way.length) / BALL) }
        val sped = speed + drawn * seconds
        val slowed = (sped.length - RESISTANCE * GRAVITY * seconds).coerceIn(0.0, FASTEST)
        val going = sped.to(slowed)

        return walls.fold(copy(at = at + going * seconds, speed = going)) { ball, wall -> ball.off(nearest(wall.from, wall.to, ball.at).first, WALL + BALL) }.inFrame()
    }

    /** Off a wall whose nearest point is [point], which it is no nearer than [reach] to. */
    private fun off(point: Vector, reach: Double): Board {
        val out = at - point
        val far = out.length

        return if (far == 0.0) this else pushed(out.to(1.0), reach - far)
    }

    private fun inFrame(): Board = FRAME.fold(this) { ball, (inward, edge) -> ball.pushed(inward, BALL - ((ball.at dot inward) - edge)) }

    /** Pushed out [deep] the [away] way, if it is in that deep, keeping only some of its speed the other way, which is heard if it was fast. */
    private fun pushed(away: Vector, deep: Double): Board {
        if (deep <= 0) return this

        val (moved, rolls) = Marble(at, speed).bounced(away * -1.0, deep, BOUNCE)

        return copy(at = moved, speed = rolls, knocks = if (-(speed dot away) > LOUD) knocks + 1 else knocks)
    }

    /** As a table shows it. */
    val maze: Maze get() = Maze((at.x * 10).roundToInt(), (at.y * 10).roundToInt(), hole, knocks)
}
