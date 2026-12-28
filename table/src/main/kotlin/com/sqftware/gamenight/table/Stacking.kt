package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.pow
import com.sqftware.gamenight.table.BlockTower.Companion.mayTake
import com.sqftware.gamenight.table.BlockTower.Companion.stacked
import com.sqftware.gamenight.table.BlockTower.Companion.without
import com.sqftware.gamenight.table.BlockTower.Stage
import com.sqftware.gamenight.table.WoodBlock.Companion.LONG
import com.sqftware.gamenight.table.WoodBlock.Companion.THICK
import com.sqftware.gamenight.table.WoodBlock.Companion.WIDE
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

// All in millimeters, seconds and thousandths of a newton, as in Timber.kt

/** How fast a hand carries a block, lowers it onto the tower, and draws out what is nearly free. */
private const val LIFTS = 420.0
private const val LOWERS = 70.0
private const val SLIDES = 90.0

/** How hard a hand presses at most as it lays a block, and how hard that is borne when it lets go. */
private const val GENTLY = 500.0
private const val SETS = 120.0

/** How high over the top a block is held, how much room it has on its way up beside the tower, and how far clear of that one is that dropped out by itself. */
private const val OVER = 16.0
private const val SPARE = 8.0
private const val AWAY = 2.0

/** How far from the middle of the top a block waits for a finger, and is taken at most. */
private const val WAITS_AT = 72.0
private const val FARTHEST = 95.0

/** How far apart the middles of two blocks beside each other are, and with room for one more between, and how far from the middle of the top one is laid beside others. */
private const val BESIDE = WIDE + 0.45
private const val ROOM = 2 * BESIDE + 1
private const val OUTMOST = 34.0

/** For how many ticks at most the tower is waited for to stand still, and then to lie still once it fell. */
private const val WAITS = 300
private const val FALLS = 600

/**
 * How fast two blocks hit each other as the tower falls to be heard, and to be as loud as it gets, and how much softer the slower are than that; how fast two
 * come together that are apart no more, for how many ticks after which they are not heard again; and how many are heard in a tick at most.
 */
private const val HITS = 150.0
private const val LOUD_HIT = 2500.0
private const val SOFTENS = 0.8
private const val MEETS = 20.0
private const val PARTS = 3
private const val MOST = 3

/** How fast wood comes down on wood in a turn to be heard, and to be as loud as it gets, how far a block goes at once that gives to a tap, and how loud one is that does not. */
private const val KNOCKS = 30.0
private const val LOUD_KNOCK = 80.0
private const val GIVES = 0.15
private const val STUCK = 59

/** How hard and fast wood slides on wood, as [Timber.rub] has it, to be as loud as it gets, and how much that softens what is slower or lies lighter. */
private const val LOUD_RUB = 1.6e9
private const val HUSHES = 0.2

/** After how many ticks its host is told again of a tower that changes, and of what it does not show yet, and how far a block has gone since it was told of that is told of again on the way, as finely as it is told, unless a finger slides it. */
private const val EACH = 3
private const val AGAIN = 60
private const val SHIFTS = 500

/** How unlike two blocks are, either way: how thick, how far along and beside where it belongs one is laid, and how it is turned. */
private const val THICKER = 0.3
private const val LIES = 0.7
private const val PLACED = 0.05
private const val TURNS = 0.0025
private const val APART = 25.0
private const val LEVELS = 18

/** After how many ticks a new tower has settled but for what nobody sees. */
private const val SETTLES = 60
private val SQRT_HALF = sqrt(0.5)

/**
 * How the tower goes on that is told as [piece], in the hand of whoever's turn it is, on their own device. A finger may [hold] a block and [drag] or [tap]
 * it. Once one is nearly out, the hand does the rest by itself, always clear of the tower: out of it, up, and beside the top, where a finger has it go
 * over a place ([aim]) and lets it down there ([release]). [report] is what the host is told of all that.
 *
 * The block that a finger was on last is the one being taken, and may drop. Any other ends the game, as does that one once it was laid. The fall is not
 * told: each screen works it out for itself from where all was and how fast it went as it began, so that all see the same.
 *
 * The page has it step for step in stacking.js, as it has [Timber].
 */
