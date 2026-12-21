package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.BlockTower.Stage
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** How many blocks a hand feels before it settles for the one that gave the most, and how far one gives that it takes at once, in millimeters. */
private const val FEELS = 6
private const val LOOSE = 1.5

/** How fast it draws a block out, in millimeters a tick, how far at most, and how far the tower comes along at most before it leaves that block. */
private const val DRAWS = 0.9
private const val FAR = 95.0
private const val SWAYS = 5.0

/**
 * Whoever's turn it is at a tower on their own device, whose host shows what it was last told: it taps blocks to find a loose one, draws that out by its end,
 * and lays it on top. All a finger did is kept in [steps], for the page to do it over.
 */
class SteadyHand(start: BlockTower, private val random: Random) {
    var shows = start
        private set
    var stacking = Stacking(start)
        private set
    val steps = mutableListOf<String>()
    val told = mutableListOf<BlockTower>()

    val isOver: Boolean get() = shows.isOver

    fun tick(times: Int = 1, until: () -> Boolean = { false }) {
        repeat(times) {
            if (isOver || until()) return

            stacking.tick()
            steps += "[\"tick\"]"
            stacking.report(shows)?.let {
                told += it
                shows = checkNotNull(shows.after(it)) { "refused $it after $shows" }
            }
        }
    }

    fun hold(block: Int, grip: List<Double>) = stacking.hold(block, grip).also { steps += "[\"hold\",$block,$grip]" }

    fun drag(x: Double, y: Double) = stacking.drag(x, y).also { steps += "[\"drag\",$x,$y]" }

    fun tap(x: Double, y: Double) = stacking.tap(x, y).also { steps += "[\"tap\",$x,$y]" }

    fun aim(x: Double, y: Double) = stacking.aim(x, y).also { steps += "[\"aim\",$x,$y]" }

    fun release() = stacking.release().also { steps += "[\"release\"]" }

    /** How far a block gives that is tapped at one of its ends. */
    fun feel(block: Int, side: Int = 1): Double {
        val at = stacking.blocks[block]
        val (x, y) = at.x to at.y

        hold(block, listOf(-37.4 * side, 0.0, 0.0))
        tap(at.axes[0] * side, at.axes[1] * side)
        tick(18)
        return hypot(at.x - x, at.y - y)
    }

    /** Draws a block out by its end, until the hand has it, or it is left since the tower comes along. */
    fun draw(block: Int, side: Int = 1, far: Double = FAR) {
        val at = stacking.blocks[block]
        val from = stacking.blocks.map { it.x to it.y }
        val (x, y) = at.axes[0] * side to at.axes[1] * side
        fun hasSwayed() = stacking.blocks.any { it !== at && hypot(it.x - from[it.at].first, it.y - from[it.at].second) > SWAYS }

        hold(block, listOf(-37.4 * side, 0.0, 0.0))
        for (each in 1..(far / DRAWS).toInt()) {
            if (stacking.stage != Stage.TAKE || hasSwayed()) break
            drag(x * DRAWS * each, y * DRAWS * each)
            tick()
        }
    }

    /** Has what is in hand go over a place of the top, along and across the level it will be of, and lets it down there. */
    fun lay(along: Double, across: Double) {
        tick(600) { stacking.isWaiting }
        val isTurned = shows.levels.map { it - checkNotNull(shows.held) }.count { it.size == 3 || it !== shows.levels.last() } % 2 == 1
        if (isTurned) aim(across, along) else aim(along, across)
        tick(40)
        release()
        tick(900)
    }

    /** Plays this turn to its end. */
    fun play() {
        repeat(20) {
            if (stacking.stage != Stage.TAKE) return@repeat

            val may = shows.spare.shuffled(random).take(FEELS)
            val side = if (random.nextBoolean()) 1 else -1
            val gave = mutableMapOf<Int, Double>()
            for (block in may) {
                gave[block] = feel(block, side)
                if (gave.getValue(block) > LOOSE || stacking.stage != Stage.TAKE) break
            }
            if (stacking.stage != Stage.TAKE) return@repeat
            tick(60)
            draw(gave.maxBy { it.value }.key, side)
            if (stacking.stage == Stage.TAKE) release()
            tick(20)
        }
        val left = shows.levels.last().takeIf { it.size < 3 }.orEmpty().map { it % 3 }
        lay(random.nextDouble(-2.0, 2.0), listOf(-25.0, 0.0, 25.0).filter { place -> abs(place / 25 + 1).toInt() !in left }.random(random))
    }
}

/** Every turn of a game with such hands until the tower falls, or so many. */
fun BlockTower.played(random: Random, most: Int = 60): List<SteadyHand> =
    generateSequence(SteadyHand(this, random).apply { play() }) { hand -> hand.shows.takeIf { it.stage == Stage.STOOD }?.let { SteadyHand(it.next(), random).apply { play() } } }.take(most).toList()
