package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.exp
import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.BACK
import com.sqftware.gamenight.table.Monkeys.Companion.FINE
import com.sqftware.gamenight.table.Monkeys.Companion.FLAT
import com.sqftware.gamenight.table.Monkeys.Companion.HANGS
import com.sqftware.gamenight.table.Monkeys.Companion.HOOKS
import com.sqftware.gamenight.table.Monkeys.Companion.PARTS
import com.sqftware.gamenight.table.Monkeys.Companion.SECOND
import com.sqftware.gamenight.table.Monkeys.Companion.TICK
import com.sqftware.gamenight.table.Monkeys.Companion.WIDE
import com.sqftware.gamenight.table.Monkeys.Companion.degrees
import com.sqftware.gamenight.table.Monkeys.Companion.fine
import com.sqftware.gamenight.table.Monkeys.Companion.radians
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

// How a barrel of monkeys moves, which is its own and no game's: a tick at a time from what the piece tells, on the device of whoever holds it
// and then at its host, and the page does so step for step in swing.js. A change to one is a change to both, and SwingAlikeTest fails where they part.
//
// All in millimeters, seconds and radians, to the right and up from the near left corner of the felt, as it is seen. Films of the toy being
// played (youtube.com/watch?v=RqhEVQj4SF4, 4kexpEXgPos and 7VwPvznum4k) measure how long chains swing, how soon a swing dies and how far a
// chain leans in careful play and when a monkey comes off. Where a number is not from them, it says so

/** In how many steps a tick goes, each short enough for one pass over the hooks to hold a chain of twelve together. */
private const val STEPS = 42

private const val GRAVITY = 9810.0

/** Where the weight of a monkey is, on the whole, from the middle of its picture: as much in each hand as in its body, a guess, as the mockup had it. */
private val WEIGHT = (HOOKS[0] + HOOKS[1]) * (1.0 / 3)
private val ARMS = HOOKS.map { it - WEIGHT }

/** How far from there its weight lies, on the whole: as of any flat figure as long as a monkey, with which one swings in the 0.43 s that the films have. */
private const val GYRATION = 22.5

/**
 * How much of how fast a monkey turns against what it hangs from, and of how fast it goes, is lost each second: in the films one monkey kicked
 * to 20 degrees is at 3 a swing later, and a chain of twelve swings a tenth as far after 4 seconds.
 */
private const val RUB = 8.0
private const val AIR = 1.0

/**
 * How fast the hand comes after the finger, as a damped spring does: within a twentieth of a second. A guess: any faster, a finger that shakes a
 * little shakes a monkey off, and any slower, the chain is seen to trail it.
 */
private const val FOLLOW = 40.0

/**
 * How far from level each hook opens in the monkey's picture, the left one up to the right and the right one down to the left, and which way is
 * straight into its bend. What hangs from it comes off through that opening alone.
 */
private const val OPENS = 40 * PI / 180
private val INWARD = listOf(1.0, -1.0).map { Vector(it, 0.0).spun(OPENS) }

/**
 * A hook holds any pull within so far of straight into its bend. A chain at rest pulls 35 degrees from there, toward the tip, so what hangs from
 * a hook slides off once it swings 16 more that way, as far as the lowest monkeys lean in the films' careful play, whose drops come from chains
 * that leaned 35 to 55. A hasty hand then hooks about seven, and a careful one ten, and all twelve about every other time.
 */
private const val HOLDS = 51 * PI / 180

/** The lip that an app before version 144 goes by, in degrees. */
private const val LIP = 50

/** How far aside of the inside of a hook an arm may be to be caught as the hook comes up under it, a little more than half as far as its mouth is wide. */
private const val MOUTH = 7.0

/** How far over an arm a hook has to be to be clear of it, and how far beside it one is that need not be over it. */
private const val OVER = 4.0
private const val BESIDE = 16.0

/** How far from the line of its arms a monkey that lies is under a finger. */
private const val TOUCH = 13.0