class Stacking(piece: BlockTower) {
    var stage = piece.stage
        private set
    private var levels = piece.levels

    /** The block a finger is on, or was last. */
    var block: Int? = piece.held
        private set
    private val timber: Timber
    private val rest = piece.rest
    private val began = rest.map { it[2] / BlockTower.FINE }.toMutableList()

    /** What the host was told last, and how many ticks ago. */
    private var last = piece.copy(thick = emptyList(), levels = emptyList(), rest = emptyList())
    private var since = 0

    /** Where the finger took hold, and where the block was then. */
    private var from = emptyList<Double>()
    private var at = 0.0 to 0.0

    /** For how many ticks a tap still presses. */
    private var tapped = 0

    /** For how many ticks the tower was waited for to be still, once it was let go or began to fall. */
    var waited = 0
        private set

    /** How loud wood slides on wood in the last tick, in percent, and all the knocks there were to hear in the turn, as its piece tells them. */
    var rubs = 0
        private set
    private var stuck = piece.stuck
    private var knocked = piece.knocked

    /** How loud each hit is to be heard of the last tick as the tower falls, in percent, how many ticks there were, and until which two blocks that came together count as together. */
    var hits = emptyList<Int>()
        private set
    private var ticks = 0
    private val met = HashMap<Pair<WoodBlock, WoodBlock>, Int>()

    /** The way a hand still has to go with a block until that waits [over] a place, from the middle of the top, and how it is to be turned across that. */
    private var path: MutableList<Leg>? = null
    private var across = emptyList<Double>()
    var over = 0.0 to 0.0
        private set
    private var isLowered = false

    /** To a place, and how fast. */
    private class Leg(val to: List<Double>, val fast: Double)

    init {
        val lies = rest.mapIndexed { each, lay -> piece.moved[each] ?: lay }.toMutableList()
        // One that was in hand waits over all the rest
        if (stage == Stage.LAY) lies[held()] = lies[held()].toMutableList().also { at -> at[2] = lies.maxOf { it[2] } + ((THICK + OVER) * BlockTower.FINE).toInt() }

        timber = Timber(piece.thick, lies)
        when (stage) {
            Stage.TAKE -> if (piece.moved.isEmpty()) timber.stands()
            Stage.LAY -> carry(held.x - top.x, held.y - top.y)
            Stage.LEFT -> leave()
            Stage.FELL -> timber.falls()
            Stage.STOOD -> Unit
        }
    }

    val blocks: List<WoodBlock> get() = timber.blocks
    val turn: Int get() = last.turn
    val told: Int get() = last.told

    /** Whether a finger has hold of a block, or still presses it. */
    val isHeld: Boolean get() = timber.hand != null

    private fun held() = checkNotNull(block) { "nothing in hand" }

    private val held: WoodBlock get() = blocks[held()]

    /** Whether nothing in it moves by itself any more, and its host [shows] all it was told. */
    fun isSettled(shows: BlockTower): Boolean = timber.isStill && (stage == Stage.TAKE || stage == Stage.FELL) && shows.told >= last.told

    /** Whether a finger may take hold of a [block], which is no other while one drops out by itself. */
    fun mayTake(block: Int): Boolean = stage == Stage.TAKE && levels.mayTake(block) && (block == this.block || dropped.isEmpty())

    /** Has a finger take hold of a [block], if it may, by a point of it, told from its middle along its sides. */
    fun hold(block: Int, grip: List<Double>) {
        if (!mayTake(block)) return

        this.block = block
        tapped = 0
        from = Hand(held, grip).also { timber.hand = it }.to
        at = held.x to held.y
    }

