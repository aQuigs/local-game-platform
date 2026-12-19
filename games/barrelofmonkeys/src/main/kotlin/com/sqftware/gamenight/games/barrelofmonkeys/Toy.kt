package com.sqftware.gamenight.games.barrelofmonkeys

import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Companion.BACK
import com.sqftware.gamenight.table.Monkeys.Companion.FLAT
import com.sqftware.gamenight.table.Monkeys.Companion.HOOKS
import com.sqftware.gamenight.table.Monkeys.Companion.WIDE
import com.sqftware.gamenight.table.Monkeys.Companion.fine
import com.sqftware.gamenight.table.Monkeys.Pose
import com.sqftware.gamenight.table.Vector
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

// All in millimeters, seconds and radians, to the right and up from the near left corner of the felt, as it is seen. Films of the toy being
// played (youtube.com/watch?v=RqhEVQj4SF4, 4kexpEXgPos and 7VwPvznum4k) measure how long chains swing, how soon a swing dies, how slow a
// hook is as it catches and how far a chain leans in careful play and when a monkey comes off. Where a number is not from them, it says so

/** How many ticks there are to a second, how long each is, and in how many steps it goes, each short enough for one pass over the hooks to hold a chain of twelve together. */
internal const val SECOND = 20
internal const val TICK = 1.0 / SECOND
private const val STEPS = 40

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

/** How fast the hand comes after the finger, as a damped spring does, so that where the finger is told to be in bunches does not jerk the chain. A guess. */
private const val FOLLOW = 14.0

/**
 * What a hook holds: any pull within so far of the line from the monkey's other hook through it, which is how a chain at rest pulls. One that
 * caught by its tip holds less. Set between the films' careful play, where the lowest monkeys lean up to 16 degrees and the hand goes up to
 * 350 mm a second, and their drops, from chains that leaned 35 to 55.
 */
internal const val DEEP = 50 * PI / 180
internal const val TIP = 30 * PI / 180
private val HELD = ARMS.indices.map { (ARMS[it] - ARMS[1 - it]).to(1.0) }

/** How near an arm that lies a free hook catches it, a guess, and how slow it has to be there, each second: in the films it drifts 10 to 40 mm a second, or is still. */
internal const val CATCH = 8.0
private const val STILL = 40.0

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

/** How near another a monkey does not come to lie, how many times as far it slides at most to find such a place, and how far it has slid once it has turned all the way around. */
private const val APART = 30.0
private const val SLIDES = 3
private const val ROLL = 80.0

/** The ways it slides: aside or nearer the front, never back up the felt. */
private val WAYS = listOf(Vector(-1.0, 0.0), Vector(1.0, 0.0), Vector(-0.7, -0.7), Vector(0.7, -0.7), Vector(0.0, -1.0))

/** Where the middle of the barrel's mouth is as it pours, how fast a monkey leaves it sideways at most, to come down anywhere along the felt, and how fast it tumbles. */
private val MOUTH = Monkeys.barrel(Monkeys.TIPPED) + Vector(0.0, Monkeys.BARREL / 2).spun(Monkeys.TIPPED * PI / 1800)
private const val SPILL = 550.0
private const val TUMBLE = 20.0

private val UP = Vector(0.0, 1.0)

/** Where the hand may be for a finger [at] a point: over the felt, as high as a chain of all of them needs. */
private fun within(at: Vector) = Vector(at.x.coerceIn(0.0, WIDE.toDouble()), at.y.coerceIn(0.0, Monkeys.room(Monkeys.ALL)))

/** That [turn], or as many times around more or less as comes nearest to [from]. */
private fun nearest(turn: Double, from: Double) = from + (turn - from + PI).mod(2 * PI) - PI

/** A monkey in the air, as stiff as it is flat: where its weight is, how it is turned from its picture, and how fast each changes. */
data class Body(val at: Vector, val turn: Double, val speed: Vector = Vector.NONE, val spin: Double = 0.0) {
    val middle: Vector get() = at - WEIGHT.spun(turn)

    fun arm(hook: Int): Vector = ARMS[hook].spun(turn)

    fun hook(which: Int): Vector = at + arm(which)

    fun moved(seconds: Double) = copy(at = at + speed * seconds, turn = turn + spin * seconds)

