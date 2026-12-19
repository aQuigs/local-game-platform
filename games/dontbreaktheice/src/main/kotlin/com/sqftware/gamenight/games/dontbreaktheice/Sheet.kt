package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.IceTray

internal const val ACROSS = IceTray.ACROSS

/** The big block has the four cells in the middle and is the last of the blocks. The small ones are numbered in rows from the near left. */
internal const val BLOCKS = ACROSS * ACROSS - 3
internal const val BIG = BLOCKS - 1

private val middle = ACROSS / 2 - 1..ACROSS / 2

private val cells = IntArray(ACROSS * ACROSS).also { cells ->
    var small = 0
    for (cell in cells.indices) cells[cell] = if (cell % ACROSS in middle && cell / ACROSS in middle) BIG else small++
}

/** The block that has the cell so far across and so far away, or -1 past the walls of the frame. */
internal fun blockAt(column: Int, row: Int): Int = if (column in 0 until ACROSS && row in 0 until ACROSS) cells[row * ACROSS + column] else -1

/** Each block's middle, in sides of a small one from the left wall and from the near one. */
internal val middleX = DoubleArray(BLOCKS) { block -> cells.indices.filter { cells[it] == block }.map { it % ACROSS + 0.5 }.average() }
internal val middleY = DoubleArray(BLOCKS) { block -> cells.indices.filter { cells[it] == block }.map { it / ACROSS + 0.5 }.average() }

/**
 * Where two blocks press side by side, or a block and a wall of the frame, which is -1: [low] is the one nearer the left wall, or the near
 * one where it is not [isAcross]. They rub at two points, a quarter of a side either way from the middle of the joint, each so far to the right
 * of the middle of either block and away from it, in sides.
 */
internal class Joint(val low: Int, val high: Int, val isAcross: Boolean, x: Double, y: Double) {
    private val alongX = if (isAcross) 0.0 else 0.25
    private val alongY = if (isAcross) 0.25 else 0.0
    private val pointsX = doubleArrayOf(x - alongX, x + alongX)
    private val pointsY = doubleArrayOf(y - alongY, y + alongY)

    val lowX = DoubleArray(2) { if (low < 0) 0.0 else pointsX[it] - middleX[low] }
    val lowY = DoubleArray(2) { if (low < 0) 0.0 else pointsY[it] - middleY[low] }
    val highX = DoubleArray(2) { if (high < 0) 0.0 else pointsX[it] - middleX[high] }
    val highY = DoubleArray(2) { if (high < 0) 0.0 else pointsY[it] - middleY[high] }
}

/** Every joint of the sheet: across each line between two columns and at both side walls, then likewise between rows. */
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