    /** Has the finger go so far from where it took hold. */
    fun drag(x: Double, y: Double) {
        if (stage == Stage.TAKE && tapped == 0) timber.hand?.to = listOf(from[0] + x, from[1] + y, from[2])
    }

    /** Has the finger press the block it holds along a way, and let go. */
    fun tap(x: Double, y: Double) {
        val hand = timber.hand?.takeIf { stage == Stage.TAKE } ?: return

        hand.to = listOf(from[0] + x * Feel.TAP, from[1] + y * Feel.TAP, from[2])
        hand.push = Feel.TAP_PUSH
        tapped = Feel.TAP_TICKS
    }

    /** Has the finger lift, which lets go of a block, or sets down one that is over the top. */
    fun release() {
        if (stage == Stage.TAKE && tapped == 0) timber.hand = null
        if (isWaiting && isOver) isLowered = true
    }

    /** Whether what is carried waits over the tower for a finger to lay it. */
    val isWaiting: Boolean get() = stage == Stage.LAY && path == null && !isLowered

    /** Has what is carried go over a place, from the middle of the top. */
    fun aim(x: Double, y: Double) {
        if (isWaiting) over = x.coerceIn(-FARTHEST, FARTHEST) to y.coerceIn(-FARTHEST, FARTHEST)
    }

    /** Whether a block laid now lies away rather than to the right. */
    private val isTurned: Boolean get() = levels.height % 2 == 1

    private val isOver: Boolean get() = over.let { (x, y) -> if (isTurned) isOver(y, x) else isOver(x, y) }

    /** Where a hand lays it that feels its way: beside what lies there already, close to it or with room for one between. */
    private val place: Pair<Double, Double>
        get() {
            val level = levels.last()
            if (!isOver || level.size == 3) return over

            val top = top
            val wanted = if (isTurned) over.first else over.second
            val laid = level.map { if (isTurned) blocks[it].x - top.x else blocks[it].y - top.y }
            fun isFree(at: Double) = laid.all { abs(at - it) > BESIDE - 0.1 } && (laid.size > 1 || abs(at - laid[0]) < BESIDE + 0.1 || abs(at - laid[0]) > ROOM - 0.1)
            val between = laid.sum() / laid.size
            val beside = laid.flatMap { listOf(it - ROOM, it - BESIDE, it + BESIDE, it + ROOM) }.filter { abs(it) < OUTMOST }
            val at = (listOf(wanted, between) + beside).filter(::isFree).minByOrNull { abs(it - wanted) } ?: between

            return if (isTurned) at to over.second else over.first to at
        }

    /** The middle of the top of a tower as it stands, how [high] it is, how high the level [under] what is laid is, and which way a block lies [across] that. */
    class Top internal constructor(val x: Double, val y: Double, val high: Double, val under: Double, internal val across: Pair<Double, Double>) {
        /** Whether a [block] that is let down from where it is held lies there. */
        fun isUnder(block: WoodBlock): Boolean = block.axes.let { isOver((block.x - x) * it[0] + (block.y - y) * it[1], (block.x - x) * it[3] + (block.y - y) * it[4]) }
    }

    private val top: Top get() = top(levels, blocks)

    /** How what is held is turned when it lies along a level way, or against it if that is nearer. */
    private fun lying(way: Pair<Double, Double>): List<Double> {
        fun turned(x: Double, y: Double) = listOf(0.0, 0.0, (if (y < 0) -1 else 1) * sqrt(maxOf(0.0, (1 - x) / 2)), sqrt(maxOf(0.0, (1 + x) / 2)))
        fun near(turned: List<Double>) = abs(turned[2] * held.qz + turned[3] * held.qw)
        val one = turned(way.first, way.second)
        val two = turned(-way.first, -way.second)

        return if (near(one) >= near(two)) one else two
    }

