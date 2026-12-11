package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldTest {
    private val pairs = Territory.entries.flatMap { one -> Territory.entries.filter { it > one }.map { one to it } }

    @Test
    fun theWorldIsAsOnTheBoard() {
        assertEquals(listOf(9, 4, 7, 6, 12, 4), Continent.entries.map { it.territories.size })
        assertEquals(listOf(5, 2, 5, 3, 7, 2), Continent.entries.map { it.bonus })
        assertEquals(83, pairs.count { (one, other) -> other in one.neighbors })
        assertTrue(pairs.all { (one, other) -> (other in one.neighbors) == (one in other.neighbors) })
        assertEquals(listOf(14, 14, 14), Arm.entries.map { arm -> Territory.entries.count { it.arm == arm } })
    }

    @Test
    fun noNeighborsAreMixedUp() {
        assertEquals(setOf(Territory.NORTHWEST_TERRITORY, Territory.ALBERTA, Territory.KAMCHATKA), Territory.ALASKA.neighbors)
        assertEquals(setOf(Territory.EGYPT, Territory.NORTH_AFRICA, Territory.CONGO, Territory.SOUTH_AFRICA, Territory.MADAGASCAR, Territory.MIDDLE_EAST), Territory.EAST_AFRICA.neighbors)
        assertEquals(setOf(Territory.SIAM, Territory.NEW_GUINEA, Territory.WESTERN_AUSTRALIA), Territory.INDONESIA.neighbors)
        assertEquals("Western U.S.", Territory.WESTERN_US.title)
    }

    @Test
    fun armiesStandApartOnTheBoardAndClearOfTheDiceAndTheCards() {
        assertTrue(pairs.all { (one, other) -> max(abs(one.cell.column - other.cell.column), abs(one.cell.row - other.cell.row)) >= 4 })

        val cells = Territory.entries.map { it.cell } + diceCell(0, 3) + diceCell(3, 2) + setCell
        val spots = cells.flatMap { it.spots() }
        assertEquals(spots.distinct(), spots)
        assertTrue(spots.all { (column, row) -> column < PrintedBoard.WORLD.columns && row < PrintedBoard.WORLD.rows })
    }

    private fun PilePlace.Cell.spots() = (column until column + columns).flatMap { x -> (row until row + rows).map { y -> x to y } }
}
