package com.sqftware.gamenight.games.couronne

import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.Vector
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.random.Random

/** How long a tick is, and a step of it, in seconds: short enough that no ring goes through another within one. */
internal const val TICK = Spun.TICK / 1000.0
private const val STEP = 0.001

private const val GRAVITY = 9.81

// All as measured in films of games on real boards, but for what says otherwise
/** How much speed a ring loses each second on the floured board. */
private const val SLOWING = 1.55

/** How much of how fast two rings come together they part with, and how much of it a ring keeps off the rim. */
private const val WOOD = 0.73
private const val RIM = 0.51

/** How much two rings, and a ring and the rim, grip each other for how hard they are pressed together. The first is a guess: little. */
private const val GRIPS = 0.1
private const val RIM_GRIPS = 0.3

/** How heavy the cue ring is for one of the others. */
private const val HEAVIER = 1.35

/** How fast the cue ring goes for how fast the cue does, which is far heavier. A guess, by which a stroke that feels like most sends it about as fast as most are. */
private const val SENT = 0.8

/**
 * How a ring past the edge of a pocket goes down, in meters a second each second, as it tips before it falls, and how far it may on its way across and still leap out on the
 * other side, half as far as it is high: one faster than 1.7 meters a second does. How much speed it keeps off the wall of a pocket is a guess.
 */
private const val TIPS = 3.2
private const val LIP = PocketBoard.TALL / 2
private const val CLOTH = 0.25

/** The slowest that anything slides, in meters a second, before it is at rest, and the slowest clash that is heard. */
private const val STILL = 0.004
private const val QUIET = 0.03

/** How far a breath moves a ring, at the least and at the most, in meters. */
private const val WHIFF = 0.001
private const val PUFF = 0.009

/** A ring bends its way no more often than this within a tick, and alike hits as near as this are heard as one, in milliseconds. */
private const val APART = 4
private const val AS_ONE = 15

/** How fast something is met that is heard as loud as any, in meters a second. */
private val PocketBoard.On.loudest
    get() = when (this) {
        PocketBoard.On.CUE -> 5.0
        PocketBoard.On.RING, PocketBoard.On.RIM -> 4.0
        PocketBoard.On.POCKET -> 2.0
    }

/** How loud it is heard as it is met so fast, from 0 for not at all to 100: twice as loud for twice as fast. */
internal fun PocketBoard.On.loudness(fast: Double): Int = (100 * (fast / loudest).coerceIn(0.0, 1.0)).roundToInt()

/**
 * The ring of that [number] and [team], or the cue ring, 0 and of none: where its middle is and how fast it goes, in meters to the right of the middle of the board
 * and up it, and meters a second, and how it [spins], in radians a second counterclockwise. One in a [pocket] is so far [down], [falling] on.
 */
data class Slider(
    val number: Int,
    val team: Int?,
    val at: Vector,
    val speed: Vector = Vector.NONE,
    val spins: Double = 0.0,
    val pocket: Int? = null,
    val down: Double = 0.0,
    val falling: Double = 0.0,
) {
    val isMoving: Boolean get() = speed != Vector.NONE || spins != 0.0 || falling != 0.0

    internal val radius get() = if (number == 0) PocketBoard.CUE_RING else PocketBoard.RING

    /** In rings of a team. */
    internal val weight get() = if (number == 0) HEAVIER else 1.0

    /** How hard it is to turn, as a ring whose hole is so wide. */
    internal val turning get() = weight * (radius * radius + PocketBoard.HOLLOW * PocketBoard.HOLLOW) / 2

    /** Whether the pocket shows through its hole. */
    val isHanging: Boolean get() = pocket == null && PocketBoard.POCKETS.any { (at - it).length < PocketBoard.HOLE + PocketBoard.HOLLOW }

    /** Blown at toward its pocket, as far as a breath happens to take it. */
    internal fun puffed(random: Random): Slider {
        val pocket = PocketBoard.POCKETS.minBy { (at - it).length }

        return copy(speed = (pocket - at).to(sqrt(2 * SLOWING * random.nextDouble(WHIFF, PUFF))))
    }

    /** This once the board has slowed it for a step. What slides and spins comes to rest in both at once. */
    internal fun slid(): Slider {
        if (speed == Vector.NONE && spins == 0.0) return this
        val rim = spins * radius
        val fast = hypot(speed.length, rim)
        val left = (fast - SLOWING * STEP) / fast

        return if (left * fast < STILL) copy(at = at + speed * STEP, speed = Vector.NONE, spins = 0.0) else copy(at = at + speed * STEP, speed = speed * left, spins = spins * left)
    }
}

