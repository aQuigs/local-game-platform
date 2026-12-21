package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.BlockTower.Stage.FELL
import com.sqftware.gamenight.table.BlockTower.Stage.STOOD
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A tower of wooden blocks, of which whoever's turn it is takes one out and lays it on top, in the [turn] of that number. Each block is so [thick], in
 * thousandths of a millimeter, and lies in one of the [levels], from the bottom, as the turn began. It tells all of how they lie, so that any device goes
 * on from it ([Stacking]): [rest] is where each lay as the turn began and [moved] where those are that do not lie there any more. That is the middle of a
 * block to the right, away and up from the middle of the table, in thousandths of a millimeter, how it is turned, as a quaternion in hundred thousandths,
 * and once the tower falls how fast it goes and turns.
 *
 * [held] is the block a finger is on, or was last. What [is told][told] is counted, so that nothing told late counts, and so are the knocks to be heard in
 * the turn, by how loud each was, from 10 to 100: blocks that were tapped and were [stuck], and that [knocked] on others. Wood is heard to slide on wood for
 * as long as it does, just then as loud as [rubs], from 0 to 100.
 */
@Serializable
@SerialName("blockTower")
data class BlockTower(
    val thick: List<Int> = emptyList(),
    val levels: List<List<Int>> = emptyList(),
    val rest: List<List<Int>> = emptyList(),
    val moved: Map<Int, List<Int>> = emptyMap(),
    val stage: Stage = Stage.TAKE,
    val held: Int? = null,
    val turn: Int = 0,
    val told: Int = 0,
    val rubs: Int = 0,
    val stuck: Int = 0,
    val knocked: Int = 0,
) : Piece {
    /** A turn from its start: a block is taken, is in hand on its way to the top, is let go of there, and once all is still the tower stood it. Or it fell. */
    @Serializable
    @SerialName("TowerStage")
    enum class Stage { TAKE, LAY, LEFT, STOOD, FELL }

    val isOver: Boolean get() = stage == STOOD || stage == FELL

    /**
     * It as the [report] of whoever's turn it is has it now, or null if that cannot have come of it: one of another turn, one told before, or after the
     * tower stood or fell, or one that has taken a block that may not be. What only its host knows is left out of a report. This keeps out what is stale
     * or makes no sense, as a tower that stood with some of it on the table or a block turned no way at all, and trusts friends that it fell only where it
     * did.
     */
    fun after(report: BlockTower): BlockTower? = report.copy(thick = thick, levels = levels, rest = rest).takeIf {
        !isOver && report.turn == turn && report.told > told && report.stage >= stage && report.rubs in 0..100 &&
            report.moved.all { (block, at) -> block in rest.indices && at.size == (if (report.stage == FELL) FALLING else LYING) && at.canBe() } &&
            (if (report.held == null) report.stage == Stage.TAKE || report.stage == FELL else levels.mayTake(report.held)) &&
            (report.stage != STOOD || it.isStacked())
    }

    /** Whether a block can be there: within reach of the table, and turned some way. */
    private fun List<Int>.canBe() = all { it in -FAR..FAR } && subList(HIGH + 1, LYING).any { it != 0 }

    /** Whether the block taken lies on top, and none of the rest has dropped. */
    private fun isStacked(): Boolean {
        val heights = lies.map { it[HIGH] }
        val others = heights.indices - setOfNotNull(held)

        return others.all { heights[it] >= rest[it][HIGH] - DROPS * FINE } && held != null && heights[held] > others.maxOf { heights[it] } - 2 * WoodBlock.THICK * FINE
    }

    /** Where each block is. */
    val lies: List<List<Int>> get() = rest.mapIndexed { block, at -> moved[block] ?: at }

    /** Each block there. */
    fun blocks(): List<WoodBlock> = lies.mapIndexed { block, at -> WoodBlock(block, thick[block] / FINE).apply { put(at) } }

    /** Every block that may be taken and is not all that holds up its level, which has one in its middle without it or one at each side. */
    val spare: List<Int>
        get() = rest.indices.filter { block ->
            val level = levels.indexOfFirst { block in it }
            val across = if (level % 2 == 1) 0 else 1

            levels.mayTake(block) && (levels[level] - block).map { rest[it][across] - rest[levels[level + 1].first()][across] }.let { left -> left.any { abs(it) < THIRD / 2 } || left.any { it < 0 } && left.any { it > 0 } }
        }

    /** It with a block drawn out so far by its near end, as a finger does, but as if nothing else moved. */
    fun drawn(block: Int, far: Double): BlockTower {
        val wood = blocks()[block]
        val way = if (wood.axes[0] > wood.axes[1]) far else -far

        return moved(block, listOf(wood.x + way * wood.axes[0], wood.y + way * wood.axes[1]).map { (it * FINE).roundToInt() } + rest[block].drop(HIGH), Stage.TAKE)
    }

    /** It with a block over the free place on top that is the nearest to the front or the left, so far up, or laid there, as if nothing else moved. */
    fun topped(block: Int, up: Double = 0.0): BlockTower {
        val left = levels.without(block)
        val (level, under) = if (left.last().size < 3) left.last() to left[left.lastIndex - 1] else emptyList<Int>() to left.last()
        val isTurned = left.indexOf(under) % 2 == 0
        val middle = listOf(0, 1).map { c -> under.map { rest[it][c] }.average().roundToInt() }
        val aside = listOf(-THIRD, 0, THIRD).first { aside -> level.none { abs(rest[it][if (isTurned) 0 else 1] - middle[if (isTurned) 0 else 1] - aside) < THIRD / 2 } }
        val high = under.maxOf { rest[it][HIGH] + thick[it] / 2 } + thick[block] / 2 + (up * FINE).roundToInt()
        val turned = if (isTurned) TURNED_ACROSS else TURNED_ALONG

        return moved(block, listOf(middle[0] + if (isTurned) aside else 0, middle[1] + if (isTurned) 0 else aside, high) + turned, if (up > 0) Stage.LAY else STOOD)
    }

    /** It as all over a block that was drawn out goes over with it. */
    fun toppled(block: Int): BlockTower = copy(stage = FELL, held = block, told = told + 1, moved = rest.withIndex().filter { (_, at) -> at[HIGH] > rest[block][HIGH] }.associate { (each, at) -> each to at + TOPPLES })

    private fun moved(block: Int, at: List<Int>, stage: Stage) = copy(stage = stage, held = block, told = told + 1, moved = mapOf(block to at))

    /** It as the next turn begins, with what was taken on top. */
    fun next(): BlockTower = BlockTower(thick, levels.stacked(held ?: 0), lies, turn = turn + 1)

    companion object {
        /** As many to a millimeter as places are told in. */
        const val FINE = 1000.0

        /** What has come down this far since the turn began has dropped, in millimeters. */
        const val DROPS = 10.0

        /** How much is told of a block that lies, and of one that falls, which of that is how high it is, and how much any of it is at most. */
        private const val LYING = 7
        private const val FALLING = 13
        private const val HIGH = 2
        private const val FAR = 2_000_000

        /** How far apart three blocks are laid beside each other, and how one is turned that lies to the right, and away. */
        private const val THIRD = 25_000
        private val TURNED_ALONG = listOf(0, 0, 0, 100_000)
        private val TURNED_ACROSS = listOf(0, 0, 70_711, 70_711)

        /** How fast what goes over goes to the right. */
        private val TOPPLES = listOf(3_000, 0, 0, 0, 0, 0)

        /** A block may be taken from below the highest level that is complete. */
        internal fun List<List<Int>>.mayTake(block: Int): Boolean = indexOfFirst { block in it } in 0..<indexOfLast { it.size == 3 }

        internal fun List<List<Int>>.without(block: Int): List<List<Int>> = map { it - block }

        /** These with a block taken from its own and laid on top. */
        internal fun List<List<Int>>.stacked(block: Int): List<List<Int>> = without(block).let { if (it.last().size < 3) it.dropLast(1) + listOf(it.last() + block) else it + listOf(listOf(block)) }
    }
}