    /** Whether what is held is so far past everything over and under it, by its long side or across. */
    private fun isPast(along: Double, across: Double): Boolean {
        val held = held
        val axes = held.axes

        return blocks.all { other ->
            val up = abs(other.z - held.z)
            if (other === held || up > 2.5 * THICK || up < THICK / 2) return@all true

            val x = other.x - held.x
            val y = other.y - held.y
            fun apart(a: Double, b: Double, half: Double) = abs(x * a + y * b) - (half + other.reach(a, b, 0.0))
            apart(axes[0], axes[1], held.half[0]) >= along || apart(axes[3], axes[4], held.half[1]) >= across
        }
    }

    /** Which have dropped since the turn began, or it was laid, but for the one in hand. */
    private val dropped: List<WoodBlock> get() = blocks.filter { it.z < began[it.at] - BlockTower.DROPS && !(stage == Stage.LAY && it.at == block) }

    /** Has the hand take what is nearly out the rest of the way by itself, on as it has come since the turn began: out of the tower, up beside it, and over the top. */
    private fun lift() {
        val held = held
        val top = top
        val x = held.x - rest[held.at][0] / BlockTower.FINE
        val y = held.y - rest[held.at][1] / BlockTower.FINE
        val out = maxOf(length(x, y), 1.0)
        val ax = x / out
        val ay = y / out
        fun far(block: WoodBlock) = block.x * ax + block.y * ay
        val most = blocks.fold(far(held)) { most, each -> if (each === held || each.z <= held.z - 2 * THICK) most else maxOf(most, far(each) + each.reach(ax, ay, 0.0) + held.reach(ax, ay, 0.0) + SPARE) }
        val free = listOf(held.x + (most - far(held)) * ax, held.y + (most - far(held)) * ay)
        val turned = timber.hand?.turned

        carry(free[0] - top.x, free[1] - top.y)
        if (turned != null) timber.hand?.turned = turned
        path?.addAll(0, listOf(Leg(free + held.z, SLIDES), Leg(free + (top.high + THICK / 2 + OVER + 24), LIFTS)))
    }

    /** Puts what is held in the hand, on its way to wait beside the middle of the top, out along a way. */
    private fun carry(x: Double, y: Double) {
        val top = top
        val far = maxOf(length(x, y), 1.0)

        levels = levels.without(held.at)
        stage = Stage.LAY
        tapped = 0
        timber.hand = Hand(held, listOf(0.0, 0.0, 0.0))
        over = x / far * WAITS_AT to y / far * WAITS_AT
        path = mutableListOf(Leg(listOf(top.x + over.first, top.y + over.second, top.high + THICK / 2 + OVER), LIFTS))
        across = lying(top.across)
    }

    /** Has the hand go a tick further along its path, and turn what it has across the top once it is up. */
    private fun bring(path: MutableList<Leg>) {
        val hand = checkNotNull(timber.hand)

        path.firstOrNull()?.let { next ->
            val way = next.to.zip(hand.to) { to, at -> to - at }
            val part = next.fast * TICK / maxOf(length(way[0], way[1], way[2]), 1e-6)

            hand.to = if (part < 1) hand.to.zip(way) { at, by -> at + by * part } else path.removeAt(0).to
        }
        if (path.size < 3) timber.carried = held
        if (path.size < 2) hand.turned = nearer(hand.turned, across, 0.12)
        if (path.isEmpty() && hand.turned === across) this.path = null
    }

    /** Has the hand follow the finger over the top, or lower what it has until that lies. */
    private fun put() {
        val hand = checkNotNull(timber.hand)
        val top = top

        if (!isLowered) {
            val (x, y) = place
            hand.to = hand.to.zip(listOf(top.x + x, top.y + y, top.high + THICK / 2 + OVER)) { at, to -> at + (to - at) * 0.35 }
            return
        }

        hand.push = GENTLY
        hand.to = listOf(hand.to[0], hand.to[1], hand.to[2] - LOWERS * TICK)
        // Let go of once what is under it carries it, or where it hangs too low for anything to
        if (timber.carries(held) > SETS || hand.to[2] < top.under - THICK) {
            leave()
            timber.hand = null
            timber.carried = null
        }
    }

