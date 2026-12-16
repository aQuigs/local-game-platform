package com.sqftware.gamenight.games.chinesecheckers

import com.sqftware.gamenight.table.Hex

internal const val POINTS = 6

/** How far the middle of the star reaches, from its center. */
private const val MIDDLE = 4

/** Which point of the star it is in, from the nearest one clockwise, or null in the middle. */
internal val Hex.point: Int? get() = (0 until POINTS).find { turned(it).down > MIDDLE }

private val Hex.isInStar: Boolean get() = listOf(right, down, left).let { all -> all.all { it >= -MIDDLE } || all.all { it <= MIDDLE } }

internal val Hex.column: Int get() = 3 * MIDDLE + across
internal val Hex.row: Int get() = 2 * MIDDLE + down

internal val star: Set<Hex> = (-2 * MIDDLE..2 * MIDDLE).flatMap { right -> (-2 * MIDDLE..2 * MIDDLE).map { Hex(right, it) } }.filterTo(linkedSetOf()) { it.isInStar }

private val byPoint = star.groupBy { it.point }

internal fun point(index: Int): List<Hex> = byPoint.getValue(index)
