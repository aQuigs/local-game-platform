package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Vector3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The trap as both screens draw it, to be measured. Places here are to the right, up and near, as in a ContraptionPlan

private val plan = ContraptionPlan.drawn

/** How far the crank has gone as the trap goes off, in radians. */
private const val CRANKED = 3 * PI

/** Where a part stands, as the page's `placed` has it: leaned, tipped and then turned about a point. */
internal class Stand(private val at: Vector3, tip: Double = 0.0, lean: Double = 0.0, yaw: Double = 0.0) {
    private val right = turned(yaw, cos(lean), cos(tip) * sin(lean), -sin(tip) * sin(lean))
    private val up = turned(yaw, -sin(lean), cos(tip) * cos(lean), -sin(tip) * cos(lean))
    private val near = turned(yaw, 0.0, sin(tip), cos(tip))

    private fun turned(yaw: Double, a: Double, b: Double, c: Double) = Vector3(cos(yaw) * a + sin(yaw) * c, b, cos(yaw) * c - sin(yaw) * a)

    fun of(own: Vector3) = right * own.x + up * own.y + near * own.z + at

    /** Where a place is for the part itself. */
    fun back(place: Vector3) = (place - at).let { Vector3(it dot right, it dot up, it dot near) }
}

/** The least box that some places are in. */
internal class Box(val low: Vector3, val high: Vector3) {
    constructor(places: List<Vector3>) : this(Vector3(places.minOf { it.x }, places.minOf { it.y }, places.minOf { it.z }), Vector3(places.maxOf { it.x }, places.maxOf { it.y }, places.maxOf { it.z }))

    val corners get() = listOf(low.x, high.x).flatMap { x -> listOf(low.y, high.y).flatMap { y -> listOf(low.z, high.z).map { z -> Vector3(x, y, z) } } }

    /** Whether a line from one place to another comes so near it that it may go through. */
    fun isNear(from: Vector3, to: Vector3, by: Double = 0.0) = min(from.x, to.x) <= high.x + by && max(from.x, to.x) >= low.x - by && min(from.y, to.y) <= high.y + by &&
        max(from.y, to.y) >= low.y - by && min(from.z, to.z) <= high.z + by && max(from.z, to.z) >= low.z - by
}

/** One of the triangles that a part is made of. */
internal class Triangle(val a: Vector3, val b: Vector3, val c: Vector3) {
    val one = b - a
    val other = c - a
    val out = one cross other
}

/** A part by its triangles, each by its three corners, sorted into cubes of a centimeter. */
internal class Shape(corners: List<Vector3>) {
    private val cubes = HashMap<Int, MutableList<Triangle>>()

    val box = Box(corners)
    val edges = corners.chunked(3).flatMap { (a, b, c) -> listOf(a to b, b to c, c to a) }.distinctBy { (one, other) -> setOf(one, other) }

    init {
        for ((a, b, c) in corners.chunked(3)) {
            val triangle = Triangle(a, b, c)
            val around = Box(listOf(a, b, c))
            anyCube(around.low, around.high) { cubes.getOrPut(it) { mutableListOf() }.add(triangle).not() }
        }
    }

    /** Whether any of the cubes that hold something between two corners is as it should be, each by a number of its own. */
    private inline fun anyCube(one: Vector3, other: Vector3, isSo: (Int) -> Boolean): Boolean {
        for (x in cubes(one.x, other.x)) for (y in cubes(one.y, other.y)) for (z in cubes(one.z, other.z)) {
            if (isSo((x + 128 shl 16) + (y + 128 shl 8) + z + 128)) return true
        }
        return false
    }

    private fun cubes(one: Double, other: Double) = floor(min(one, other)).toInt()..floor(max(one, other)).toInt()

    /** How far a place is from it, up to a centimeter. */
    fun far(place: Vector3): Double {
        if (!box.isNear(place, place, by = 1.0)) return 1.0
        var least = 1.0
        val around = Vector3(1.0, 1.0, 1.0)
        anyCube(place - around, place + around) { cube ->
            cubes[cube]?.forEach { least = min(least, (it.nearest(place) - place).length) }
            false
        }

        return least
    }

    /** The place of it that is nearest to another place, by which of its corners, sides and inside that is. */
    private fun Triangle.nearest(place: Vector3): Vector3 {
        val (d1, d2) = (place - a).let { (one dot it) to (other dot it) }
        if (d1 <= 0 && d2 <= 0) return a
        val (d3, d4) = (place - b).let { (one dot it) to (other dot it) }
        if (d3 >= 0 && d4 <= d3) return b
        val vc = d1 * d4 - d3 * d2
        if (vc <= 0 && d1 >= 0 && d3 <= 0) return a + one * (d1 / (d1 - d3))
        val (d5, d6) = (place - c).let { (one dot it) to (other dot it) }
        if (d6 >= 0 && d5 <= d6) return c
        val vb = d5 * d2 - d1 * d6
        if (vb <= 0 && d2 >= 0 && d6 <= 0) return a + other * (d2 / (d2 - d6))
        val va = d3 * d6 - d5 * d4
        if (va <= 0 && d4 - d3 >= 0 && d5 - d6 >= 0) return b + (c - b) * ((d4 - d3) / (d4 - d3 + d5 - d6))

        return a + one * (vb / (va + vb + vc)) + other * (vc / (va + vb + vc))
    }