/** The cue ring once [cue] has struck it. */
internal fun struck(cue: PoolCue): Slider = Slider(0, null, cue.at, speed = cue.way * (cue.fast / 1000.0 * SENT))

/** So many rings of each team in circles about the middle, by turns. */
internal fun laid(each: Int): List<Slider> {
    val circles = if (each == Couronne.MANY) listOf(3 to 0.0187, 9 to 0.0555, 18 to 0.0925) else listOf(6 to 0.0322, 12 to 0.0645)

    return circles.flatMap { (count, out) -> List(count) { Vector(0.0, out).spun(2 * PI * it / count) } }.mapIndexed { nth, at -> Slider(nth + 1, nth % 2, at) }
}

/** How far from the others a ring is put back at the least. */
private const val SPACED = 0.0004

/** The place nearest [to] where a ring lies clear of all of these. */
internal fun List<Slider>.nearestFree(to: Vector): Vector {
    fun isClear(at: Vector) = none { it.pocket == null && (it.at - at).length < it.radius + PocketBoard.RING + SPACED }

    return generateSequence(0) { it + 1 }.firstNotNullOf { out ->
        (0 until WAYS).map { to + Vector(0.0, out * PocketBoard.RING / 4).spun(2 * PI * it / WAYS) }.firstOrNull(::isClear)
    }
}

private const val WAYS = 24

/** What a tick comes to: the rings, what was heard, and where each one's way bent, by its number. */
internal class Slide(val rings: List<Slider>, val hits: List<PocketBoard.Hit>, val bends: Map<Int, List<PoolTable.Bend>>)

/** These rings once they have slid for a tick. */
internal fun List<Slider>.slid(): Slide = Sliding(this).run {
    repeat(Spun.TICK, ::step)
    Slide(rings, hits, bends)
}

private class Sliding(start: List<Slider>) {
    var rings = start.toMutableList()
        private set

    val hits = mutableListOf<PocketBoard.Hit>()
    val bends = mutableMapOf<Int, MutableList<PoolTable.Bend>>()
    private var millis = 0

    fun step(nth: Int) {
        millis = nth
        for (i in rings.indices) for (j in 0 until i) if (rings[i].speed != Vector.NONE || rings[j].speed != Vector.NONE) meet(j, i)
        for (i in rings.indices) {
            val ring = rings[i]
            if (!ring.isMoving) continue
            rings[i] = if (ring.pocket == null) ring.slid().offRim().overPocket() else ring.sunk()
        }
    }

    /** Alike hits close together are heard as one, the louder: the same recording played twice so soon would buzz. */
    private fun heard(on: PocketBoard.On, fast: Double) {
        if (fast < QUIET) return
        val hit = PocketBoard.Hit(on, millis, on.loudness(fast))
        val at = hits.indexOfLast { it.on == on && hit.after - it.after < AS_ONE }

        if (at < 0) hits += hit else if (hits[at].loud < hit.loud) hits[at] = hits[at].copy(loud = hit.loud)
    }

    private fun Slider.bent(): Slider = also {
        val own = bends.getOrPut(number, ::mutableListOf)
        if (own.isEmpty() || millis - own.last().after >= APART) own += PoolTable.Bend(millis, PocketBoard.fine(at.x), PocketBoard.fine(at.y))
    }