    /** Counts what is held as one that lies on top from now on. */
    private fun leave() {
        began[held()] = top.under + THICK / 2
        levels = levels.stacked(held())
        stage = Stage.LEFT
    }

    /** A tick on. */
    fun tick() {
        val path = path

        if (tapped > 0 && --tapped == 0) timber.hand = null
        when {
            stage == Stage.TAKE -> if (timber.hand != null && tapped == 0 && isPast(Feel.FREE_ALONG, Feel.FREE_ACROSS)) lift()
            path != null -> bring(path)
            stage == Stage.LAY -> put()
            stage == Stage.LEFT -> if (timber.isStill || ++waited > WAITS) stage = Stage.STOOD
        }
        if (stage == Stage.STOOD) {
            rubs = 0
            return
        }

        timber.tick()
        ticks++
        if (stage == Stage.FELL) return fall()
        val dropped = dropped
        when {
            dropped.any { stage != Stage.TAKE || it.at != block } -> stage = Stage.FELL
            // One that dropped out by itself is taken in hand once it is clear of the tower
            dropped.isNotEmpty() && held.speed < 300 && isPast(AWAY, AWAY) -> lift()
        }
        listen()
    }

    /** Has the tower heard as it falls, each two blocks as they come together, but of many in a tick only the hardest, and lie still in the end. */
    private fun fall() {
        hits = struck(HITS, LOUD_HIT, SOFTENS).take(MOST)
        if (++waited > FALLS) timber.stands()
    }

    /** How loud each two blocks are that came together in the last tick and were apart before, the loudest first: from so fast on, and as loud as it gets at so fast. */
    private fun struck(least: Double, loudest: Double, softens: Double): List<Int> {
        val new = timber.hits.filter { (pair, fast) -> fast > least && ticks > (met[pair] ?: -1) }.values

        for ((pair, fast) in timber.hits) if (fast > MEETS) met[pair] = ticks + PARTS
        return new.map { loud(pow(it / loudest, softens)) }.sortedDescending()
    }

    /**
     * Has the tick heard: wood just as it slides on wood, what comes down on wood as it does, and a tap as the finger strikes, on a block that does not give.
     * One that does is heard to slide.
     */
    private fun listen() {
        rubs = (100 * pow(timber.rub / LOUD_RUB, HUSHES)).coerceAtMost(100.0).roundToInt()
        knocked += struck(KNOCKS, LOUD_KNOCK, 1.0).firstOrNull() ?: 0
        if (tapped == Feel.TAP_TICKS - 1 && length(held.x - at.first, held.y - at.second) < GIVES) stuck += STUCK
    }

    /** What there is to hear of the turn now, as a piece tells it. */
    val heard: BlockTower get() = BlockTower(stage = stage, turn = last.turn, rubs = rubs, stuck = stuck, knocked = knocked)

    /** What there is to tell the host now, if anything: as it changes and for as long as wood slides, every few ticks and at once as a stage ends, and again each second while what it [shows] is older. */
    fun report(shows: BlockTower): BlockTower? {
        since++

        if (!(stage == last.stage && last.isOver) && (stage != last.stage || since >= EACH)) {
            val isExact = stage == Stage.STOOD || stage == Stage.FELL
            val moved = blocks.mapNotNull { block ->
                val now = block.told(stage == Stage.FELL)
                val before = if (isExact) null else last.moved[block.at]
                val from = before ?: rest[block.at]
                val least = if (isExact || rubs > 0 && block.at == this.block) 0 else SHIFTS
                val at = if (now.withIndex().any { (each, value) -> abs(value - (from.getOrNull(each) ?: 0)) > least }) now else before

                at?.let { block.at to it }
            }.toMap()
            val next = heard.copy(moved = moved, held = block, told = last.told)

            if (next != last || rubs > 0) {
                since = 0
                return next.copy(told = last.told + 1).also { last = it }
            }
        }
        if (since < AGAIN || shows.told >= last.told) return null

        since = 0
        return last
    }