/** A monkey that was caught lies on the felt until the hook that has it is this much of its arm's length above where its weight lay. */
private const val LIFTED = 0.998

/** How near the front edge of the felt a monkey of the chain is borne by it. */
private const val DOWN = 0.5

/** How far in from the front and the sides of the felt a monkey comes to lie, with its arms in reach, and how much nearer the front than where it fell from. */
internal const val EDGE = 27.0
internal const val SIDE = 38.0
private const val NEARER = 8.0

/**
 * How near another one that comes down is on it, and hops on for so long to where it is so far apart from all, at most so many times half as far
 * away, turned all the way around for so far. One that comes down so near to where it is to lie is there.
 */
private const val ON = 15.0
private const val HOP = 0.12
private const val APART = 30.0
private const val HOPS = 6
private const val ROLL = 80.0
private const val NEAR = 5.0

/** The ways it hops: aside or nearer the front, never back up the felt. */
private val WAYS = listOf(Vector(-1.0, 0.0), Vector(1.0, 0.0), Vector(-0.7, -0.7), Vector(0.7, -0.7), Vector(0.0, -1.0))

/** Where the middle of the barrel's mouth is as it pours, how fast a monkey leaves it sideways at most, to come down anywhere along the felt, and how fast it tumbles. */
private val SPOUT = Monkeys.barrel(Monkeys.TIPPED) + Vector(0.0, Monkeys.BARREL / 2).spun(radians(Monkeys.TIPPED))
private const val SPILL = 550.0
private const val TUMBLE = 20.0

private val UP = Vector(0.0, 1.0)

/** Where the hand may be for a finger [at] a point: over the felt, as high as a chain of all of them needs. */
private fun within(at: Vector) = Vector(at.x.coerceIn(0.0, WIDE.toDouble()), at.y.coerceIn(0.0, Monkeys.room(ALL)))

/** That [turn], or as many times around more or less as comes nearest to [from]. */
private fun nearest(turn: Double, from: Double) = from + (turn - from + PI).mod(2 * PI) - PI

/** A monkey in the air, as stiff as it is flat: where its weight is, how it is turned from its picture, and how fast each changes. */
internal data class Body(val at: Vector, val turn: Double, val speed: Vector = Vector.NONE, val spin: Double = 0.0) {
    val middle: Vector get() = at - WEIGHT.spun(turn)

    fun arm(hook: Int): Vector = ARMS[hook].spun(turn)

    fun hook(which: Int): Vector = at + arm(which)

    fun moved(seconds: Double) = copy(at = at + speed * seconds, turn = turn + spin * seconds)

    /** With its point that is [arm] from its weight pushed [along] a way, its weight [by] so much, which takes that point as much farther as it [gives]. */
    fun pushed(arm: Vector, along: Vector, by: Double) = copy(at = at + along * by, turn = turn + (arm cross along) * by / (GYRATION * GYRATION))

    /** How long it takes to fall until its middle is as low as a [floor], as it turns about its weight, which is all but its middle. */
    fun fallsFor(floor: Double): Double = (speed.y + sqrt(speed.y * speed.y + 2 * GRAVITY * maxOf(middle.y - floor, 0.0))) / GRAVITY

    /** Where its middle comes down on a [floor], or is then to go from off the felt. */
    fun lands(floor: Double): Vector = Vector(moved(fallsFor(floor)).middle.x.coerceIn(SIDE, WIDE - SIDE), floor)

    /** Thrown so that its middle comes down at a [place], turning as it would roll there. */
    fun hopping(place: Vector): Body {
        val turned = -(place - middle).x / ROLL * 2 * PI
        val way = place + WEIGHT.spun(turn + turned) - at

        return copy(speed = way * (1 / HOP) + UP * (GRAVITY * HOP / 2), spin = turned / HOP)
    }

    /** Turned so that the hook of that number is at a [top] with its weight where it is from there, by the nearest way from how it is turned. */
    fun hung(by: Int, top: Vector, weight: Vector): Body = Body(weight, nearest(atan2(weight.y - top.y, weight.x - top.x) - atan2(-ARMS[by].y, -ARMS[by].x), turn))
}

