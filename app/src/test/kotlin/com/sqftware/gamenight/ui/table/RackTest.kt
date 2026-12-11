package com.sqftware.gamenight.ui.table

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.pieces.look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A hand of dominoes on a phone of 360 by 640. */
class RackTest {
    private val width = 336.dp
    private val height = 120.dp

    private fun rack(count: Int) = RackPlan.of(count, PieceKind.DOMINO.look, width, height)

    @Test
    fun aHandAsDealtLiesInOneRowAndTwiceThatInTwo() = assertEquals(listOf(1, 1, 2), listOf(1, 7, 14).map { rack(it).rows })

    @Test
    fun thereIsNoSecondRowForDominoesThatAreWideEnoughInOne() = assertEquals(listOf(1, 2), listOf(8, 10).map { RackPlan.of(it, PieceKind.DOMINO.look, 379.dp, 178.dp).rows })

    @Test
    fun aDominoIsLargeEnoughToTouch() {
        assertEquals(48.dp, rack(3).piece)
        assertTrue("${rack(7).piece}", rack(7).piece >= 42.dp)
        // As many as anyone is likely to draw
        assertTrue("${rack(17).piece}", rack(17).piece >= 28.dp)
    }

    @Test
    fun everyDominoLiesClearOfTheOthersWithinTheRack() {
        for (count in 1..21) {
            val rack = rack(count)
            val places = List(count) { rack.place(it, width) }

            fun Dp.isWithin(size: Dp, all: Dp) = this >= (-0.01).dp && this + size <= all + 0.01.dp

            assertTrue("$count", rack.height <= height + 0.01.dp)
            assertTrue("$count: $places", places.all { (x, y) -> x.isWithin(rack.piece, width) && y.isWithin(rack.piece * 2, rack.height) })
            places.groupBy { it.second }.values.forEach { row -> row.zipWithNext { (one), (next) -> assertTrue("$count: $row", next - one > rack.piece) } }
        }
    }
}