    /** Has two part if they touch, each turned by how their edges rub. */
    private fun meet(i: Int, j: Int) {
        val (a, b) = rings[i] to rings[j]
        if (a.pocket != null || b.pocket != null) return
        val near = a.radius + b.radius
        if ((b.at - a.at).length >= near) return

        val relative = a.speed - b.speed
        val share = b.weight / (a.weight + b.weight)
        // Which way they part goes by where they first touched, a little earlier in this step
        val since = since(b.at - a.at, relative, near)
        if (since == null) {
            val way = (b.at - a.at).to(1.0)
            val deep = near - (b.at - a.at).length
            rings[i] = a.copy(at = a.at - way * (deep * share))
            rings[j] = b.copy(at = b.at + way * (deep * (1 - share)))
            return
        }

        val (from, to) = a.at - a.speed * since to b.at - b.speed * since
        val way = (to - from).to(1.0)
        val coming = relative dot way
        heard(PocketBoard.On.RING, coming)

        val along = way.turned(1)
        val push = (1 + WOOD) * coming * a.weight * share
        val sliding = (relative dot along) + a.spins * a.radius + b.spins * b.radius
        val gives = 1 / a.weight + 1 / b.weight + a.radius * a.radius / a.turning + b.radius * b.radius / b.turning
        val rub = (sliding / gives).coerceIn(-GRIPS * push, GRIPS * push)
        val passed = way * push + along * rub

        fun Slider.parted(at: Vector, by: Vector) = (speed + by * (1 / weight)).let { copy(at = at + it * since, speed = it, spins = spins - rub * radius / turning) }.bent()
        rings[i] = a.parted(from, passed * -1.0)
        rings[j] = b.parted(to, passed)
    }

    /** How long ago two that overlap, that far [between], came together at that [speed], or null where they hardly do, as those that lie against each other. */
    private fun since(between: Vector, speed: Vector, near: Double): Double? {
        val fast = speed dot speed
        val closing = between dot speed
        if (fast < STILL * STILL) return null
        val back = (sqrt(closing * closing + fast * (near * near - (between dot between))) - closing) / fast

        return back.takeIf { it <= 2 * STEP && closing + fast * it > 0 }
    }

    private fun Slider.offRim(): Slider {
        val most = PocketBoard.INNER - radius
        var now = this
        for (out in listOf(Vector(sign(at.x), 0.0), Vector(0.0, sign(at.y)))) {
            val deep = (now.at dot out) - most
            val coming = now.speed dot out
            if (deep <= 0) continue
            now = now.copy(at = now.at - out * deep)
            if (coming <= 0) continue

            heard(PocketBoard.On.RIM, coming)
            val along = out.turned(1)
            val push = (1 + RIM) * coming
            val sliding = (now.speed dot along) + now.spins * now.radius
            val rub = (sliding / (1 + now.weight * now.radius * now.radius / now.turning)).coerceIn(-RIM_GRIPS * push, RIM_GRIPS * push)
            now = now.copy(speed = now.speed - out * push - along * rub, spins = now.spins - rub * now.weight * now.radius / now.turning).bent()
        }

        return now
    }

    /** One whose middle is past the edge of a pocket falls, which it does not come back from unless it is fast enough to be across before it has. */
    private fun Slider.overPocket(): Slider {
        if (abs(at.x) < PocketBoard.POCKET - PocketBoard.HOLE || abs(at.y) < PocketBoard.POCKET - PocketBoard.HOLE) return if (down == 0.0) this else copy(down = 0.0, falling = 0.0)
        val pocket = PocketBoard.POCKETS.indexOfFirst { (at - it).length < PocketBoard.HOLE }
        if (pocket < 0) return if (down == 0.0) this else copy(down = 0.0, falling = 0.0)

        val fallen = copy(falling = falling + TIPS * STEP, down = down + falling * STEP)
        return if (fallen.down > LIP) fallen.copy(pocket = pocket, spins = 0.0) else fallen
    }

    /** On down into its pocket, off the walls, to a place of its own there. */
    private fun Slider.sunk(): Slider {
        val middle = PocketBoard.POCKETS[checkNotNull(pocket)]
        val room = PocketBoard.HOLE - radius
        val on = copy(at = at + speed * STEP, down = down + falling * STEP, falling = falling + GRAVITY * STEP)
        val off = on.at - middle
        val out = off.to(1.0)
        val coming = on.speed dot out
        val held = if (off.length <= room) on else on.copy(at = middle + out * room, speed = if (coming > 0) on.speed - out * ((1 + CLOTH) * coming) else on.speed).bent()

        val floor = rings.filter { it.pocket == pocket && it.number != number && !it.isMoving && (it.at - held.at).length < it.radius + radius }.minOfOrNull { it.down } ?: (PocketBoard.DEEP + PocketBoard.TALL)
        if (held.down < floor - PocketBoard.TALL) return held

        heard(PocketBoard.On.POCKET, held.falling)
        return held.copy(down = maxOf(floor - PocketBoard.TALL, PocketBoard.TALL / 2), speed = Vector.NONE, falling = 0.0)
    }
}
