package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.IceTray

internal const val ACROSS = IceTray.ACROSS

/** The big block has the four cells in the middle and is the last of the blocks. The small ones are numbered in rows from the near left. */
internal const val BLOCKS = ACROSS * ACROSS - 3
internal const val BIG = BLOCKS - 1

/** The frame, where a joint has it for a side: it comes after the blocks, and never moves. */
internal const val FRAME = BLOCKS

private val middle = ACROSS / 2 - 1..ACROSS / 2

private val cells = IntArray(ACROSS * ACROSS).also { cells ->
    var small = 0
    for (cell in cells.indices) cells[cell] = if (cell % ACROSS in middle && cell / ACROSS in middle) BIG else small++
}

/** The block that has the cell so far across and so far away, or the [FRAME] past its walls. */
internal fun blockAt(column: Int, row: Int): Int = if (column in 0 until ACROSS && row in 0 until ACROSS) cells[row * ACROSS + column] else FRAME

/** Each block's middle, in sides of a small one from the left wall and from the near one. */
internal val middleX = DoubleArray(BLOCKS) { block -> cells.indices.filter { cells[it] == block }.map { it % ACROSS + 0.5 }.average() }
internal val middleY = DoubleArray(BLOCKS) { block -> cells.indices.filter { cells[it] == block }.map { it / ACROSS + 0.5 }.average() }

/** How far from the middle of a joint its sides rub, either way along it, in sides: as far as a face that is pressed all over resists being turned. */
private const val RUBBED = 0.38

/**
 * Where two blocks press side by side, or a block and a wall of the frame: [low] is the one nearer the left wall, or the near one where it is not
 * [isAcross]. They rub at two points, each so far to the right of the middle of either block and away from it, in sides.
 */
internal class Joint(val low: Int, val high: Int, val isAcross: Boolean, x: Double, y: Double) {
    private val pointsX = if (isAcross) doubleArrayOf(x, x) else doubleArrayOf(x - RUBBED, x + RUBBED)
    private val pointsY = if (isAcross) doubleArrayOf(y - RUBBED, y + RUBBED) else doubleArrayOf(y, y)

    val lowX = DoubleArray(2) { if (low == FRAME) 0.0 else pointsX[it] - middleX[low] }
    val lowY = DoubleArray(2) { if (low == FRAME) 0.0 else pointsY[it] - middleY[low] }
    val highX = DoubleArray(2) { if (high == FRAME) 0.0 else pointsX[it] - middleX[high] }
    val highY = DoubleArray(2) { if (high == FRAME) 0.0 else pointsY[it] - middleY[high] }
}

/** Every joint of the sheet: across each line between two columns and at both side walls, then likewise between rows. The big block has two on each side. */
internal val joints: List<Joint> = buildList {
    for (line in 0..ACROSS) for (along in 0 until ACROSS) {
        val (left, right) = blockAt(line - 1, along) to blockAt(line, along)
        if (left != right) add(Joint(left, right, isAcross = true, line.toDouble(), along + 0.5))
    }
    for (line in 0..ACROSS) for (along in 0 until ACROSS) {
        val (near, far) = blockAt(along, line - 1) to blockAt(along, line)
        if (near != far) add(Joint(near, far, isAcross = false, along + 0.5, line.toDouble()))
    }
}

/** The joints on each side of each block: to its left, its right, nearer and farther, in that order. */
internal val sides: List<List<IntArray>> = List(BLOCKS) { block ->
    listOf<(Joint) -> Boolean>({ it.isAcross && it.high == block }, { it.isAcross && it.low == block }, { !it.isAcross && it.high == block }, { !it.isAcross && it.low == block })
        .map { isOn -> joints.indices.filter { isOn(joints[it]) }.toIntArray() }
}

/**
 * Where a block beside a gap is caught: the tabs push the block across a corner of the gap over into it, by the millimeter or so that they have
 * squeezed its line, and its corner then stands in the way of [block] on its [side], as a block of the next row does in a brick wall. That is
 * the block [on] which it presses, which moves over from its side [from] once nothing is there. The [gap] is the joint that [block] had there.
 */
internal class Catch(val block: Int, val side: Int, val on: Int, val from: Int, val gap: Int)

internal val catches: List<Catch> = buildList {
    for (cell in cells.indices) for (side in 0..3) for (step in listOf(-1, 1)) {
        val block = cells[cell]
        val (aside, away) = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)[side]
        val (gapX, gapY) = cell % ACROSS + aside to cell / ACROSS + away
        // Across the corner: beside the gap, along the side
        val (x, y) = gapX + step * away * away to gapY + step * aside * aside
        val on = blockAt(x, y)
        val gone = blockAt(gapX, gapY)

        // Not past a wall or within the big block, and not on what lies against the same side anyway, as beside the big block
        if (gone in listOf(block, FRAME, on) || on == FRAME || blockAt(x - aside, y - away) == block) continue
        add(Catch(block, side, on, from = (if (side < 2) 2 else 0) + if (step > 0) 0 else 1, gap = sides[block][side].first { joints[it].low == gone || joints[it].high == gone }))
    }
}

/** What presses each side of each block: its joints there and then, numbered on from the joints, the catches. */
internal val pressed: List<List<IntArray>> = List(BLOCKS) { block ->
    List(4) { side -> sides[block][side] + catches.indices.filter { catches[it].run { this.block == block && this.side == side || on == block && this.side == (side xor 1) } }.map { joints.size + it } }
}