/** How much farther a point [arm] from a monkey's weight goes [along] a way than its weight does, as it turns about that. */
private fun gives(arm: Vector, along: Vector) = 1 + (arm cross along).let { it * it } / (GYRATION * GYRATION)

/** Where the middle of a monkey is seen, and how much flatter than its picture has it. */
data class Sight(val at: Vector, val flat: Double)

/** A monkey where it lies on the felt, seen flatter than it is. */
internal data class Lying(val at: Vector, val turn: Double) {
    val hooks = HOOKS.map { Monkeys.seen(at, it, turn, FLAT) }

    fun hook(which: Int): Vector = hooks[which]

    fun isUnder(finger: Vector): Boolean = hooks.any { (finger - nearest(it, at, finger).first).length < TOUCH }

    /** Caught where it lies, as it lies, by a [top] that has the hook of that number. */
    fun hooked(monkey: Int, by: Int, top: Vector): Link = Link(monkey, Body(top - ARMS[by].spun(turn), turn), by, top.y + (Monkeys.seen(at, WEIGHT, turn, FLAT) - hook(by)).y)
}

/**
 * A monkey of the chain, which hangs [by] one of its hooks from the hand or from the free hook of the one before it. One just caught still [rests]
 * on the felt, which bears its weight at its [floor].
 */
internal data class Link(val monkey: Int, val body: Body, val by: Int, val floor: Double? = null) {
    val free: Vector get() = body.hook(1 - by)

    /** As it is seen: as flat as the felt while it lies there, and less so as its hook lifts it, which stays where it is. */
    val sight: Sight get() = lifted.coerceAtLeast(FLAT).let { Sight(Monkeys.seen(body.hook(by), HOOKS[by] * -1.0, body.turn, it), it) }

    val rests: Boolean get() = floor != null

    val isBorne: Boolean get() = rests || minOf(body.at.y, body.hook(0).y, body.hook(1).y) < DOWN

    /** How much of its weight the hook that lifts it has, the rest still on the felt. */
    val lifted: Double get() = floor?.let { ((body.hook(by).y - it) / ARMS[by].length).coerceIn(0.0, 1.0) } ?: 1.0

    /** Let go to fall, or to lie again where it is seen while it still rests on the felt. */
    fun loose(): Faller = sight.at.let { at ->
        if (rests) Faller(monkey, body.copy(at = body.at + (at - body.middle), speed = Vector.NONE), at.y.coerceIn(EDGE, BACK))
        else Faller(monkey, body, (at.y - NEARER).coerceIn(EDGE, BACK))
    }

    /**
     * Dragged by its hook to under a [top], its weight along the felt on the side of that where it is, going as its hook goes. It is seen as flat
     * as the felt until its arm hangs straight down it, and less so from there on.
     */
    fun laid(top: Vector, seconds: Double): Link {
        val reach = ARMS[by].length
        val down = ((top.y - checkNotNull(floor)) / FLAT).coerceIn(-reach, reach)
        val aside = sqrt(reach * reach - down * down) * if (body.at.x < body.hook(by).x) -1 else 1

        return copy(body = body.hung(by, top, Vector(top.x + aside, top.y - down)).copy(speed = (top - body.hook(by)) * (1 / seconds)))
    }
}

/** A monkey that falls until its middle is as low as its [floor], the line of the felt it comes down on. */
internal data class Faller(val monkey: Int, val body: Body, val floor: Double)

/** Where the hook the chain hangs by is held, and how fast that goes after the finger. */
internal data class Grip(val at: Vector, val speed: Vector = Vector.NONE)

/**
 * The monkeys in motion, by number: those that lie, the chain from the hand down, and those that fall. A chain that lost a monkey, or has them
 * all, [hangs] on for so many ticks more and is then put down, which [kept] so many: nothing is picked up or caught from then on.
 */