    /** With its point that is [arm] from its weight pushed [along] a way, its weight [by] so much, which takes that point as much farther as it [gives]. */
    fun pushed(arm: Vector, along: Vector, by: Double) = copy(at = at + along * by, turn = turn + (arm cross along) * by / (GYRATION * GYRATION))

    /** Turned so that the hook of that number is at a [top] with its weight where it is from there, by the nearest way from how it is turned. */
    fun hung(by: Int, top: Vector, weight: Vector): Body = Body(weight, nearest(atan2(weight.y - top.y, weight.x - top.x) - atan2(-ARMS[by].y, -ARMS[by].x), turn))
}

/** How much farther a point [arm] from a monkey's weight goes [along] a way than its weight does, as it turns about that. */
private fun gives(arm: Vector, along: Vector) = 1 + (arm cross along).let { it * it } / (GYRATION * GYRATION)

/** A monkey where it lies on the felt, seen flatter than it is. */
data class Lying(val at: Vector, val turn: Double) {
    private val hooks = HOOKS.map { Monkeys.seen(at, it, turn, isFlat = true) }

    fun hook(which: Int): Vector = hooks[which]

    fun isUnder(finger: Vector): Boolean = (0..1).any { hook ->
        val along = at - hook(hook)
        val part = (((finger - hook(hook)) dot along) / (along dot along)).coerceIn(0.0, 1.0)

        (finger - hook(hook) - along * part).length < TOUCH
    }

    /** Hooked by the hook of that number from a [top], its weight the way from there that it is seen to lie. */
    fun hooked(monkey: Int, by: Int, top: Vector, lip: Double): Link {
        val weight = top + (Monkeys.seen(at, WEIGHT, turn, isFlat = true) - hook(by)).to(ARMS[by].length)

        return Link(monkey, Body(weight, turn).hung(by, top, weight), by, lip)
    }
}

/**
 * A monkey of the chain, which hangs [by] one of its hooks from the hand or from the free hook of the one before it, held there for any pull within
 * its [lip]. One just caught still [rests] on the felt, which bears its weight at its [floor].
 */
data class Link(val monkey: Int, val body: Body, val by: Int, val lip: Double, val floor: Double? = body.at.y) {
    val free: Vector get() = body.hook(1 - by)

    val rests: Boolean get() = floor != null

    val isBorne: Boolean get() = rests || minOf(body.at.y, body.hook(0).y, body.hook(1).y) < DOWN

    /** How much of its weight the hook that lifts it has, the rest still on the felt. */
    val lifted: Double get() = floor?.let { ((body.hook(by).y - it) / ARMS[by].length).coerceIn(0.0, 1.0) } ?: 1.0

    /** Dragged by its hook to under a [top], its weight along the felt on the side of that where it is, going as its hook goes. */
    fun laid(top: Vector, seconds: Double): Link {
        val reach = ARMS[by].length
        val up = (top.y - checkNotNull(floor)).coerceIn(-reach, reach)
        val aside = sqrt(reach * reach - up * up).let { if (body.at.x < body.hook(by).x) -it else it }

        return copy(body = body.hung(by, top, Vector(top.x + aside, top.y - up)).copy(speed = (top - body.hook(by)) * (1 / seconds)))
    }
}

/** A monkey that falls until its middle is as low as its [floor], the line of the felt it comes down on. */
data class Faller(val monkey: Int, val body: Body, val floor: Double)

/** The hook the chain hangs by, where it is held and how fast that goes after the [goal] the finger sets. */
data class Hand(val at: Vector, val goal: Vector, val speed: Vector = Vector.NONE)

