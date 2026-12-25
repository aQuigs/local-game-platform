package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector3
import java.util.Random
import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Test

/** A trap set well. */
internal val good = Setting(boot = -0.12, bootAside = 0.0, bucket = 0.03, marble = 0.4, marbleAside = 0.0, diver = 0.5, diverAside = 0.0, cage = 0.5)

/** That what is seen as the trap goes off could be: measured on its parts as they are drawn, not on what the physics takes them for. */
class SeenTest {
    /** Set well, too loosely and too firmly in every way there is, and at random, with every jolt from none to the worst there is. */
    private val launches: List<Pair<String, Scene>> by lazy {
        val random = Random(1994)
        fun near(aim: Double, off: Double) = aim + random.nextGaussian() * off
        val each = listOf<Setting.(Double) -> Setting>({ copy(boot = -0.27 + 0.64 * it) }, { copy(bootAside = -1.3 + 2.4 * it) }, { copy(bucket = -0.5 + it) }, { copy(marble = -1 + 2.2 * it) }, { copy(marbleAside = -1 + 2 * it) }, { copy(diver = it) }, { copy(diverAside = -1.4 + 2.8 * it) }, { copy(cage = -1.1 + 2.2 * it) })
        val settings = listOf(good) + each.flatMap { change -> (0..4).map { good.change(it / 4.0) } } + List(RANDOM) { Setting(near(-0.1, 0.15), near(0.0, 0.4), near(0.0, 0.15), near(0.35, 0.35), near(0.0, 0.3), near(0.5, 0.2), near(0.0, 0.5), near(0.4, 0.35)) }

        (settings.map { it to 1.0 } + (5..20 step 3).map { good to it.toDouble() }).map { (set, jolt) ->
            val launch = launch(set, jolt)
            "${launch.stalled ?: "a catch"} with a jolt of $jolt to $set" to Scene(set.knocked(jolt).first, launch)
        }
    }

    /** What is wrong with any of them, the worst of each kind first. */
    private fun assertNone(faults: List<Triple<String, Double, String>>) {
        val worst = faults.groupBy { it.first }.values.map { alike -> alike.maxBy { it.second } to alike.size }.sortedByDescending { (fault) -> fault.second }

        assertEquals("", worst.joinToString("\n") { (fault, times) -> "${fault.first}: %.2f cm, %d times, as in %s".format(fault.second, times, fault.third) })
    }

    @Test
    fun whatIsMeasuredIsRight() {
        val corners = Box(Vector3(-1.0, -1.0, -1.0), Vector3(1.0, 1.0, 1.0)).corners
        val sides = listOf(listOf(0, 1, 3, 2), listOf(4, 5, 7, 6), listOf(0, 1, 5, 4), listOf(2, 3, 7, 6), listOf(0, 2, 6, 4), listOf(1, 3, 7, 5))
        val cube = Shape(sides.flatMap { (a, b, c, d) -> listOf(a, b, c, a, c, d) }.map(corners::get))
        fun deep(right: Double, up: Double = 0.1, near: Double = 0.2, lean: Double = 0.0) = deep(cube, Stand(Vector3.NONE), cube, Stand(Vector3(right, up, near), lean = lean), 2.0)

        assertEquals(listOf(0.0, 0.5, 1.0, 0.0), listOf(deep(2.01), deep(1.51), deep(1.01), deep(right = 1.51, up = 2.01)))
        // On its edge, it reaches as much farther as a corner of it is farther out than a side
        assertEquals(listOf(0.0, 0.5), listOf(deep(2.42, lean = PI / 4), deep(1.93, lean = PI / 4)))
        assertEquals(0.5, cube.far(Vector3(0.3, 1.5, -0.2)), 1e-9)
    }

    @Test
    fun noMarbleGoesIntoAnything() = assertNone(launches.parallel { said, scene ->
        BALLS.flatMap { ball ->
            scene.frames(ball).flatMap { frame ->
                val at = scene.at(frame)
                val middle = at.getValue(ball.number).of(Vector3.NONE)

                (at.keys - BALLS.map { it.number }.toSet()).mapNotNull { part -> (RADIUS - shapes.getValue("$part").far(at.getValue(part).back(middle))).takeIf { it > INTO }?.let { Triple("$ball into part $part", it, "frame $frame of $said") } }
            }
        }
    })

    @Test
    fun noMarbleHangsInTheAirOrStopsOnItsWay() = assertNone(launches.parallel { said, scene ->
        BALLS.flatMap { ball ->
            val frames = scene.frames(ball)
            val places = frames.map { scene.at(it).getValue(ball.number).of(Vector3.NONE) }
            fun under(index: Int) = scene.at(frames.first + index).let { at -> minOf(places[index].y + THICK, (at.keys - ball.number).minOf { part -> if ("$part" in shapes) shapes.getValue("$part").far(at.getValue(part).back(places[index])) else 1.0 }) - RADIUS }
            val moved = places.zipWithNext { one, next -> (next - one).length }

            val hangs = moved.indices.filter { moved[it] < STILL && under(it + 1) > OVER }.map { Triple("$ball hangs", under(it + 1), "frame ${frames.first + it} of $said") }
            val stops = listOfNotNull(moved.takeLast(2).maxOrNull()).filter { it > ROLLING }.map { Triple("$ball stops as it still moves so far a frame", it, said) }
            hangs + stops
        }
    })