internal data class Toy(
    val lying: Map<Int, Lying> = emptyMap(),
    val chain: List<Link> = emptyList(),
    val falling: List<Faller> = emptyList(),
    val hand: Grip? = null,
    val catches: Int = 0,
    val landings: Int = 0,
    val hangs: Int = 0,
    val kept: Int? = null,
    val isClear: Boolean = false,
) {
    private val arms get() = lying.values.flatMap { it.hooks }

    /** With the monkey that lies under a [finger] picked up by the arm nearer to it: the one in front, where one lies on another. */
    fun grabbed(finger: Vector): Toy {
        val (monkey, lies) = lying.entries.filter { it.value.isUnder(finger) }.minByOrNull { it.value.at.y } ?: return this
        val by = (0..1).minBy { (lies.hook(it) - finger).length }

        return copy(lying = lying - monkey, chain = listOf(lies.hooked(monkey, by, lies.hook(by))), hand = Grip(lies.hook(by)))
    }

    fun putDown(kept: Int): Toy = dropped(from = 0).copy(hand = null, hangs = 0, kept = kept)

    fun poured(monkey: Int, random: Random): Toy {
        val body = Body(SPOUT, random.nextDouble(2 * PI), Vector(random.nextDouble(-SPILL, SPILL), 0.0), random.nextDouble(-TUMBLE, TUMBLE))

        return copy(falling = falling + Faller(monkey, body, random.nextDouble(EDGE, BACK)))
    }

    /**
     * A tick on with a [finger] on it, or with none. A finger picks up a monkey only where it [isNew], and one that lifts lets go of the chain,
     * but neither once the chain hangs on for all to see, from where it goes on by itself. Until then it may go in so many [parts].
     */
    fun ticked(finger: Vector?, isNew: Boolean, parts: Int): Toy {
        val held = when {
            kept != null || hangs > 0 -> this
            hand == null -> if (finger != null && isNew) grabbed(finger) else this
            finger == null -> putDown(0)
            else -> this
        }
        val goal = held.hand?.let { finger?.let(::within) ?: it.at } ?: Vector.NONE
        if (held.hand == null && held.falling.isEmpty()) return held

        val next = (1..STEPS / parts).fold(held) { toy, _ -> toy.stepped(TICK / STEPS, goal) }

        return when {
            held.hangs == 0 -> next
            held.hangs > 1 -> next.copy(hangs = held.hangs - 1)
            else -> next.putDown(next.chain.size)
        }
    }

    private fun dropped(from: Int): Toy = copy(chain = chain.take(from), falling = falling + chain.drop(from).map { it.loose() }, isClear = false)

    private fun stepped(seconds: Double, goal: Vector): Toy {
        val held = hand?.run {
            val faster = speed + ((goal - at) * (FOLLOW * FOLLOW) - speed * (2 * FOLLOW)) * seconds

            Grip(at + faster * seconds, faster)
        }
        val fell = falling.map { it.copy(body = it.body.copy(speed = it.body.speed + Vector(0.0, -GRAVITY * seconds)).moved(seconds)) }
        val next = copy(chain = swung(held, seconds), falling = fell, hand = held)
        val loose = (if (hangs > 0) next else next.lifted()).slipped()

        return (if (loose.hangs > 0) loose else loose.caught(chain.lastOrNull())).landed()
    }

    /**
     * The chain a step on: each monkey that hangs goes as it was going, and is then pulled back by its hooks to the one it hangs from and the one
     * that hangs from it. One that still rests on the felt is dragged along, and weighs on the hook that has it by as much as it is [Link.lifted].
     */
    private fun swung(hand: Grip?, seconds: Double): List<Link> {
        val lies = chain.lastOrNull()?.takeIf { it.rests }
        val aloft = if (lies == null) chain else chain.dropLast(1)
        val air = exp(-AIR * seconds)
        val bodies = aloft.mapTo(mutableListOf()) { it.body.copy(speed = it.body.speed * air + Vector(0.0, -GRAVITY * seconds), spin = it.body.spin * air).moved(seconds) }
        if (lies != null && aloft.isNotEmpty()) bodies[aloft.lastIndex] = bodies.last().pushed(bodies.last().arm(1 - aloft.last().by), UP, -lies.lifted * GRAVITY * seconds * seconds)

        fun join(at: Int) {
            val arm = bodies[at].arm(aloft[at].by)
            val above = bodies.getOrNull(at - 1)
            val armAbove = above?.arm(1 - aloft[at - 1].by)
            val apart = (if (above != null && armAbove != null) above.at + armAbove else checkNotNull(hand).at) - (bodies[at].at + arm)
            val far = apart.length
            if (far < 1e-9) return

            val way = apart * (1 / far)
            val shared = far / (gives(arm, way) + (armAbove?.let { gives(it, way) } ?: 0.0))
            bodies[at] = bodies[at].pushed(arm, way, shared)
            if (above != null && armAbove != null) bodies[at - 1] = above.pushed(armAbove, way, -shared)
        }
        for (at in bodies.indices) join(at)
        for (at in bodies.lastIndex - 1 downTo 0) join(at)

        // The front edge of the felt is as low as anything hangs
        for (at in bodies.indices) for (arm in listOf(Vector.NONE, bodies[at].arm(0), bodies[at].arm(1))) {
            val under = -(bodies[at].at.y + arm.y)
            if (under > 0) bodies[at] = bodies[at].pushed(arm, UP, under / gives(arm, UP))
        }

        val spins = bodies.indices.mapTo(mutableListOf()) { (bodies[it].turn - aloft[it].body.turn) / seconds }
        val rubbed = 1 - exp(-RUB * seconds)
        for (at in spins.indices) {
            val lost = (spins[at] - (spins.getOrNull(at - 1) ?: 0.0)) * rubbed / if (at == 0) 1 else 2
            spins[at] -= lost
            if (at > 0) spins[at - 1] += lost
        }
        val swung = aloft.mapIndexed { at, link -> link.copy(body = bodies[at].copy(speed = (bodies[at].at - link.body.at) * (1 / seconds), spin = spins[at])) }

        return if (lies == null) swung else swung + lies.laid(swung.lastOrNull()?.free ?: checkNotNull(hand).at, seconds)
    }

    /**
     * The last of the chain hangs free once the hook that has it is as high over the felt as its arm is long, and all of it is over the front
     * edge. With all of them on it, the chain then hangs on for all to see.
     */
    private fun lifted(): Toy {
        val last = chain.lastOrNull()?.takeIf { it.rests && it.lifted >= LIFTED && it.free.y >= 0 } ?: return this

        return copy(chain = chain.dropLast(1) + last.copy(floor = null), hangs = if (chain.size == ALL) HANGS else hangs)
    }

    /**
     * A hook lets go of what hangs from it once all the weight of that, on the whole, pulls from outside what the hook holds. Then all of it falls,
     * and what is left hangs on for all to see.
     */
    private fun slipped(): Toy {
        var weights = Vector.NONE
        var hanging = 0
        var from: Int? = null

        for (at in chain.lastIndex downTo 1) {
            if (!chain[at].isBorne) {
                weights += chain[at].body.at
                hanging++
            }
            if (hanging == 0) continue

            val above = chain[at - 1]
            val pull = weights * (1.0 / hanging) - above.free
            if ((pull dot INWARD[1 - above.by].spun(above.body.turn)) < pull.length * cos(HOLDS)) from = at
        }

        return from?.let { dropped(it).copy(hangs = if (hangs > 0) hangs else HANGS) } ?: this
    }

    /** Once clear, the free hook of the chain, which was that of the link it [was], catches the first arm that it comes up under. */
    private fun caught(was: Link?): Toy {
        val free = chain.lastOrNull()?.takeUnless { it.rests }?.free ?: return this
        val from = checkNotNull(was).free
        if (!isClear) return copy(isClear = arms.all { free.y > it.y + OVER || abs(it.x - free.x) > BESIDE })
        if (free.y <= from.y) return this

        // Rounded as a piece tells of it, a hook just under an arm may have come to be just over it
        val before = from - Vector(0.0, 10 / FINE)
        for ((monkey, lies) in lying) for (by in 0..1) if (lies.hook(by).isOver(before) && lies.hook(by).y <= free.y) {
            return copy(lying = lying - monkey, chain = chain + lies.hooked(monkey, by, free), catches = catches + 1, isClear = false)
        }

        return this
    }

    /** Whether this arm is one that a hook [free] under it catches as it is lifted. */
    private fun Vector.isOver(free: Vector) = y > free.y && abs(x - free.x) <= MOUTH

    /** The arm that the free hook catches first if it is lifted straight up from here. */
    val reached: Vector? get() = chain.lastOrNull()?.takeIf { isClear }?.let { last -> arms.filter { it.isOver(last.free) }.minByOrNull { it.y } }

    private fun landed(): Toy =
        falling.filter { it.body.speed.y <= 0 && it.body.middle.y <= it.floor }.fold(this) { toy, faller -> toy.copy(falling = toy.falling - faller).landed(faller) }

    /** With one more that comes down to lie there, or to hop on where it is on another or off the felt: to the nearest place that is clear of the others, or where it is least on one. */
    private fun landed(faller: Faller): Toy {
        val down = Vector(faller.body.middle.x.coerceIn(SIDE, WIDE - SIDE), faller.floor)
        val lie = lying.values.map { it.at }
        val all = lie + falling.map { it.body.lands(it.floor) }
        fun List<Vector>.room(at: Vector) = minOfOrNull { hypot(it.x - at.x, (it.y - at.y) / FLAT) } ?: APART

        val places = (1..HOPS).flatMap { far -> WAYS.map { Vector((down.x + it.x * far * APART / 2).coerceIn(SIDE, WIDE - SIDE), (down.y + it.y * far * APART / 2 * FLAT).coerceIn(EDGE, down.y)) } }
        val clear = places.firstOrNull { all.room(it) >= APART } ?: places.maxBy { all.room(it) }
        // Only to where there is more room, or it could hop to and fro forever
        val place = if (lie.room(down) < ON && all.room(clear) >= lie.room(down) + NEAR) clear else down

        return if ((place - faller.body.middle).length <= NEAR) copy(lying = lying + (faller.monkey to Lying(place, faller.body.turn)), landings = landings + 1)
        else copy(falling = falling + Faller(faller.monkey, faller.body.hopping(place), place.y))
    }

    fun shown(piece: Monkeys): Monkeys {
        fun told(body: Body, link: Int = 0, by: Int = 0, lip: Int = 0, floor: Double? = null) = body.middle.let { at ->
            Monkeys.Monkey(fine(at.x), fine(at.y), degrees(body.turn), link, by, lip, floor?.let { fine(it) }, body.speed.x.roundToInt(), body.speed.y.roundToInt(), degrees(body.spin, 1.0))
        }
        val all = lying.map { (monkey, lies) -> monkey to Monkeys.Monkey(fine(lies.at.x), fine(lies.at.y), degrees(lies.turn)) } +
            chain.mapIndexed { at, link -> link.monkey to told(link.body, at + 1, link.by, LIP, link.floor) } +
            falling.map { it.monkey to told(it.body, floor = it.floor) }
        val held = hand?.let { Monkeys.Hand(fine(it.at.x), fine(it.at.y), it.speed.x.roundToInt(), it.speed.y.roundToInt()) }

        return piece.copy(monkeys = all.sortedBy { it.first }.map { it.second }, hand = held, catches = catches, landings = landings, hangs = hangs, kept = kept, isClear = isClear)
    }
}