/** The twelve monkeys, by number: those that lie, the chain from the hand down, and those that fall. [catches] and [landings] count what is heard of them, and [drops] how often a hook has let go. */
data class Toy(
    val lying: Map<Int, Lying> = emptyMap(),
    val chain: List<Link> = emptyList(),
    val falling: List<Faller> = emptyList(),
    val hand: Hand? = null,
    val catches: Int = 0,
    val landings: Int = 0,
    val drops: Int = 0,
) {
    val isAloft: Boolean get() = chain.isNotEmpty() || falling.isNotEmpty()

    /** Whether all twelve hang, the last of them lifted too. */
    val isWhole: Boolean get() = chain.size == Monkeys.ALL && chain.none { it.rests }

    /** With the monkey that lies under a [finger] picked up by the arm nearer to it: the one in front, where one lies on another. */
    fun grabbed(finger: Vector): Toy {
        val (monkey, lies) = lying.entries.filter { it.value.isUnder(finger) }.minByOrNull { it.value.at.y } ?: return this
        val by = (0..1).minBy { (lies.hook(it) - finger).length }

        return copy(lying = lying - monkey, chain = listOf(lies.hooked(monkey, by, lies.hook(by), DEEP)), hand = Hand(lies.hook(by), within(finger)))
    }

    fun carried(finger: Vector): Toy = copy(hand = hand?.copy(goal = within(finger)))

    fun letGo(): Toy = dropped(from = 0).copy(hand = null)

    /** With the monkey of that number tipped out of the barrel's mouth, as a seeded [random] has it, to come down anywhere on the felt. */
    fun poured(monkey: Int, random: Random): Toy {
        val body = Body(MOUTH, random.nextDouble(2 * PI), Vector(random.nextDouble(-SPILL, SPILL), 0.0), random.nextDouble(-TUMBLE, TUMBLE))

        return copy(falling = falling + Faller(monkey, body, random.nextDouble(EDGE, BACK)))
    }

    /** A chain that only hangs on for all to see what is left of it [catches] nothing more, and lifts nothing off the felt. */
    fun ticked(catches: Boolean = true): Toy = if (hand == null && falling.isEmpty()) this else (1..STEPS).fold(this) { toy, _ -> toy.stepped(TICK / STEPS, catches) }

    private fun dropped(from: Int): Toy =
        copy(chain = chain.take(from), falling = falling + chain.drop(from).map { Faller(it.monkey, it.body, (it.body.middle.y - NEARER).coerceIn(EDGE, BACK)) })

    private fun stepped(seconds: Double, catches: Boolean): Toy {
        val held = hand?.run {
            val faster = speed + ((goal - at) * (FOLLOW * FOLLOW) - speed * (2 * FOLLOW)) * seconds

            copy(at = at + faster * seconds, speed = faster)
        }
        val fell = falling.map { it.copy(body = it.body.copy(speed = it.body.speed + Vector(0.0, -GRAVITY * seconds)).moved(seconds)) }
        val next = copy(chain = swung(held, seconds), falling = fell, hand = held)

        return (if (catches) next.lifted().slipped().caught() else next.slipped()).landed()
    }

    /**
     * The chain a step on: each monkey that hangs goes as it was going, and is then pulled back by its hooks to the one it hangs from and the one
     * that hangs from it. One that still rests on the felt is dragged along, and weighs on the hook that has it by as much as it is [Link.lifted].
     */
    private fun swung(hand: Hand?, seconds: Double): List<Link> {
        val lies = chain.lastOrNull()?.takeIf { it.rests }
        val hangs = if (lies == null) chain else chain.dropLast(1)
        val air = exp(-AIR * seconds)
        val bodies = hangs.mapTo(mutableListOf()) { it.body.copy(speed = it.body.speed * air + Vector(0.0, -GRAVITY * seconds), spin = it.body.spin * air).moved(seconds) }
        if (lies != null && hangs.isNotEmpty()) bodies[hangs.lastIndex] = bodies.last().pushed(bodies.last().arm(1 - hangs.last().by), UP, -lies.lifted * GRAVITY * seconds * seconds)

        fun join(at: Int) {
            val arm = bodies[at].arm(hangs[at].by)
            val above = bodies.getOrNull(at - 1)
            val armAbove = above?.arm(1 - hangs[at - 1].by)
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
        fun borne(at: Int, arm: Vector) {
            val under = -(bodies[at].at.y + arm.y)
            if (under > 0) bodies[at] = bodies[at].pushed(arm, UP, under / gives(arm, UP))
        }
        for (at in bodies.indices) {
            val right = bodies[at].arm(0)
            val left = bodies[at].arm(1)

            borne(at, Vector.NONE)
            borne(at, right)
            borne(at, left)
        }

        val spins = bodies.indices.mapTo(mutableListOf()) { (bodies[it].turn - hangs[it].body.turn) / seconds }
        val rubbed = 1 - exp(-RUB * seconds)
        for (at in spins.indices) {
            val lost = (spins[at] - (spins.getOrNull(at - 1) ?: 0.0)) * rubbed / if (at == 0) 1 else 2
            spins[at] -= lost
            if (at > 0) spins[at - 1] += lost
        }
        val swung = hangs.mapIndexed { at, link -> link.copy(body = bodies[at].copy(speed = (bodies[at].at - link.body.at) * (1 / seconds), spin = spins[at])) }

        return if (lies == null) swung else swung + lies.laid(swung.lastOrNull()?.free ?: checkNotNull(hand).at, seconds)
    }

    /** The last of the chain hangs free once the hook that has it is as high over the felt as its arm is long, and all of it is over the front edge. */
    private fun lifted(): Toy {
        val last = chain.lastOrNull()?.takeIf { it.rests && it.lifted >= LIFTED && it.free.y >= 0 } ?: return this

        return copy(chain = chain.dropLast(1) + last.copy(floor = null))
    }

    /** A hook lets go of what hangs from it once all the weight of that, on the whole, pulls from outside what the hook holds. Then all of it falls. */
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
            if ((pull dot HELD[1 - above.by].spun(above.body.turn)) < pull.length * cos(chain[at].lip)) from = at
        }

        return from?.let { dropped(it).copy(drops = drops + 1) } ?: this
    }

    /**
     * The free hook of the chain catches the nearest arm that lies, where it is nearly still on it and as near as it comes: the nearer the inside
     * of that arm's hook, the deeper.
     */
    private fun caught(): Toy {
        val last = chain.lastOrNull()?.takeUnless { it.rests } ?: return this
        val free = last.free
        val arm = free - last.body.at
        val speed = last.body.speed + Vector(-arm.y, arm.x) * last.body.spin
        if (speed.length > STILL) return this

        val (monkey, by) = lying.keys.flatMap { monkey -> (0..1).map { monkey to it } }.minByOrNull { (monkey, hook) -> (lying.getValue(monkey).hook(hook) - free).length } ?: return this
        val lies = lying.getValue(monkey)
        val far = (lies.hook(by) - free).length
        if (far > CATCH || ((lies.hook(by) - free) dot speed) > 0) return this

        return copy(lying = lying - monkey, chain = chain + lies.hooked(monkey, by, free, TIP + (DEEP - TIP) * (1 - far / CATCH)), catches = catches + 1)
    }

    private fun landed(): Toy {
        val (down, up) = falling.partition { it.body.middle.y <= it.floor }
        if (down.isEmpty()) return this

        return down.fold(copy(falling = up, landings = landings + down.size)) { toy, faller -> toy.copy(lying = toy.lying + (faller.monkey to toy.lain(faller))) }
    }

    /** Where one that comes down comes to lie: at the nearest place that is clear of those that lie already, or where it is least on another, turned as it slid there. */
    private fun lain(faller: Faller): Lying {
        val down = Vector(faller.body.middle.x.coerceIn(SIDE, WIDE - SIDE), faller.floor)
        fun room(at: Vector) = lying.values.minOfOrNull { hypot(it.at.x - at.x, (it.at.y - at.y) / FLAT) } ?: APART
        val places = listOf(down) + (1..SLIDES).flatMap { far ->
            WAYS.map { Vector((down.x + it.x * far * APART).coerceIn(SIDE, WIDE - SIDE), (down.y + it.y * far * APART * FLAT).coerceIn(EDGE, down.y)) }
        }
        val at = places.firstOrNull { room(it) >= APART } ?: places.maxBy(::room)

        return Lying(at, faller.body.turn + (at.x - down.x) / ROLL * 2 * PI)
    }

    /** As screens are told of it, with the barrel tipped so far. */
    fun shown(tip: Int): Monkeys {
        fun monkey(at: Vector, turn: Double, pose: Pose) = Monkeys.Monkey(fine(at.x), fine(at.y), (turn * 1800 / PI).roundToInt(), pose)

        val all = lying.map { (monkey, lies) -> monkey to monkey(lies.at, lies.turn, Pose.LYING) } +
            chain.map { it.monkey to monkey(it.body.middle, it.body.turn, if (it.rests) Pose.HOOKED else Pose.HANGING) } +
            falling.map { it.monkey to monkey(it.body.middle, it.body.turn, Pose.FALLING) }

        return Monkeys(all.sortedBy { it.first }.map { it.second }, hand?.let { Monkeys.Hand(fine(it.at.x), fine(it.at.y)) }, tip, catches, landings)
    }
}
