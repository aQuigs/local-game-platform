package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LaidOutTest {
    @Test
    fun `rows keep the room between them that they are asked for, whatever lies in them`() {
        for (first in 1..12) for (second in 0..12) {
            val cells = inRows(listOf(first, second).filter { it > 0 }, across = 48, down = 29, most = 17, apart = 2)
            val rows = cells.map { it.row to it.row + it.rows }.distinct()

            assertEquals(first + second, cells.size)
            assertTrue("$first and $second at $rows", rows.last().second <= 29 && rows.zipWithNext().all { (above, below) -> below.first - above.second >= 2 })
        }
    }
}