private val Monkeys.Monkey.body: Body get() = radians(turn).let { Body(at + WEIGHT.spun(it), it, Vector(dx.toDouble(), dy.toDouble()), radians(spin, 1.0)) }

private fun Monkeys.Monkey.linked(monkey: Int) = Link(monkey, body, by and 1, floor?.div(FINE))

/** As it is seen, which one that falls is ever flatter all its way down to the felt. */
val Monkeys.Monkey.sight: Sight get() {
    if (isOfChain) return linked(0).sight

    val left = floor?.let { at.y - it / FINE } ?: 0.0
    val fallen = dy * dy / (2 * GRAVITY)

    return Sight(at, if (left > 0) FLAT + (1 - FLAT) * left / (left + fallen) else FLAT)
}

internal fun Monkeys.toy(): Toy {
    val (links, rest) = monkeys.withIndex().partition { it.value.isOfChain }
    val (lying, falling) = rest.partition { it.value.isLying }
    val chain = links.sortedBy { it.value.link }.map { (monkey, told) -> told.linked(monkey) }
    val fallers = falling.map { (monkey, told) -> Faller(monkey, told.body, checkNotNull(told.floor) / FINE) }

    return Toy(lying.associate { (monkey, told) -> monkey to Lying(told.at, radians(told.turn)) }, chain, fallers, hand?.let { Grip(it.at, Vector(it.dx.toDouble(), it.dy.toDouble())) }, catches, landings, hangs, kept, isClear)
}