    /** Whether a line goes through any of it. */
    fun isCut(from: Vector3, to: Vector3): Boolean {
        if (!box.isNear(from, to)) return false
        val way = to - from

        return anyCube(from, to) { cube -> cubes[cube]?.any { it.isCut(from, way) } == true }
    }

    private fun Triangle.isCut(from: Vector3, way: Vector3): Boolean {
        val along = -(way dot out)
        val far = ((from - a) dot out) / along
        if (abs(along) < 1e-9 || far !in 0.0..1.0) return false
        val across = (from - a) cross way
        val u = (other dot across) / along
        val v = -(one dot across) / along

        return u >= 0 && v >= 0 && u + v <= 1
    }
}

/** Every part by its number, as it is shaped. */
internal val shapes: Map<String, Shape> by lazy {
    val bytes = ByteBuffer.wrap(ContraptionPlan.shapes).order(ByteOrder.LITTLE_ENDIAN)
    val solid = plan.solid
    fun corner(index: Int) = (bytes.getShort(solid.corners * 12 + index * 2).toInt() and 0xffff).let { at -> List(3) { bytes.getShort(at * 12 + it * 2) / solid.fine.toDouble() } }

    solid.parts.filterKeys { it.toIntOrNull() != null || it == "MOUSE" }.mapValues { (_, part) -> Shape((part.from until part.from + part.count).map { corner(it).let { (right, up, near) -> Vector3(right, up, near) } }) }
}

/** All the ways there are to move something, to its sides, edges and corners alike. */
private val ways = (-1..1).flatMap { x -> (-1..1).flatMap { y -> (-1..1).map { z -> Vector3(x.toDouble(), y.toDouble(), z.toDouble()) } } }.filter { it != Vector3.NONE }.map { it * (1 / it.length) }

/** How deep one part is in another: how far it has to be moved, the best way there is, to be clear of it, but no more than so [far]. */
internal fun deep(one: Shape, at: Stand, other: Shape, there: Stand, far: Double): Double {
    val (mine, theirs) = Box(one.box.corners.map(at::of)) to Box(other.box.corners.map(there::of))
    if (!mine.isNear(theirs.low, theirs.high)) return 0.0

    fun Shape.edgesBy(from: Stand, to: Stand, by: Shape) = edges.map { (a, b) -> to.back(from.of(a)) to to.back(from.of(b)) }.filter { (a, b) -> by.box.isNear(a, b, far) }
    val edges = one.edgesBy(at, there, other)
    val others = other.edgesBy(there, at, one)

    fun isClear(moved: Vector3): Boolean {
        val (more, less) = there.back(moved) - there.back(Vector3.NONE) to at.back(moved) - at.back(Vector3.NONE)

        return edges.none { (a, b) -> other.isCut(a + more, b + more) } && others.none { (a, b) -> one.isCut(a - less, b - less) }
    }

    return if (isClear(Vector3.NONE)) 0.0 else (1..(far / FINE).toInt()).map { it * FINE }.firstOrNull { each -> ways.any { isClear(it * each) } } ?: far
}

/** How finely that is measured. */
private const val FINE = 0.125

internal fun List<Float>.stand(lean: Double = 0.0, yaw: Double = 0.0) = Stand(Vector3(this[0].toDouble(), this[1].toDouble(), this[2].toDouble()), lean = lean, yaw = yaw)

/** Where every part is by its number as the trap goes off, so many frames after its crank snapped, for one that was [set] so. */
internal class Scene(private val set: Setting, launch: Launch) {
    private val still = Stand(Vector3.NONE)
    val ways = launch.reaction.ways

    fun at(frame: Int): Map<Int, Stand> {
        fun pose(part: MovingPart) = ways[part]?.run { at((frame - from).toFloat()) }?.map { it.toDouble() } ?: set.pose(part).run { listOf(at.x, at.z, -at.y, tip, lean) }
        val pulled = pose(MovingPart.SIGN)[2] - plan.rests.getValue(MovingPart.SIGN)[2]

        return (0..24).associateWith { still } + with(plan.turns) { mapOf(4 to CRANK.stand(lean = -CRANKED), 3 to GEAR.stand(lean = -CRANKED), 5 to FLAT.stand(yaw = -CRANKED), 6 to BAR.stand(yaw = pulled / lever)) } +
            (MovingPart.entries - MovingPart.SIGN).associate { part -> pose(part).let { (right, up, near, tip, lean) -> part.number to Stand(Vector3(right, up, near), tip, lean, plan.yaws[part.number]?.toDouble() ?: 0.0) } }
    }
}