    companion object {
        /** How long a tick is. */
        const val TICK = 1 / 60.0

        /** Whether a block would lie on the top, rather than fall beside it, so far from the middle of that by its long side and across. */
        private fun isOver(along: Double, across: Double): Boolean = abs(along) < LONG / 2 && abs(across) < WIDE * 1.7

        /** The top of the [blocks] that lie in such [levels], but for one that is held. */
        fun top(levels: List<List<Int>>, blocks: List<WoodBlock>): Top {
            val under = levels[levels.height - 1].map { blocks[it] }
            val first = under.first().axes
            var x = 0.0
            var y = 0.0
            var ax = 0.0
            var ay = 0.0

            for (block in under) {
                val side = if (block.axes[0] * first[0] + block.axes[1] * first[1] < 0) -1 else 1
                x += block.x
                y += block.y
                ax += block.axes[0] * side
                ay += block.axes[1] * side
            }
            fun List<WoodBlock>.highest() = fold(0.0) { most, block -> maxOf(most, block.z) } + THICK / 2
            val long = length(ax, ay)

            return Top(x / under.size, y / under.size, (under + levels.last().map { blocks[it] }).highest(), under.highest(), -ay / long to ax / long)
        }

        /** A new tower as it stands once it is built, whose blocks are each cut and laid a little differently, as a seeded [random] has it. */
        fun built(random: Random): BlockTower {
            fun off(by: Double) = (random.nextDouble() + random.nextDouble() - 1) * by
            val thick = List(3 * LEVELS) { ((THICK + off(THICKER)) * BlockTower.FINE).roundToInt() }
            val levels = thick.indices.chunked(3)
            var up = 0
            val lies = levels.flatMapIndexed { level, blocks ->
                blocks.map { block ->
                    val slope = off(TURNS)
                    val along = off(LIES)
                    val aside = (block % 3 - 1) * APART + off(PLACED)
                    val turned = if (level % 2 == 1) SQRT_HALF * (1 - slope) to SQRT_HALF * (1 + slope) else 1.0 to slope

                    listOf(if (level % 2 == 1) -aside else along, if (level % 2 == 1) along else aside).map { (it * BlockTower.FINE).roundToInt() } +
                        listOf(up + thick[block] / 2, 0, 0) + listOf(turned.second, turned.first).map { (it * TURNED).roundToInt() }
                }.also { up += blocks.maxOf { thick[it] } }
            }
            val timber = Timber(thick, lies)

            repeat(SETTLES) { timber.tick() }
            return BlockTower(thick, levels, timber.blocks.map { it.told() })
        }
    }
}

/** The level that a block laid now goes on or starts. */
private val List<List<Int>>.height get() = size - (if (last().size < 3) 1 else 0)

/** How loud, from 10 to 100, for so much of what is as loud as it gets. */
private fun loud(part: Double) = (100 * part).coerceIn(10.0, 100.0).roundToInt()

/** So far of the way from one turn to another, or all of it once it is as good as there. */
private fun nearer(from: List<Double>, to: List<Double>, by: Double): List<Double> {
    val alike = from[0] * to[0] + from[1] * to[1] + from[2] * to[2] + from[3] * to[3]
    if (1 - abs(alike) < 1e-6) return to

    val mixed = from.zip(to) { was, now -> was + ((if (alike < 0) -now else now) - was) * by }
    val long = sqrt(mixed[0] * mixed[0] + mixed[1] * mixed[1] + mixed[2] * mixed[2] + mixed[3] * mixed[3])
    return mixed.map { it / long }
}