/**
 * These a tick on with a [finger] on them at a point of the felt, or with none, or one of so many [parts] of a tick: the same piece where nothing
 * moves. Only a finger that [isNew] there picks up a monkey, by the arm nearer to it, and one that lifts lets go of the chain.
 */
fun Monkeys.ticked(finger: Vector? = null, isNew: Boolean = false, parts: Int = 1): Monkeys = toy().let { toy -> toy.ticked(finger, isNew, parts).let { if (it === toy) this else it.shown(this) } }

/** The arm that the hook at the end of the chain catches if it is lifted straight up from here. */
val Monkeys.reached: Vector? get() = toy().reached

/**
 * A [toy] in the hand of whoever may hold it, whose own device moves it and tells its host: as it [was] one of the [PARTS] of a tick ago, of which
 * what it has done since is heard there, how it was [told] its host last, how many parts of a second have gone by, whether its host [isTold] of it
 * now, and whether a finger is on it.
 */
data class Holding(val toy: Monkeys, val was: Monkeys, val told: Monkeys, val part: Int, val isTold: Boolean, val isFingered: Boolean)

/**
 * One of the [PARTS] of a tick on with a [finger] on the toy at a point of the felt, or with none, while its host [shows] it so. It goes on from
 * its own toy, which the host is a round trip behind, but starts over from the host's wherever that is ahead, as with what was told it before
 * this began: it has counted more, is further on in the turn, or is in the next, which counts as many only after a chain that was let go on the
 * felt. Only a finger that was not there before picks up a monkey. Once the chain hangs on or is let go, the toy stays as it is, since its host
 * has it go on from there. The host is told of it each tick that it has changed, at once as a turn's part begins or ends, and again each second
 * while it shows another.
 */
fun Holding?.ticked(shows: Monkeys, finger: Vector?): Holding {
    val isAhead = this != null && (shows.catches > toy.catches || shows.landings > toy.landings ||
        if (toy.isOpen) !shows.isOpen || shows.hand != null && toy.hand == null else toy.isAtRest && shows.isOpen && shows.landings == toy.landings)
    val own = this?.takeUnless { isAhead }
    val was = own?.toy ?: shows
    val told = own?.told ?: shows
    val next = if (was.isOpen) was.ticked(finger, isNew = finger != null && this?.isFingered != true, PARTS) else was
    val part = ((this?.part ?: 0) + 1) % (PARTS * SECOND)
    val isTold = part % PARTS == 0 && next != told || was.isOpen != next.isOpen || (was.hand == null) != (next.hand == null) || part == 0 && next != shows

    return Holding(next, was, if (isTold) next else told, part, isTold, finger != null)
}

/** These with the next of them tipped out of the barrel's mouth, as a seeded [random] has it, to come down anywhere on the felt. */
fun Monkeys.poured(random: Random): Monkeys = toy().poured(monkeys.size, random).shown(this)