    @Test
    fun nothingElseGoesThroughAnything() = assertNone(launches.parallel { said, scene ->
        val before = scene.at(0)
        val numbers = before.keys - BALLS.map { it.number }.toSet()
        val moving = (MovingPart.entries - BALLS.toSet()).associateBy { it.number }

        fun deep(one: Int, other: Int, at: Map<Int, Stand>, far: Double) = deep(shapes.getValue("$one"), at.getValue(one), shapes.getValue("$other"), at.getValue(other), far)

        moving.flatMap { (number, part) ->
            // Two that both move are measured once
            numbers.filter { it != number && (it !in moving || it > number) }.flatMap { other ->
                val rests = deep(number, other, before, 1.0)
                val frames = (scene.frames(part) + (moving[other]?.let { scene.frames(it) } ?: IntRange.EMPTY)).distinct()

                frames.filter { it % EVERY == 0 }.mapNotNull { frame ->
                    deep(number, other, scene.at(frame), rests + 2 * INTO).takeIf { it > rests + INTO }?.let { Triple("$part into part $other", it, "frame $frame of $said") }
                }
            }
        }
    })

    /** On any space, alone and with others there, whichever way the crank is turned, and under the cage as it hangs and once it is down. */
    @Test
    fun noMouseStandsInAnythingAroundTheTrap() {
        val scene = Scene(good, launch(good, 1.0))
        val still = scene.at(0)
        val down = scene.at(scene.frames(MovingPart.CAGE).last)
        val solid = (still - 0).toList() + (MovingPart.CAGE.number to down.getValue(MovingPart.CAGE.number)) + List(12) { 4 to ContraptionPlan.drawn.turns.CRANK.stand(lean = -it * PI / 6) }
        val mouse = shapes.getValue("MOUSE")
        val crank = Seat(3)

        fun faults(space: Int, sharing: Int): List<Triple<String, Double, String>> {
            // Whoever is at the crank is not under the cage
            val spaces = List(4) { if (it < sharing) space else CRANK }
            val out = (sharing until 3).map(::Seat).toSet()
            val shown = MouseTrapState(1, crank, Contenders(4, listOf(out)), spaces, spaces.map { 0 }, Contraption(Contraption.PARTS), Phase.Placed(2, 0), said = Notice("")).view(crank)
            // Just off the board, which would else cut them
            val stands = shown.piles.firstNotNullOf { it.pieces.firstOrNull() as? Contraption }.beside.mapValues { (_, at) -> Stand(Vector3(at.right / 100.0, 0.02, at.near / 100.0), yaw = Math.toRadians(at.turn.toDouble())) }
            val said = "$sharing on space $space"

            assertEquals(4 - out.size, stands.size)
            val parts = stands.values.flatMap { at -> solid.map { (part, there) -> Triple("A mouse in part $part", deep(mouse, at, shapes.getValue("$part"), there, 1.0), said) } }
            // With three of them on one space, nobody is under the cage for another to be at the crank
            val near = if (sharing == 3) stands - crank.index else stands
            val others = near.flatMap { (one, at) -> near.filterKeys { it > one }.map { (other, there) -> Triple("Mouse $one in mouse $other", deep(mouse, at, mouse, there, 1.0), said) } }

            return (parts + others).filter { (_, deep) -> deep > 0 }
        }

        assertNone(TRACK.indices.flatMap { space -> (1..if (space == WHEEL) 3 else 4).map { space to it } }.parallelStream().map { (space, sharing) -> faults(space, sharing) }.toList().flatten())
    }

    private fun Scene.frames(part: MovingPart): IntRange = ways[part]?.run { from until from + frames } ?: IntRange.EMPTY

    private fun List<Pair<String, Scene>>.parallel(faults: (String, Scene) -> List<Triple<String, Double, String>>) = parallelStream().map { (said, scene) -> faults(said, scene) }.toList().flatten()

    private companion object {
        val BALLS = listOf(MovingPart.MARBLE, MovingPart.SECOND_MARBLE)
        const val RANDOM = 20

        /** How far one thing may be drawn in another, for the instant of a hit, in centimeters. */
        const val INTO = 0.25

        /** How far one that moves less than so much in a frame may be over what it lies on, and how fast it may still go in its last. */
        const val STILL = 0.02
        const val OVER = 0.15
        const val ROLLING = 0.12

        /** How many frames there are between two that are measured, of what takes longest to. */
        const val EVERY = 3
    }
}
